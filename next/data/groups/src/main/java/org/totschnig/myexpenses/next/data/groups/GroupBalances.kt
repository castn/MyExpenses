package org.totschnig.myexpenses.next.data.groups

import kotlin.math.min

/**
 * The share of each member in [expense], in minor units, adding up to its amount. Equal parts and
 * weights are rounded down and the cents left over go to the members with the largest remainder,
 * on a tie to the one listed first in [memberOrder]. Fixed amounts are taken as they are.
 */
fun shares(expense: GroupExpense, memberOrder: List<String>): Map<String, Long> {
    val split = expense.split
    val values = memberOrder.mapNotNull { id ->
        split.values[id]?.takeIf { it > 0 }?.let { id to it }
    }
    if (split.mode == SplitMode.AMOUNTS) return values.toMap()
    val total = values.sumOf { it.second }
    if (total == 0L) return emptyMap()
    // Member, share rounded down, remainder
    val exact = values.map { (id, weight) ->
        Triple(id, expense.amount * weight / total, expense.amount * weight % total)
    }
    val left = expense.amount - exact.sumOf { it.second }
    // sortedByDescending is stable, so a tie goes to the member listed first
    val extra = exact.sortedByDescending { it.third }.take(left.toInt()).map { it.first }.toSet()
    return exact.associate { (id, base, _) -> id to base + if (id in extra) 1 else 0 }
}

/**
 * What a member paid for the group and what their shares add up to
 *
 * @param balance positive if the others owe the member, negative if the member owes them
 */
data class MemberBalance(val member: GroupMember, val paid: Long, val share: Long) {
    val balance: Long get() = paid - share
}

/** Paid and shares of all members, in the order of the members */
fun ExpenseGroup.balances(): List<MemberBalance> {
    val order = members.map { it.id }
    val shared = expenses.map { shares(it, order) }
    return members.map { member ->
        MemberBalance(
            member,
            paid = expenses.filter { it.paidBy == member.id }.sumOf { it.amount },
            share = shared.sumOf { it[member.id] ?: 0L }
        )
    }
}

/** [from] pays [to] [amount] minor units, positive */
data class Transfer(val from: String, val to: String, val amount: Long)

/**
 * Who pays whom so that all are even, with few transfers: the one who owes most pays the one who
 * is owed most, as much as possible, until all are even. On a tie, the member listed first.
 */
fun settlementPlan(balances: List<MemberBalance>): List<Transfer> {
    val owed =
        balances.filter { it.balance > 0 }.map { it.member.id to it.balance }.toMutableList()
    val owing =
        balances.filter { it.balance < 0 }.map { it.member.id to -it.balance }.toMutableList()
    val transfers = mutableListOf<Transfer>()
    while (owed.isNotEmpty() && owing.isNotEmpty()) {
        // maxBy keeps the first of equal ones
        val creditor = owed.maxBy { it.second }
        val debtor = owing.maxBy { it.second }
        val amount = min(creditor.second, debtor.second)
        transfers += Transfer(debtor.first, creditor.first, amount)
        owed.replace(creditor, creditor.second - amount)
        owing.replace(debtor, debtor.second - amount)
    }
    return transfers
}

private fun MutableList<Pair<String, Long>>.replace(entry: Pair<String, Long>, left: Long) {
    val index = indexOf(entry)
    if (left == 0L) removeAt(index) else set(index, entry.first to left)
}

/**
 * What is open between the user and each other member after the [settlementPlan], by member id:
 * positive if the member owes the user, negative if the user owes the member. Members without a
 * transfer with the user are left out.
 */
fun ExpenseGroup.openWithMe(): Map<String, Long> {
    val myId = me.id
    return settlementPlan(balances())
        .filter { it.from == myId || it.to == myId }
        .groupBy({ if (it.from == myId) it.to else it.from }) {
            if (it.to == myId) it.amount else -it.amount
        }
        .mapValues { (_, amounts) -> amounts.sum() }
        .filterValues { it != 0L }
}

/** The total of all expenses */
val ExpenseGroup.total: Long get() = expenses.sumOf { it.amount }

/** Whether the fixed amounts of an expense add up to its amount; true for the other modes */
val GroupExpense.isComplete: Boolean
    get() = split.mode != SplitMode.AMOUNTS || split.values.values.sum() == amount
