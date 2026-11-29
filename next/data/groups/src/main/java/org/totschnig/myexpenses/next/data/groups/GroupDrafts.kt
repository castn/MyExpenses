package org.totschnig.myexpenses.next.data.groups

import java.io.Serializable
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import org.totschnig.myexpenses.next.data.transactions.parseAmountText

/**
 * A member as it is typed in the form of a group; [Serializable] for the saved state
 *
 * @param id null for a member that is new
 */
data class MemberDraft(val id: String? = null, val name: String = "") : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/**
 * A group as it is entered
 *
 * @param id null for a new group
 * @param members the others, without the user
 * @param categoryPath shown for [categoryId]
 */
data class GroupDraft(
    val id: String? = null,
    val name: String = "",
    val currency: String,
    val members: List<MemberDraft> = listOf(MemberDraft()),
    val categoryId: Long? = null,
    val categoryPath: String? = null,
    val tagId: Long? = null
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** What is missing in a [GroupDraft] */
enum class GroupProblem { Name, Members }

sealed interface GroupCheck {
    data class Valid(val group: ExpenseGroup) : GroupCheck

    data class Invalid(val problems: Set<GroupProblem>) : GroupCheck
}

/** The draft of [group], to change it */
fun ExpenseGroup.toDraft(categoryPath: String?) = GroupDraft(
    id = id,
    name = name,
    currency = currency,
    members = members.filter { !it.isMe }.map { MemberDraft(it.id, it.name) },
    categoryId = categoryId,
    categoryPath = categoryPath,
    tagId = tagId
)

/**
 * The group to save, or what is missing: a name and at least one other member. Members without a
 * name are left out. A member of [existing] keeps their id, so that their expenses stay theirs.
 *
 * @param me the name of the user in the group
 */
fun GroupDraft.validate(existing: ExpenseGroup?, me: String): GroupCheck {
    val others = members.filter { it.name.isNotBlank() }
    val problems = buildSet {
        if (name.isBlank()) add(GroupProblem.Name)
        if (others.isEmpty()) add(GroupProblem.Members)
    }
    if (problems.isNotEmpty()) return GroupCheck.Invalid(problems)
    val myself = existing?.me ?: GroupMember(name = me, isMe = true)
    val members = listOf(myself) + others.map { draft ->
        val name = draft.name.trim()
        draft.id?.let { GroupMember(it, name) } ?: GroupMember(name = name)
    }
    val group = existing?.copy(
        name = name.trim(),
        members = members,
        categoryId = categoryId,
        tagId = tagId
    ) ?: ExpenseGroup(
        name = name.trim(),
        currency = currency,
        members = members,
        categoryId = categoryId,
        tagId = tagId
    )
    return GroupCheck.Valid(group)
}

/** Members who paid or have a share in an expense, which cannot be removed from the group */
fun ExpenseGroup.involvedMembers(): Set<String> =
    expenses.flatMapTo(HashSet()) { expense -> expense.split.values.keys + expense.paidBy }

/**
 * An expense as it is entered, the amounts as typed
 *
 * @param id null for a new expense
 * @param values by member id: for [SplitMode.EQUAL] "1" for those who share it, for
 * [SplitMode.WEIGHTS] whole numbers, for [SplitMode.AMOUNTS] amounts
 * @param transactionId the transaction of the user that paid it
 */
data class ExpenseDraft(
    val id: String? = null,
    val label: String = "",
    val amountText: String = "",
    val date: LocalDate,
    val paidBy: String,
    val mode: SplitMode = SplitMode.EQUAL,
    val values: Map<String, String>,
    val transactionId: Long? = null
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** What is missing or wrong in an [ExpenseDraft] */
enum class ExpenseProblem {
    Label,
    Amount,

    /** Nobody shares it, or the fixed amounts do not add up to the amount */
    Shares
}

sealed interface ExpenseCheck {
    data class Valid(val expense: GroupExpense) : ExpenseCheck

    data class Invalid(val problems: Set<ExpenseProblem>) : ExpenseCheck
}

/** A new expense shared equally among all members of [group] */
fun ExpenseGroup.newExpense(
    date: LocalDate,
    paidBy: String = me.id,
    label: String = "",
    amountText: String = "",
    transactionId: Long? = null
) = ExpenseDraft(
    label = label,
    amountText = amountText,
    date = date,
    paidBy = paidBy,
    values = members.associate { it.id to "1" },
    transactionId = transactionId
)

/** The draft of [expense], to change it */
fun GroupExpense.toDraft(fractionDigits: Int) = ExpenseDraft(
    id = id,
    label = label,
    amountText = amountText(amount, fractionDigits),
    date = date,
    paidBy = paidBy,
    mode = split.mode,
    values = split.values.mapValues { (_, value) ->
        if (split.mode == SplitMode.AMOUNTS) amountText(value, fractionDigits) else value.toString()
    },
    transactionId = transactionId
)

/** E.g. "12.50" for 1250 with two fraction digits, as typed into a field */
fun amountText(minor: Long, fractionDigits: Int): String =
    BigDecimal.valueOf(minor, fractionDigits).toPlainString()

/**
 * The expense to save, or what is missing or wrong: a label, an amount above zero, and someone
 * who shares it; fixed amounts have to add up to the amount
 *
 * @param fractionDigits of the currency of the group
 */
fun ExpenseDraft.validate(fractionDigits: Int): ExpenseCheck {
    val amount = parseAmountText(amountText, fractionDigits)?.takeIf { it > 0 }
    val values = values.mapNotNull { (id, text) ->
        val value = when (mode) {
            SplitMode.AMOUNTS -> parseAmountText(text, fractionDigits)
            else -> text.trim().toLongOrNull()
        }
        value?.takeIf { it > 0 }?.let { id to it }
    }.toMap()
    val sharesOk = values.isNotEmpty() &&
        (mode != SplitMode.AMOUNTS || amount == null || values.values.sum() == amount)
    val problems = buildSet {
        if (label.isBlank()) add(ExpenseProblem.Label)
        if (amount == null) add(ExpenseProblem.Amount)
        if (!sharesOk) add(ExpenseProblem.Shares)
    }
    if (problems.isNotEmpty() || amount == null) return ExpenseCheck.Invalid(problems)
    val split = if (mode == SplitMode.EQUAL) {
        ShareSplit.equal(values.keys)
    } else {
        ShareSplit(mode, values)
    }
    return ExpenseCheck.Valid(
        GroupExpense(
            id = id ?: UUID.randomUUID().toString(),
            label = label.trim(),
            date = date,
            amount = amount,
            paidBy = paidBy,
            split = split,
            transactionId = transactionId
        )
    )
}

/**
 * How the user settles a group: the payee of each member with something open, and for a group in
 * another currency than the home currency the value of each debt in the home currency, as typed;
 * [Serializable] for the saved state
 *
 * @param payees name of the payee by member id, e.g. as the bank shows them
 * @param equivalentTexts by member id, only for a group in another currency
 */
data class SettleDraft(
    val payees: Map<String, String>,
    val equivalentTexts: Map<String, String> = emptyMap()
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** What is missing in a [SettleDraft], by member id */
data class SettleProblems(val payees: Set<String>, val equivalents: Set<String>) {
    val isEmpty: Boolean get() = payees.isEmpty() && equivalents.isEmpty()
}

/**
 * The debt for each member with something open, see [openWithMe], or what is missing: a payee for
 * each, and a value in the home currency for a group in another currency
 *
 * @param open see [openWithMe]
 * @param isForeign whether the group is in another currency than the home currency
 * @param homeFractionDigits of the home currency
 */
fun SettleDraft.validate(
    open: Map<String, Long>,
    isForeign: Boolean,
    homeFractionDigits: Int
): Pair<Map<String, SettleDebt>, SettleProblems> {
    val debts = open.mapValues { (id, amount) ->
        val equivalent = if (isForeign) {
            equivalentTexts[id]?.let { parseAmountText(it, homeFractionDigits) }?.takeIf { it > 0 }
        } else {
            null
        }
        val signed = equivalent?.let { if (amount < 0) -it else it }
        SettleDebt(payees[id].orEmpty().trim(), amount, signed)
    }
    val problems = SettleProblems(
        payees = debts.filterValues { it.payee.isEmpty() }.keys,
        equivalents =
            if (isForeign) debts.filterValues { it.equivalent == null }.keys else emptySet()
    )
    return debts to problems
}

/**
 * A debt made when a group is settled
 *
 * @param amount positive if the payee owes the user
 * @param equivalent [amount] in the home currency, for a group in another currency
 */
data class SettleDebt(val payee: String, val amount: Long, val equivalent: Long?)
