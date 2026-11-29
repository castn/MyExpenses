package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupDraftsTest {

    private val day = LocalDate.of(2026, 7, 1)

    @Test
    fun aGroupNeedsANameAndAnotherMember() {
        val check = GroupDraft(
            currency = "EUR",
            members = listOf(MemberDraft(name = " "))
        ).validate(null, "Ich")
        assertEquals(
            GroupCheck.Invalid(setOf(GroupProblem.Name, GroupProblem.Members)),
            check
        )
    }

    @Test
    fun theUserComesFirstAndMembersKeepTheirIds() {
        val draft = GroupDraft(
            name = " Urlaub ",
            currency = "EUR",
            members = listOf(MemberDraft(name = "Anna"), MemberDraft(name = ""))
        )
        val group = (draft.validate(null, "Ich") as GroupCheck.Valid).group
        assertEquals(listOf("Ich", "Anna"), group.members.map { it.name })
        assertTrue(group.members.first().isMe)
        assertEquals("Urlaub", group.name)

        val anna = group.members[1]
        val changed = group.toDraft(null)
            .copy(members = listOf(MemberDraft(anna.id, "Anna B."), MemberDraft(name = "Ben")))
            .validate(group, "Ich") as GroupCheck.Valid
        assertEquals(group.me, changed.group.me)
        assertEquals(GroupMember(anna.id, "Anna B."), changed.group.members[1])
        assertEquals(group.id, changed.group.id)
    }

    private val group = ExpenseGroup(
        name = "Urlaub",
        currency = "EUR",
        members = listOf(GroupMember("me", "Ich", true), GroupMember("anna", "Anna"))
    )

    @Test
    fun aNewExpenseIsSharedEquallyByAll() {
        val draft = group.newExpense(day, label = "Pizza", amountText = "30,50")
        val expense = (draft.validate(2) as ExpenseCheck.Valid).expense
        assertEquals(3050L, expense.amount)
        assertEquals(ShareSplit.equal(listOf("me", "anna")), expense.split)
        assertEquals("me", expense.paidBy)
    }

    @Test
    fun fixedAmountsHaveToAddUp() {
        val draft = group.newExpense(day, label = "Pizza", amountText = "30").copy(
            mode = SplitMode.AMOUNTS,
            values = mapOf("me" to "10", "anna" to "15")
        )
        assertEquals(ExpenseCheck.Invalid(setOf(ExpenseProblem.Shares)), draft.validate(2))
        val fixed = draft.copy(values = mapOf("me" to "10", "anna" to "20")).validate(2)
        assertEquals(
            mapOf("me" to 1000L, "anna" to 2000L),
            (fixed as ExpenseCheck.Valid).expense.split.values
        )
    }

    @Test
    fun anExpenseNeedsLabelAmountAndShares() {
        val draft = group.newExpense(day).copy(values = mapOf("me" to "0"))
        assertEquals(
            ExpenseCheck.Invalid(
                setOf(ExpenseProblem.Label, ExpenseProblem.Amount, ExpenseProblem.Shares)
            ),
            draft.validate(2)
        )
    }

    @Test
    fun aDraftOfAnExpenseGivesItBack() {
        val expense = GroupExpense(
            label = "Auto",
            date = day,
            amount = 30000,
            paidBy = "anna",
            split = ShareSplit(SplitMode.WEIGHTS, mapOf("me" to 2L, "anna" to 1L)),
            transactionId = 7
        )
        assertEquals(ExpenseCheck.Valid(expense), expense.toDraft(2).validate(2))
    }

    @Test
    fun settlingNeedsPayeesAndForAnotherCurrencyTheValueAtHome() {
        val open = mapOf("anna" to 1000L, "ben" to -500L)
        val draft = SettleDraft(
            payees = mapOf("anna" to "Anna Müller", "ben" to " "),
            equivalentTexts = mapOf("anna" to "90")
        )
        val (debts, problems) = draft.validate(open, isForeign = true, homeFractionDigits = 2)
        assertEquals(setOf("ben"), problems.payees)
        assertEquals(setOf("ben"), problems.equivalents)
        assertEquals(SettleDebt("Anna Müller", 1000, 9000), debts["anna"])

        val home = draft.copy(payees = mapOf("anna" to "Anna", "ben" to "Ben"))
            .validate(open, isForeign = false, homeFractionDigits = 2)
        assertTrue(home.second.isEmpty)
        assertEquals(SettleDebt("Ben", -500, null), home.first["ben"])
    }
}
