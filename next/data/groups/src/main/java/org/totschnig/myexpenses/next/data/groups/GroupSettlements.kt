package org.totschnig.myexpenses.next.data.groups

import org.totschnig.myexpenses.next.data.debts.Debt
import org.totschnig.myexpenses.next.data.debts.DebtTransaction
import org.totschnig.myexpenses.next.data.debts.summary

/** How far what is open with a member was paid, after the group was settled */
enum class SettleState {
    /** Nothing paid yet */
    Open,

    /** Some of it paid */
    Partly,

    /** All paid */
    Settled,

    /** The user closed the debt with something left: what is left is forgiven */
    Forgiven
}

/**
 * What is open between the user and a member of a settled group
 *
 * @param amount what was open when the group was settled, positive if the member owes the user
 * @param left what is left of it now, in the currency of the debt
 * @param debt null if the user deleted the debt; then [state] is [SettleState.Open] and [left] is
 * [amount]
 */
data class MemberSettlement(
    val member: GroupMember,
    val amount: Long,
    val left: Long,
    val state: SettleState,
    val debt: Debt?
)

/**
 * How far what is open with each member of the settled [group] was paid, from the debts made when
 * it was settled and their payments; empty for a group that is not settled
 */
fun settlementStates(
    group: ExpenseGroup,
    debts: List<Debt>,
    payments: List<DebtTransaction>,
    homeCurrency: String
): List<MemberSettlement> {
    val settlement = group.settlement ?: return emptyList()
    return group.members.mapNotNull { member ->
        val debtId = settlement.debts[member.id] ?: return@mapNotNull null
        val debt = debts.find { it.id == debtId }
        if (debt == null) {
            val amount = group.openWithMe()[member.id] ?: return@mapNotNull null
            return@mapNotNull MemberSettlement(member, amount, amount, SettleState.Open, null)
        }
        val left = debt.summary(payments, homeCurrency).balance.balance
        val state = when {
            left == 0L -> SettleState.Settled
            debt.isSealed -> SettleState.Forgiven
            left == debt.amount -> SettleState.Open
            else -> SettleState.Partly
        }
        MemberSettlement(member, debt.amount, left, state, debt)
    }
}

/**
 * Payments of the debts of a settled group that are to get its category and tag
 *
 * @param transactionIds never empty
 */
data class GroupBooking(
    val groupId: String,
    val transactionIds: List<Long>,
    val categoryId: Long?,
    val tagId: Long?
)

/**
 * The payments of the debts of settled groups with a category or tag that did not get them yet,
 * see [GroupSettlement.booked]. Voided payments are left out. Decided once per payment, so that
 * the user can change the category of a payment afterwards.
 */
fun dueBookings(groups: List<ExpenseGroup>, payments: List<DebtTransaction>): List<GroupBooking> =
    groups.mapNotNull { group ->
        val settlement = group.settlement ?: return@mapNotNull null
        if (group.categoryId == null && group.tagId == null) return@mapNotNull null
        val debtIds = settlement.debts.values.toSet()
        val due = payments
            .filter { it.debtId in debtIds && !it.isVoid && it.id !in settlement.booked }
            .map { it.id }
            .distinct()
        if (due.isEmpty()) null else GroupBooking(group.id, due, group.categoryId, group.tagId)
    }

/** Whether something is still to be paid */
val MemberSettlement.isWaiting: Boolean
    get() = state == SettleState.Open || state == SettleState.Partly

/**
 * What is open for the user, positive if owed to them: their balance while the group is open,
 * what is left of the debts still to be paid once it is settled
 */
val GroupState.openForMe: Long
    get() = if (group.isSettled) {
        settlements.filter { it.isWaiting }.sumOf { it.left }
    } else {
        group.balances().first { it.member.isMe }.balance
    }
