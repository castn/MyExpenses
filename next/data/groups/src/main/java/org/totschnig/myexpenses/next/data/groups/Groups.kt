package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import java.util.UUID

/**
 * Expenses shared with others, e.g. a holiday with friends. Only the user keeps it: they enter
 * what they paid and what the others paid, and see who owes whom. Once settled, the group is
 * locked and what is open between the user and each member is a debt, see [GroupSettlement].
 *
 * @param currency code of the currency all amounts of the group are in
 * @param members the user first, see [GroupMember.isMe]
 * @param categoryId the category the payments of the settlement get, see [dueBookings]
 * @param tagId the tag of the group, e.g. of a trip; the payments of the settlement get it too
 * @param settlement null while the group is open
 */
data class ExpenseGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val currency: String,
    val members: List<GroupMember>,
    val expenses: List<GroupExpense> = emptyList(),
    val categoryId: Long? = null,
    val tagId: Long? = null,
    val settlement: GroupSettlement? = null
) {
    val isSettled: Boolean get() = settlement != null

    /** The user */
    val me: GroupMember get() = members.first { it.isMe }

    fun member(id: String): GroupMember? = members.find { it.id == id }

    /** The expense that [transactionId] paid, null if none */
    fun expenseOf(transactionId: Long): GroupExpense? =
        expenses.find { it.transactionId == transactionId }
}

/**
 * Someone the expenses are shared with. Only a name until the group is settled, when a payee of
 * that name or one the user picks gets the debt.
 */
data class GroupMember(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isMe: Boolean = false
)

/**
 * An expense of the group
 *
 * @param amount in minor units of the currency of the group, positive
 * @param paidBy id of the member who paid
 * @param split how it is shared
 * @param transactionId the transaction of the user that paid it, only for an expense of the user
 */
data class GroupExpense(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val date: LocalDate,
    val amount: Long,
    val paidBy: String,
    val split: ShareSplit,
    val transactionId: Long? = null
)

/** How an expense is shared */
enum class SplitMode {
    /** In equal parts among the members in [ShareSplit.values], whose values are 1 */
    EQUAL,

    /** In proportion to the values, e.g. 2 for a family of two */
    WEIGHTS,

    /** Fixed amounts in minor units, which add up to the amount of the expense */
    AMOUNTS
}

/** @param values by member id, see [SplitMode]; members left out have no share */
data class ShareSplit(val mode: SplitMode, val values: Map<String, Long>) {
    companion object {
        fun equal(memberIds: Collection<String>) =
            ShareSplit(SplitMode.EQUAL, memberIds.associateWith { 1L })
    }
}

/**
 * The group was settled on [date]: a debt was made for each member with something open with the
 * user
 *
 * @param debts id of the debt by member id
 * @param booked payments of these debts that already got the category and tag of the group, so
 * that a change by the user afterwards is kept
 */
data class GroupSettlement(
    val date: LocalDate,
    val debts: Map<String, Long>,
    val booked: Set<Long> = emptySet()
)
