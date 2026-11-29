package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shares, balances and who pays whom, with the holiday of the plan: me, Anna and Ben */
class GroupBalancesTest {

    private val me = GroupMember("me", "Ich", isMe = true)
    private val anna = GroupMember("anna", "Anna")
    private val ben = GroupMember("ben", "Ben")
    private val all = listOf(me, anna, ben)
    private val day = LocalDate.of(2026, 7, 1)

    private fun expense(
        amount: Long,
        paidBy: GroupMember,
        split: ShareSplit = ShareSplit.equal(all.map { it.id })
    ) = GroupExpense(label = "x", date = day, amount = amount, paidBy = paidBy.id, split = split)

    private fun group(vararg expenses: GroupExpense) =
        ExpenseGroup(name = "Urlaub", currency = "EUR", members = all, expenses = expenses.toList())

    private val order = all.map { it.id }

    @Test
    fun equalSharesGiveTheCentsLeftToTheFirst() {
        assertEquals(
            mapOf("me" to 34L, "anna" to 33L, "ben" to 33L),
            shares(expense(100, me), order)
        )
    }

    @Test
    fun weightsShareInProportion() {
        val split = ShareSplit(SplitMode.WEIGHTS, mapOf("me" to 2L, "anna" to 1L))
        assertEquals(mapOf("me" to 600L, "anna" to 300L), shares(expense(900, me, split), order))
    }

    @Test
    fun fixedAmountsAreTakenAsTheyAre() {
        val split = ShareSplit(SplitMode.AMOUNTS, mapOf("anna" to 700L, "ben" to 300L))
        val fixed = expense(1000, me, split)
        assertEquals(mapOf("anna" to 700L, "ben" to 300L), shares(fixed, order))
        assertTrue(fixed.isComplete)
        assertFalse(expense(999, me, split).isComplete)
    }

    @Test
    fun theHolidayOfThePlan() {
        // I pay the flat 600, Anna the car 300: Ben owes me 300, Anna and I are even
        val holiday = group(expense(60000, me), expense(30000, anna))
        assertEquals(
            listOf(30000L, 0L, -30000L),
            holiday.balances().map { it.balance }
        )
        assertEquals(listOf(Transfer("ben", "me", 30000)), settlementPlan(holiday.balances()))
        assertEquals(mapOf("ben" to 30000L), holiday.openWithMe())
        assertEquals(90000L, holiday.total)
    }

    @Test
    fun iOweWhatOthersPaidForMe() {
        val trip = group(expense(30000, anna))
        assertEquals(mapOf("anna" to -10000L), trip.openWithMe())
    }

    @Test
    fun theOneOwingMostPaysTheOneOwedMost() {
        val four = GroupMember("cleo", "Cleo")
        val members = all + four
        val trip = ExpenseGroup(
            name = "Hütte",
            currency = "EUR",
            members = members,
            expenses = listOf(
                expense(4000, me, ShareSplit.equal(members.map { it.id })),
                expense(2000, anna, ShareSplit.equal(members.map { it.id }))
            )
        )
        // Shares 1500 each: me +2500, anna +500, ben -1500, cleo -1500
        assertEquals(
            listOf(
                Transfer("ben", "me", 1500),
                Transfer("cleo", "me", 1000),
                Transfer("cleo", "anna", 500)
            ),
            settlementPlan(trip.balances())
        )
    }

    @Test
    fun allEvenNeedsNoTransfer() {
        assertEquals(emptyList<Transfer>(), settlementPlan(group().balances()))
        assertEquals(emptyMap<String, Long>(), group().openWithMe())
    }
}
