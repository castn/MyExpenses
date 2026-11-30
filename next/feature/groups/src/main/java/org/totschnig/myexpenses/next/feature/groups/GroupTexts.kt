package org.totschnig.myexpenses.next.feature.groups

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.core.ui.LocalAmountFormatter
import org.totschnig.myexpenses.next.data.groups.ExpenseGroup
import org.totschnig.myexpenses.next.data.groups.GroupMember
import org.totschnig.myexpenses.next.data.groups.MemberSettlement
import org.totschnig.myexpenses.next.data.groups.SettleState
import org.totschnig.myexpenses.next.data.groups.balances
import org.totschnig.myexpenses.next.data.groups.settlementPlan
import org.totschnig.myexpenses.next.data.groups.total

/** "Me" for the user, else the name */
@Composable
internal fun memberName(member: GroupMember): String =
    if (member.isMe) stringResource(R.string.next_group_me) else member.name

/** E.g. "Ben owes you", following the sign of [amount], positive if the member owes the user */
@Composable
internal fun settlementTitle(member: GroupMember, amount: Long): String = when {
    amount > 0 -> stringResource(R.string.next_debt_owes_me, member.name)
    amount < 0 -> stringResource(R.string.next_debt_i_owe, member.name)
    else -> stringResource(R.string.next_debt_settled_with, member.name)
}

/** E.g. "30.00 € left" or "Settled" */
@Composable
internal fun stateText(settlement: MemberSettlement, currency: CurrencyInfo): String {
    val left = LocalAmountFormatter.current.format(kotlin.math.abs(settlement.left), currency)
    return when {
        settlement.debt == null -> stringResource(R.string.next_group_state_deleted)

        else -> when (settlement.state) {
            SettleState.Open -> stringResource(R.string.next_group_state_open)
            SettleState.Partly -> stringResource(R.string.next_group_state_partly, left)
            SettleState.Settled -> stringResource(R.string.next_group_state_settled)
            SettleState.Forgiven -> stringResource(R.string.next_group_state_forgiven, left)
        }
    }
}

/**
 * The group as text to share with the others: name and total, then who pays whom, then the
 * expenses
 */
@Composable
internal fun summaryText(
    group: ExpenseGroup,
    currency: CurrencyInfo,
    dates: (LocalDate) -> String
): String {
    val formatter = LocalAmountFormatter.current
    val names = group.members.associate { it.id to memberName(it) }
    val total = stringResource(R.string.next_group_total)
    val plan = settlementPlan(group.balances())
    val lines = plan.map { transfer ->
        stringResource(
            R.string.next_group_summary_line,
            names[transfer.from].orEmpty(),
            names[transfer.to].orEmpty(),
            formatter.format(transfer.amount, currency)
        )
    }
    val even = stringResource(R.string.next_group_plan_even)
    val expenses = group.expenses.sortedBy { it.date }.map { expense ->
        val payer = names[expense.paidBy].orEmpty()
        val amount = formatter.format(expense.amount, currency)
        "${dates(expense.date)} · ${expense.label} · $payer · $amount"
    }
    return buildString {
        appendLine("${group.name} · $total ${formatter.format(group.total, currency)}")
        appendLine()
        if (lines.isEmpty()) appendLine(even) else lines.forEach(::appendLine)
        if (expenses.isNotEmpty()) {
            appendLine()
            expenses.forEach(::appendLine)
        }
    }
}
