package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.totschnig.myexpenses.next.data.debts.DebtDatabase
import org.totschnig.myexpenses.next.data.debts.DebtValues
import org.totschnig.myexpenses.next.data.debts.DebtWriting

/**
 * Settling groups with debts: making a debt with each member something is open with, reopening a
 * group as long as nothing was paid, and forgiving what is left; see [GroupRepository.settling]
 */
class GroupSettling internal constructor(
    private val store: GroupStore,
    private val debts: DebtDatabase,
    private val debtWriting: DebtWriting,
    private val io: CoroutineDispatcher
) {
    /**
     * The value of what is open with each member in the home currency, at the rate of the
     * transactions of the user that paid expenses of the group; empty if there are none or the
     * group is in the home currency
     */
    suspend fun suggestedEquivalents(group: ExpenseGroup): Map<String, Long> = withContext(io) {
        if (group.currency == debts.homeCurrency.code) return@withContext emptyMap()
        val paid = group.expenses.mapNotNull { expense ->
            expense.transactionId?.let(debts::transaction)?.let { expense.amount to it.homeAmount }
        }
        val amount = paid.sumOf { it.first }
        val home = paid.sumOf { -it.second }
        if (amount <= 0 || home <= 0) return@withContext emptyMap()
        group.openWithMe().mapValues { (_, open) -> open.absoluteValue * home / amount }
    }

    /**
     * Locks the group and makes a debt with each member something is open with, see
     * [openWithMe]. Throws [IllegalStateException] if the database refuses a debt; the debts
     * made until then are deleted again.
     */
    suspend fun settle(groupId: String, settleDebts: Map<String, SettleDebt>, date: LocalDate) {
        val group = store.groups.first().find { it.id == groupId } ?: return
        if (group.isSettled) return
        val made = mutableMapOf<String, Long>()
        withContext(io) {
            try {
                settleDebts.forEach { (memberId, debt) ->
                    made[memberId] = debtWriting.save(
                        DebtValues(
                            id = 0,
                            payee = debt.payee,
                            label = group.name,
                            description = "",
                            currency = group.currency,
                            amount = debt.amount,
                            equivalentAmount = debt.equivalent,
                            date = date
                        )
                    )
                }
            } catch (e: IllegalStateException) {
                made.values.forEach(debtWriting::delete)
                throw e
            }
        }
        store.update(groupId) { it.copy(settlement = GroupSettlement(date, made)) }
    }

    /**
     * Opens the settled group again and deletes its debts, as long as nothing was paid; false if
     * something was
     */
    suspend fun reopen(groupId: String): Boolean {
        val group = store.groups.first().find { it.id == groupId } ?: return false
        val debtIds = group.settlement?.debts?.values.orEmpty()
        val paid = withContext(io) {
            debtIds.isNotEmpty() && debts.paymentsOf(debtIds).any { !it.isVoid }
        }
        if (paid) return false
        withContext(io) { debtIds.forEach(debtWriting::delete) }
        store.update(groupId) { it.copy(settlement = null) }
        return true
    }

    /** Closes the debt of a settlement: what is left of it is forgiven */
    suspend fun forgive(debtId: Long) = withContext(io) { debtWriting.setSealed(debtId, true) }

    /** The names of the payees, to pick one for a member when settling */
    suspend fun payeeNames(): List<String> = withContext(io) { debtWriting.payeeNames() }
}
