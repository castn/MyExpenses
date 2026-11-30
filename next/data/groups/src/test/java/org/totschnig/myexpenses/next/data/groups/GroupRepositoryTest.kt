package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.totschnig.myexpenses.next.core.common.withTestDataStore
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.data.debts.Debt
import org.totschnig.myexpenses.next.data.debts.DebtDatabase
import org.totschnig.myexpenses.next.data.debts.DebtTransaction
import org.totschnig.myexpenses.next.data.debts.DebtValues
import org.totschnig.myexpenses.next.data.debts.DebtWriting

/** Settling a group with debts, reopening it and booking the payments of its debts */
class GroupRepositoryTest {

    private val euro = CurrencyInfo("EUR", "€", 2)
    private val day = LocalDate.of(2026, 8, 1)

    private class FakeDebts(private val home: CurrencyInfo) :
        DebtDatabase,
        DebtWriting {
        val debts = MutableStateFlow<List<Debt>>(emptyList())
        val payments = MutableStateFlow<List<DebtTransaction>>(emptyList())
        var refuse = false

        override val homeCurrency get() = home
        override fun changes(): Flow<Unit> = debts.map { }
        override fun transaction(transactionId: Long) =
            payments.value.find { it.id == transactionId }
        override fun debt(debtId: Long) = debts.value.find { it.id == debtId }
        override fun debtsOf(payeeId: Long) = debts.value.filter { it.payeeId == payeeId }
        override fun paymentsOf(debtIds: Collection<Long>) =
            payments.value.filter { it.debtId in debtIds }
        override fun link(transactionId: Long, debtId: Long?) = Unit
        override fun allDebts() = debts.value
        override fun payeeNames() = listOf("Anna Müller")
        override fun currencies() = listOf(home)

        override fun save(values: DebtValues): Long {
            check(!refuse) { "refused" }
            val id = debts.value.size + 1L
            debts.value += Debt(
                id,
                values.label,
                id,
                values.payee,
                home,
                values.amount,
                values.equivalentAmount
            )
            return id
        }

        override fun setSealed(debtId: Long, isSealed: Boolean) {
            debts.value =
                debts.value.map { if (it.id == debtId) it.copy(isSealed = isSealed) else it }
        }

        override fun delete(debtId: Long): Boolean {
            debts.value = debts.value.filter { it.id != debtId }
            return true
        }
    }

    private class FakeBookings : GroupBookings {
        val categories = mutableMapOf<Long, Long>()
        val tags = mutableMapOf<Long, Long>()

        override suspend fun setMissingCategory(transactionIds: List<Long>, categoryId: Long) {
            transactionIds.forEach { categories.putIfAbsent(it, categoryId) }
        }

        override fun addTag(transactionIds: List<Long>, tagId: Long) {
            transactionIds.forEach { tags[it] = tagId }
        }
    }

    private val members = listOf(
        GroupMember("me", "Ich", true),
        GroupMember("anna", "Anna"),
        GroupMember("ben", "Ben")
    )

    private val holiday = ExpenseGroup(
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
            ),
            GroupExpense(
                label = "Auto",
                date = day,
                amount = 30000,
                paidBy = "anna",
                split = ShareSplit.equal(members.map { it.id })
            )
        ),
        categoryId = 9,
        tagId = 4
    )

    private fun test(block: suspend (GroupRepository, FakeDebts, FakeBookings) -> Unit) =
        withTestDataStore { dataStore ->
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val debts = FakeDebts(euro)
            val bookings = FakeBookings()
            val repository =
                GroupRepository(
                    GroupStore(dataStore),
                    debts,
                    debts,
                    bookings,
                    scope,
                    Dispatchers.Default
                )
            try {
                block(repository, debts, bookings)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun settlingMakesADebtWithEachMemberSomethingIsOpenWith() = test { repository, debts, _ ->
        repository.save(holiday)
        repository.settling.settle("holiday", mapOf("ben" to SettleDebt("Ben", 30000, null)), day)
        assertEquals(listOf(30000L), debts.debts.value.map { it.amount })
        val state = repository.groups.first().single()
        assertTrue(state.group.isSettled)
        assertEquals(mapOf("ben" to 1L), state.group.settlement?.debts)
        assertEquals(SettleState.Open, state.settlements.single().state)
    }

    @Test
    fun aRefusedDebtUndoesTheSettlement() = test { repository, debts, _ ->
        repository.save(holiday)
        debts.refuse = true
        val refused = runCatching {
            repository.settling.settle(
                "holiday",
                mapOf("ben" to SettleDebt("Ben", 30000, null)),
                day
            )
        }
        assertTrue(refused.isFailure)
        assertFalse(repository.groups.first().single().group.isSettled)
    }

    @Test
    fun reopeningDeletesTheDebtsUnlessSomethingWasPaid() = test { repository, debts, _ ->
        repository.save(holiday)
        repository.settling.settle("holiday", mapOf("ben" to SettleDebt("Ben", 30000, null)), day)
        debts.payments.value = listOf(DebtTransaction(20, 10000, "EUR", 10000, debtId = 1))
        assertFalse(repository.settling.reopen("holiday"))
        debts.payments.value = emptyList()
        assertTrue(repository.settling.reopen("holiday"))
        assertEquals(emptyList<Debt>(), debts.debts.value)
        assertFalse(repository.groups.first().single().group.isSettled)
    }

    @Test
    fun paymentsGetCategoryAndTagOnce() = test { repository, debts, bookings ->
        repository.save(holiday)
        repository.settling.settle("holiday", mapOf("ben" to SettleDebt("Ben", 30000, null)), day)
        debts.payments.value = listOf(DebtTransaction(20, 30000, "EUR", 30000, debtId = 1))
        // Changes of the debts are what makes it look again
        debts.setSealed(1, false)
        assertEquals(
            listOf(GroupBooking("holiday", listOf(20L), 9, 4)),
            repository.appliedBookings.first()
        )
        assertEquals(mapOf(20L to 9L), bookings.categories)
        assertEquals(mapOf(20L to 4L), bookings.tags)
        assertEquals(emptyList<GroupBooking>(), repository.appliedBookings.first())
    }

    @Test
    fun forgivingClosesTheDebt() = test { repository, _, _ ->
        repository.save(holiday)
        repository.settling.settle("holiday", mapOf("ben" to SettleDebt("Ben", 30000, null)), day)
        repository.settling.forgive(1)
        assertEquals(
            SettleState.Forgiven,
            repository.groups.first().single().settlements.single().state
        )
    }
}
