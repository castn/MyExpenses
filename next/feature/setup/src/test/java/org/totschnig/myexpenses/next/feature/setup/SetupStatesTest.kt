package org.totschnig.myexpenses.next.feature.setup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.totschnig.myexpenses.next.core.model.ledger.CategoryInfo
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.data.categories.CategoryAnalysis
import org.totschnig.myexpenses.next.data.categories.CategoryDecisions
import org.totschnig.myexpenses.next.data.categories.CategoryPlan
import org.totschnig.myexpenses.next.data.categories.CategorySuggestion
import org.totschnig.myexpenses.next.data.categories.Counterpart
import org.totschnig.myexpenses.next.data.categories.SuggestionSource
import org.totschnig.myexpenses.next.data.setup.CategoryCoverage
import org.totschnig.myexpenses.next.data.setup.CategoryQueue
import org.totschnig.myexpenses.next.data.setup.Pace
import org.totschnig.myexpenses.next.data.setup.SetupCash
import org.totschnig.myexpenses.next.data.setup.SetupContracts
import org.totschnig.myexpenses.next.data.setup.SetupDecision
import org.totschnig.myexpenses.next.data.setup.SetupPayee
import org.totschnig.myexpenses.next.data.setup.SetupProgress
import org.totschnig.myexpenses.next.data.setup.SetupStep

class SetupStatesTest {

    private fun payee(id: Long, amount: Long) = SetupPayee(
        Counterpart("p:$id", "Payee $id", payeeId = id),
        amount,
        listOf(id),
        LocalDate.of(2026, 1, 1)
    )

    /** 1000 spent, nothing categorized: 600 and 300 reach the target, 100 is beyond it */
    private val queue = CategoryQueue(
        CategoryCoverage(spent = 1000, categorized = 0),
        required = listOf(payee(1, 600), payee(2, 300)),
        optional = listOf(payee(3, 100))
    )

    private fun step(
        decided: Set<String> = emptySet(),
        skipped: Set<String> = emptySet(),
        unclear: Set<String> = emptySet(),
        beyondTarget: Boolean = false
    ): CategoriesStep {
        val visit = SetupVisit(decided, skipped, unclear, beyondTarget)
        return categoriesStep(queue, null, visit, Pace(), backlog = 0)
    }

    @Test
    fun overviewTellsWhatEachStepTakes() {
        val all = listOf(SetupStep.CATEGORIES, SetupStep.CONTRACTS)
        val overview = setupOverview(all, SetupProgress(), queue, SetupContracts.Available(3))
        assertEquals(SetupStep.CATEGORIES, overview.next)
        assertEquals(listOf(StepState.CURRENT, StepState.OPEN), overview.steps.map { it.state })
        assertEquals(listOf(2, 3), overview.steps.map { it.decisions })
        // 5 decisions at the placeholder of 8 seconds
        assertEquals(40L, overview.seconds)
    }

    @Test
    fun overviewAsksAboutTheIncomesAndTheSalaryFirst() {
        val contracts = SetupContracts.Available(3, incomeSuggestions = 2, incomes = 1)
        val overview = setupOverview(SetupStep.entries, SetupProgress(), queue, contracts)
        assertEquals(SetupStep.INCOME, overview.next)
        // Two incomes to confirm and the salary, then one decision on cash
        assertEquals(listOf(3, 1, 2, 3), overview.steps.map { it.decisions })
    }

    @Test
    fun overviewCountsNothingForDoneSteps() {
        val progress = SetupProgress(
            finished = setOf(SetupStep.CATEGORIES),
            skipped = setOf(SetupStep.CONTRACTS)
        )
        val overview =
            setupOverview(
                listOf(SetupStep.CATEGORIES, SetupStep.CONTRACTS),
                progress,
                queue,
                SetupContracts.Available(3)
            )
        assertEquals(listOf(StepState.DONE, StepState.CURRENT), overview.steps.map { it.state })
        assertEquals(listOf(0, 3), overview.steps.map { it.decisions })
    }

    @Test
    fun showsThePayeesWithTheMostMoneyFirst() {
        val step = step()
        assertEquals("p:1", step.card?.key)
        assertEquals(2, step.left)
        assertEquals(16L, step.seconds)
        assertEquals(0.0, step.share, 0.0)
    }

    @Test
    fun countsDecisionsAtOnceAndStopsAtTheTarget() {
        val one = step(decided = setOf("p:1"))
        assertEquals("p:2", one.card?.key)
        assertEquals(0.6, one.share, 0.001)
        val both = step(decided = setOf("p:1", "p:2"))
        assertTrue(both.isTargetReached)
        assertNull(both.card)
        assertTrue(both.hasMore)
        assertEquals(0, both.left)
        // Going on, the payee beyond the target comes
        assertEquals("p:3", step(decided = setOf("p:1", "p:2"), beyondTarget = true).card?.key)
    }

    @Test
    fun theMoneyOfAnUnclearPayeeNoLongerCounts() {
        // 600 of the 700 left
        val step = step(decided = setOf("p:1", "p:2"), unclear = setOf("p:2"))
        assertEquals(600.0 / 700, step.share, 0.001)
        assertTrue(step.isTargetReached)
    }

    @Test
    fun putsOffPayeesUntilRevisited() {
        val step = step(skipped = setOf("p:1"))
        assertEquals("p:2", step.card?.key)
        val allSkipped = step(skipped = setOf("p:1", "p:2", "p:3"))
        assertNull(allSkipped.card)
        assertTrue(allSkipped.hasSkipped)
        assertFalse(allSkipped.isTargetReached)
    }

    @Test
    fun showsThePayeeGoneBackToFirstWithTheCategoryChosenBefore() {
        val visit = SetupVisit(
            decided = setOf("p:2"),
            skipped = setOf("p:3"),
            revisit = Revisit("p:3", categoryId = 10),
            last = SetupDecision.Later("p:3")
        )
        val step = categoriesStep(queue, null, visit, Pace(), backlog = 0)
        assertEquals("p:3", step.card?.key)
        assertEquals(10L, step.card?.categoryId)
        assertFalse(step.card!!.isSuggested)
        assertEquals(LastDecision(LastKind.LATER, "Payee 3", null), step.last)
        // Until the ledger has its transactions without category again, the next payee is shown
        val before = queue.copy(optional = emptyList())
        assertEquals("p:1", categoriesStep(before, null, visit, Pace(), backlog = 0).card?.key)
    }

    @Test
    fun cashWithoutCategoryDoesNotCountForTheTarget() {
        // 1000 spent: 500 rent, 300 cash, 200 cinema; without the cash 500 of 700 is not yet 80 %
        val queue = CategoryQueue(
            CategoryCoverage(spent = 1000, categorized = 0, cash = 300),
            required = listOf(payee(1, 500), payee(3, 200)),
            optional = emptyList()
        )
        val step = categoriesStep(queue, null, SetupVisit(decided = setOf("p:1")), Pace(), 0)
        assertEquals("p:3", step.card?.key)
        assertEquals(500.0 / 700, step.share, 0.001)
        assertEquals(1, step.left)
    }

    private fun analysis(vararg suggestions: CategorySuggestion) = CategoryAnalysis(
        inputs = emptyList(),
        decisions = CategoryDecisions(),
        plan = CategoryPlan(emptyList(), emptyList(), suggestions.associateBy { it.transactionId }),
        categories = listOf(CategoryInfo(10, "Wohnen", "Wohnen"), CategoryInfo(11, "Kino", "Kino"))
    )

    private fun suggestion(id: Long, categoryId: Long, isCertain: Boolean) =
        CategorySuggestion(id, categoryId, SuggestionSource.PAYEE, isCertain)

    @Test
    fun fillsInCertainSuggestionsAndOffersUncertainOnes() {
        val certain =
            categoriesStep(queue, analysis(suggestion(1, 10, true)), SetupVisit(), Pace(), 0)
        assertEquals(10L, certain.card!!.categoryId)
        assertEquals("Wohnen", certain.card!!.categoryPath)
        assertTrue(certain.card!!.isSuggested)
        assertEquals(null, certain.card!!.offer)
        val uncertain =
            categoriesStep(queue, analysis(suggestion(1, 10, false)), SetupVisit(), Pace(), 0)
        assertEquals(null, uncertain.card!!.categoryId)
        assertFalse(uncertain.card!!.canConfirm)
        assertEquals(10L, uncertain.card!!.offer)
        assertEquals("Wohnen", uncertain.card!!.offerPath)
    }

    @Test
    fun keepsWhatTheUserChoseOnTheCard() {
        val analysis = analysis(suggestion(1, 10, true))
        val picked = SetupVisit(draft = PayeeDraft("p:1", PayeeAnswer.CATEGORY, 11))
        val card = categoriesStep(queue, analysis, picked, Pace(), 0).card!!
        assertEquals(11L, card.categoryId)
        assertFalse(card.isSuggested)
        val unclear = SetupVisit(draft = PayeeDraft("p:1", PayeeAnswer.UNCLEAR))
        val answered = categoriesStep(queue, analysis, unclear, Pace(), 0).card!!
        assertEquals(PayeeAnswer.UNCLEAR, answered.answer)
        assertTrue(answered.canConfirm)
        // A draft of another payee does not change the card
        val other = SetupVisit(draft = PayeeDraft("p:2", PayeeAnswer.UNCLEAR))
        assertEquals(
            PayeeAnswer.CATEGORY,
            categoriesStep(queue, analysis, other, Pace(), 0).card!!.answer
        )
    }

    private val cash =
        SetupCash(300, listOf(7, 8), LocalDate.of(2026, 1, 1), perMonth = 100)

    @Test
    fun keepsCashAsSpendingAtFirstAndFillsInOnlyCertainSuggestions() {
        val certain = analysis(suggestion(7, 10, true), suggestion(8, 10, true))
        val card = cashCard(cash, certain, canOpenAccount = true)!!
        // As spending at first, which needs nothing more of the user later
        assertFalse(card.toAccount)
        assertEquals(10L, card.categoryId)
        assertTrue(card.isSuggested)
        // Without a way to create an account, as spending
        assertFalse(cashCard(cash, certain, canOpenAccount = false)!!.toAccount)
        val uncertain = cashCard(cash, analysis(suggestion(7, 11, false)), true)!!
        assertEquals(null, uncertain.categoryId)
        assertEquals(11L, uncertain.offer)
        // What the user picked and typed
        val draft = cashCard(cash, certain, true, picked = 11, draft = CashDraft(true, "120"))!!
        assertEquals(11L, draft.categoryId)
        assertFalse(draft.isSuggested)
        assertTrue(draft.toAccount)
        assertEquals("120", draft.balanceText)
    }

    @Test
    fun asksForACashAccountAlsoWithoutWithdrawals() {
        val card = cashCard(null, null, canOpenAccount = true)!!
        // No cash account at first, and that needs nothing more
        assertFalse(card.toAccount)
        assertTrue(card.canConfirm(CurrencyInfo.Preview))
        val account = card.copy(toAccount = true)
        // Only what the account holds is needed, no category
        assertFalse(account.canConfirm(CurrencyInfo.Preview))
        assertTrue(account.copy(balanceText = "50").canConfirm(CurrencyInfo.Preview))
        // Nothing to ask without withdrawals and without a way to create an account
        assertNull(cashCard(null, null, canOpenAccount = false))
        assertFalse(cashCard(cash, null, canOpenAccount = false)!!.canConfirm(CurrencyInfo.Preview))
    }
}
