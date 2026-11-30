package org.totschnig.myexpenses.next.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.totschnig.myexpenses.next.core.common.withTestDataStore
import org.totschnig.myexpenses.next.core.model.FakeLedgerSource
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.core.model.ledger.Ledger
import org.totschnig.myexpenses.next.core.model.ledger.LedgerTransaction
import org.totschnig.myexpenses.next.core.model.ledger.OwnAccounts
import org.totschnig.myexpenses.next.data.debts.Debt
import org.totschnig.myexpenses.next.data.debts.DebtDatabase
import org.totschnig.myexpenses.next.data.debts.DebtTransaction
import org.totschnig.myexpenses.next.data.debts.DebtValues
import org.totschnig.myexpenses.next.data.debts.DebtWriting
import org.totschnig.myexpenses.next.data.groups.ExpenseGroup
import org.totschnig.myexpenses.next.data.groups.GroupBookings
import org.totschnig.myexpenses.next.data.groups.GroupRepository
import org.totschnig.myexpenses.next.data.groups.GroupStore
import org.totschnig.myexpenses.next.data.groups.MemberDraft

@OptIn(ExperimentalCoroutinesApi::class)
class GroupsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val euro = CurrencyInfo("EUR", "€", 2)
    private val day = LocalDate.of(2026, 7, 2)

    private class FakeDebts(override val homeCurrency: CurrencyInfo) :
        DebtDatabase,
        DebtWriting {
        val debts = MutableStateFlow<List<Debt>>(emptyList())
        val transactions = mutableListOf<DebtTransaction>()

        override fun changes(): Flow<Unit> = debts.map { }
        override fun transaction(transactionId: Long) = transactions.find { it.id == transactionId }
        override fun debt(debtId: Long) = debts.value.find { it.id == debtId }
        override fun debtsOf(payeeId: Long) = emptyList<Debt>()
        override fun paymentsOf(debtIds: Collection<Long>) = emptyList<DebtTransaction>()
        override fun link(transactionId: Long, debtId: Long?) = Unit
        override fun allDebts() = debts.value
        override fun payeeNames() = listOf("Ben Müller")
        override fun currencies() = listOf(homeCurrency)
        override fun save(values: DebtValues): Long {
            val id = debts.value.size + 1L
            debts.value += Debt(id, values.label, id, values.payee, homeCurrency, values.amount)
            return id
        }
        override fun setSealed(debtId: Long, isSealed: Boolean) = Unit
        override fun delete(debtId: Long) = true
    }

    private object NoBookings : GroupBookings {
        override suspend fun setMissingCategory(transactionIds: List<Long>, categoryId: Long) = Unit
        override fun addTag(transactionIds: List<Long>, tagId: Long) = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val flat = LedgerTransaction(
        id = 7,
        date = day,
        amount = -60000,
        accountId = 1,
        currency = "EUR",
        payeeName = "Ferienwohnung Fjord"
    )

    private fun withViewModel(block: suspend (GroupsViewModel, FakeDebts) -> Unit) =
        withTestDataStore { dataStore ->
            runTest(dispatcher) {
                val scope = CoroutineScope(SupervisorJob() + dispatcher)
                val debts = FakeDebts(euro)
                debts.transactions += DebtTransaction(7, -60000, "EUR", -60000, date = day)
                val repository =
                    GroupRepository(
                        GroupStore(dataStore),
                        debts,
                        debts,
                        NoBookings,
                        scope,
                        dispatcher
                    )
                val ledger = Ledger(listOf(flat), OwnAccounts(setOf(1), emptyMap()))
                val viewModel = GroupsViewModel(
                    repository,
                    FakeLedgerSource(ledger = ledger, today = day),
                    SavedStateHandle(),
                    dispatcher
                )
                block(viewModel, debts)
                viewModel.viewModelScope.coroutineContext.job.cancelAndJoin()
                scope.cancel()
            }
        }

    /** The holiday of the plan: I paid the flat with my transaction 7, Anna the car */
    private suspend fun GroupsViewModel.holiday(): ExpenseGroup {
        startGroup(name = "Urlaub")
        changeGroup(
            groupForm.value.draft!!.copy(
                members = listOf(MemberDraft(name = "Anna"), MemberDraft(name = "Ben"))
            )
        )
        saveGroup("Ich")
        val groupId = groupForm.first { it.savedId != null }.savedId!!
        startExpenseOf(groupId, 7, "Ferienwohnung")
        expenseForm.first { it.draft != null }
        saveExpense()
        expenseForm.first { it.isSaved }
        val withFlat = state(groupId).filterNotNull().first { it.group.expenses.size == 1 }.group
        startExpense(withFlat)
        changeExpense(
            expenseForm.value.draft!!.copy(
                label = "Auto",
                amountText = "300",
                paidBy = withFlat.members[1].id
            )
        )
        saveExpense()
        return state(groupId).filterNotNull().first { it.group.expenses.size == 2 }.group
    }

    @Test
    fun `a group starts with me and takes an expense from my transaction`() =
        withViewModel { viewModel, _ ->
            assertEquals(listOf(7L), viewModel.candidates.first { it.isNotEmpty() }.map { it.id })
            viewModel.startGroup(name = "Urlaub")
            viewModel.changeGroup(
                viewModel.groupForm.value.draft!!.copy(members = listOf(MemberDraft(name = "Anna")))
            )
            viewModel.saveGroup("Ich")
            val groupId = viewModel.groupForm.first { it.savedId != null }.savedId!!
            val group = viewModel.state(groupId).filterNotNull().first().group
            assertEquals(listOf("Ich", "Anna"), group.members.map { it.name })

            viewModel.startExpenseOf(groupId, 7, "Ferienwohnung")
            val draft = viewModel.expenseForm.first { it.draft != null }.draft!!
            assertEquals("600.00", draft.amountText)
            assertEquals(day, draft.date)
            assertEquals(group.me.id, draft.paidBy)
            viewModel.saveExpense()
            assertTrue(viewModel.expenseForm.first { it.isSaved }.isSaved)
            // Taken, so no longer offered
            assertEquals(
                emptyList<LedgerTransaction>(),
                viewModel.candidates.first {
                    it.isEmpty()
                }
            )
        }

    @Test
    fun `settling needs a payee and makes the debt`() = withViewModel { viewModel, debts ->
        val group = viewModel.holiday()
        val ben = group.members[2]
        // Ben owes me 300, Anna and I are even
        viewModel.startSettle(group)
        assertEquals(mapOf(ben.id to 30000L), viewModel.settleForm.value.open)
        viewModel.changeSettle(
            viewModel.settleForm.value.draft!!.copy(payees = mapOf(ben.id to ""))
        )
        viewModel.settle()
        val problems = viewModel.settleForm.first { !it.problems.isEmpty }.problems
        assertEquals(setOf(ben.id), problems.payees)

        val draft = viewModel.settleForm.value.draft!!
        viewModel.changeSettle(draft.copy(payees = mapOf(ben.id to "Ben Müller")))
        viewModel.settle()
        assertTrue(viewModel.settleForm.first { it.isSettled }.isSettled)
        assertEquals(
            listOf("Ben Müller" to 30000L),
            debts.debts.value.map { it.payeeName to it.amount }
        )
        val settled = viewModel.state(group.id).filterNotNull().first { it.group.isSettled }
        assertNotNull(settled.group.settlement)
    }
}
