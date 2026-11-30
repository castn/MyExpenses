package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import org.totschnig.myexpenses.next.core.common.shareWhileShown
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.data.debts.DebtDatabase
import org.totschnig.myexpenses.next.data.debts.DebtWriting

/**
 * What the groups need of the app to give the payments of a settlement the category and tag of
 * the group, implemented by the shell; see [dueBookings]
 */
interface GroupBookings {
    /** Gives [categoryId] to those of [transactionIds] that have no category yet */
    suspend fun setMissingCategory(transactionIds: List<Long>, categoryId: Long)

    /** Adds [tagId] to the transactions; blocks, called on `Dispatchers.IO` */
    fun addTag(transactionIds: List<Long>, tagId: Long)
}

/** A group and how far what is open with each member was paid, see [settlementStates] */
data class GroupState(val group: ExpenseGroup, val settlements: List<MemberSettlement>)

/**
 * The groups of the user: storing them and their expenses, and giving the payments of the debts
 * made when settling them the category and tag of the group; settling is [settling]
 */
class GroupRepository(
    private val store: GroupStore,
    private val debts: DebtDatabase,
    private val debtWriting: DebtWriting,
    private val bookings: GroupBookings,
    scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    val homeCurrency: CurrencyInfo get() = debts.homeCurrency

    /** Settling the groups with debts */
    val settling = GroupSettling(store, debts, debtWriting, io)

    /** The groups with the state of their settlement, again after each change of debts */
    val groups: SharedFlow<List<GroupState>> =
        combine(store.groups, debts.changes()) { groups, _ -> groups.map(::stateOf) }
            .flowOn(io)
            .shareWhileShown(scope)

    private fun stateOf(group: ExpenseGroup): GroupState {
        val debtIds = group.settlement?.debts?.values.orEmpty()
        if (debtIds.isEmpty()) return GroupState(group, emptyList())
        val found = debtIds.mapNotNull(debts::debt)
        val payments = debts.paymentsOf(debtIds)
        return GroupState(
            group,
            settlementStates(group, found, payments, debts.homeCurrency.code)
        )
    }

    /**
     * Gives the payments of the debts of settled groups the category and tag of the group, once
     * per payment; emits what it did. Collected by the shell while automatic decisions are made.
     */
    val appliedBookings: Flow<List<GroupBooking>> =
        combine(store.groups, debts.changes()) { groups, _ -> groups }
            .map { groups ->
                val debtIds = groups.flatMap { it.settlement?.debts?.values.orEmpty() }
                val payments = if (debtIds.isEmpty()) emptyList() else debts.paymentsOf(debtIds)
                dueBookings(groups, payments)
            }
            .flowOn(io)
            .onEach { due -> due.forEach { book(it) } }

    private suspend fun book(booking: GroupBooking) {
        withContext(io) {
            booking.categoryId?.let { bookings.setMissingCategory(booking.transactionIds, it) }
            booking.tagId?.let { bookings.addTag(booking.transactionIds, it) }
        }
        store.update(booking.groupId) { group ->
            group.copy(
                settlement = group.settlement?.let {
                    it.copy(booked = it.booked + booking.transactionIds)
                }
            )
        }
    }

    suspend fun save(group: ExpenseGroup) = store.save(group)

    suspend fun delete(groupId: String) = store.delete(groupId)

    /** Adds [expense] to the group or replaces the expense with its id; not once it is settled */
    suspend fun saveExpense(groupId: String, expense: GroupExpense) = store.update(groupId) {
        if (it.isSettled) {
            it
        } else if (it.expenses.any { old -> old.id == expense.id }) {
            it.copy(
                expenses = it.expenses.map { old ->
                    if (old.id == expense.id) {
                        expense
                    } else {
                        old
                    }
                }
            )
        } else {
            it.copy(expenses = it.expenses + expense)
        }
    }

    suspend fun deleteExpense(groupId: String, expenseId: String) = store.update(groupId) {
        if (it.isSettled) it else it.copy(expenses = it.expenses.filter { e -> e.id != expenseId })
    }

    /**
     * An expense of [group] the user paid with the transaction, shared equally by all, with its
     * amount and day; null if the transaction is gone
     *
     * @param fractionDigits of the currency of the group
     */
    suspend fun expenseOf(
        group: ExpenseGroup,
        transactionId: Long,
        label: String,
        fractionDigits: Int,
        today: LocalDate
    ): ExpenseDraft? = withContext(io) {
        val transaction = debts.transaction(transactionId) ?: return@withContext null
        group.newExpense(
            date = transaction.date ?: today,
            label = label,
            amountText =
                paidAmountText(transaction, group, debts.homeCurrency.code, fractionDigits),
            transactionId = transactionId
        )
    }

    /** The currencies a group can be in, the home currency first */
    suspend fun currencies(): List<CurrencyInfo> = withContext(io) { debtWriting.currencies() }
}
