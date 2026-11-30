package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.data.debts.Debt
import org.totschnig.myexpenses.next.data.debts.DebtTransaction

class GroupSettlementsTest {

    private val euro = CurrencyInfo("EUR", "€", 2)
    private val day = LocalDate.of(2026, 8, 1)
    private val members = listOf(
        GroupMember("me", "Ich", true),
        GroupMember("anna", "Anna"),
        GroupMember("ben", "Ben")
    )

    private fun group(debts: Map<String, Long>, booked: Set<Long> = emptySet()) = ExpenseGroup(
        id = "holiday",
        name = "Urlaub",
        currency = "EUR",
        members = members,
        expenses = listOf(
            GroupExpense(
                label = "Ferienwohnung",
                date = day,
                amount = 60000,
                paidBy = "me",
                split = ShareSplit.equal(members.map { it.id })
            )
        ),
        categoryId = 9,
        settlement = GroupSettlement(day, debts, booked)
    )

    private fun debt(id: Long, payee: String, amount: Long, isSealed: Boolean = false) =
        Debt(id, "Urlaub", id, payee, euro, amount, isSealed = isSealed)

    private fun payment(id: Long, debtId: Long, amount: Long, isVoid: Boolean = false) =
        DebtTransaction(id, amount, "EUR", amount, debtId = debtId, isVoid = isVoid)

    @Test
    fun statesFollowThePayments() {
        val group = group(mapOf("anna" to 1L, "ben" to 2L))
        val debts = listOf(debt(1, "Anna", 20000), debt(2, "Ben", 20000))
        val states = settlementStates(group, debts, listOf(payment(10, 1, 5000)), "EUR")
        assertEquals(listOf(SettleState.Partly, SettleState.Open), states.map { it.state })
        assertEquals(listOf(15000L, 20000L), states.map { it.left })

        val paid = settlementStates(
            group,
            debts,
            listOf(payment(10, 1, 20000), payment(11, 2, 20000)),
            "EUR"
        )
        assertEquals(listOf(SettleState.Settled, SettleState.Settled), paid.map { it.state })
    }

    @Test
    fun aClosedDebtWithSomethingLeftIsForgiven() {
        val group = group(mapOf("ben" to 2L))
        val states =
            settlementStates(
                group,
                listOf(debt(2, "Ben", 20000, isSealed = true)),
                emptyList(),
                "EUR"
            )
        assertEquals(SettleState.Forgiven, states.single().state)
    }

    @Test
    fun aDeletedDebtIsOpenWithTheAmountOfThePlan() {
        val states = settlementStates(group(mapOf("ben" to 2L)), emptyList(), emptyList(), "EUR")
        assertEquals(
            MemberSettlement(members[2], 20000, 20000, SettleState.Open, null),
            states.single()
        )
    }

    @Test
    fun paymentsGetTheCategoryOnce() {
        val payments = listOf(
            payment(10, 1, 20000),
            payment(11, 2, 20000),
            payment(12, 2, 100, isVoid = true),
            payment(13, 99, 100)
        )
        assertEquals(
            listOf(GroupBooking("holiday", listOf(10L, 11L), 9, null)),
            dueBookings(listOf(group(mapOf("anna" to 1L, "ben" to 2L))), payments)
        )
        assertEquals(
            listOf(GroupBooking("holiday", listOf(11L), 9, null)),
            dueBookings(listOf(group(mapOf("anna" to 1L, "ben" to 2L), setOf(10L))), payments)
        )
        val withoutCategory = group(mapOf("anna" to 1L)).copy(categoryId = null)
        assertEquals(emptyList<GroupBooking>(), dueBookings(listOf(withoutCategory), payments))
    }
}
