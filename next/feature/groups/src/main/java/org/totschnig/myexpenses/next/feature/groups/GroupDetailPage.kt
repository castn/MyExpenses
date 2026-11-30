package org.totschnig.myexpenses.next.feature.groups

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import java.time.format.FormatStyle
import org.totschnig.myexpenses.designsystem.ConfirmDialog
import org.totschnig.myexpenses.designsystem.DetailCard
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.HintRow
import org.totschnig.myexpenses.designsystem.InfoRow
import org.totschnig.myexpenses.designsystem.KeyFigure
import org.totschnig.myexpenses.designsystem.KeyFigures
import org.totschnig.myexpenses.designsystem.LinkRow
import org.totschnig.myexpenses.designsystem.LoadingBlock
import org.totschnig.myexpenses.designsystem.MenuButton
import org.totschnig.myexpenses.designsystem.MenuEntry
import org.totschnig.myexpenses.designsystem.NavigationRow
import org.totschnig.myexpenses.designsystem.SectionTitle
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.designsystem.TopBarAction
import org.totschnig.myexpenses.designsystem.theme.LocalSemanticColors
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.core.ui.LocalAmountFormatter
import org.totschnig.myexpenses.next.core.ui.rememberDateFormatter
import org.totschnig.myexpenses.next.core.ui.shareText
import org.totschnig.myexpenses.next.data.groups.ExpenseGroup
import org.totschnig.myexpenses.next.data.groups.GroupState
import org.totschnig.myexpenses.next.data.groups.MemberSettlement
import org.totschnig.myexpenses.next.data.groups.balances
import org.totschnig.myexpenses.next.data.groups.isWaiting
import org.totschnig.myexpenses.next.data.groups.settlementPlan
import org.totschnig.myexpenses.next.data.groups.total

/**
 * A group: total, the share of the user and what they paid; while open who pays whom, the balances
 * and the expenses, which can be added and changed; once settled what is left with each member,
 * which can be forgiven. The menu edits, shares, settles, reopens or deletes it.
 */
@Composable
internal fun GroupDetailPage(
    viewModel: GroupsViewModel,
    groupId: String,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit,
    openDebt: (Long) -> Unit
) {
    val state by remember(groupId) { viewModel.state(groupId) }.collectAsStateWithLifecycle(null)
    val group = state?.group
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val dateFormatter = rememberDateFormatter(FormatStyle.MEDIUM)
    val summary = group?.let { summaryText(it, viewModel.currencyOf(it), dateFormatter::format) }
    Box(Modifier.fillMaxSize()) {
        DetailScaffold(
            onBack = onBack,
            title = group?.name,
            actions = {
                if (group == null) return@DetailScaffold
                if (!group.isSettled) {
                    TopBarAction(Icons.Outlined.Edit, stringResource(R.string.next_group_edit)) {
                        viewModel.startGroup(group)
                        backStack.add(GroupKey.Form(group.id))
                    }
                }
                MenuButton(
                    entries = menu(group, viewModel) { action ->
                        when (action) {
                            MenuAction.Share -> summary?.let { context.shareText(group.name, it) }
                            MenuAction.Delete -> confirmDelete = true
                        }
                    },
                    contentDescription = stringResource(R.string.next_group_actions)
                )
            }
        ) {
            val shown = state
            if (shown == null) {
                LoadingBlock()
                return@DetailScaffold
            }
            GroupContent(shown, viewModel, backStack, openDebt)
        }
        if (group != null && !group.isSettled) {
            ExtendedFloatingActionButton(
                onClick = {
                    viewModel.startExpense(group)
                    backStack.add(GroupKey.Expense(group.id))
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.next_group_expense_add)) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.screen)
            )
        }
    }
    if (confirmDelete && group != null) {
        ConfirmDialog(
            title = stringResource(R.string.next_group_delete_title),
            text = stringResource(R.string.next_group_delete_text),
            confirmLabel = stringResource(R.string.next_group_delete),
            onConfirm = {
                confirmDelete = false
                viewModel.deleteGroup(group.id)
                onBack()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

/** What the menu does besides calling the view model */
private enum class MenuAction { Share, Delete }

@Composable
private fun menu(
    group: ExpenseGroup,
    viewModel: GroupsViewModel,
    onAction: (MenuAction) -> Unit
): List<MenuEntry> = listOfNotNull(
    MenuEntry(stringResource(R.string.next_group_share), Icons.Outlined.Share) {
        onAction(MenuAction.Share)
    },
    MenuEntry(stringResource(R.string.next_group_reopen), Icons.Outlined.LockOpen) {
        viewModel.reopen(group.id)
    }.takeIf { group.isSettled },
    MenuEntry(stringResource(R.string.next_group_delete), Icons.Outlined.Delete) {
        onAction(MenuAction.Delete)
    }
)

@Composable
private fun GroupContent(
    state: GroupState,
    viewModel: GroupsViewModel,
    backStack: NavBackStack<NavKey>,
    openDebt: (Long) -> Unit
) {
    val group = state.group
    val currency = viewModel.currencyOf(group)
    val formatter = LocalAmountFormatter.current
    val mine = group.balances().first { it.member.isMe }
    DetailCard {
        KeyFigures(
            listOf(
                KeyFigure(
                    stringResource(R.string.next_group_total),
                    formatter.format(group.total, currency)
                ),
                KeyFigure(
                    stringResource(R.string.next_group_my_share),
                    formatter.format(mine.share, currency)
                ),
                KeyFigure(
                    stringResource(R.string.next_group_i_paid),
                    formatter.format(mine.paid, currency)
                )
            )
        )
    }
    if (group.isSettled) {
        Settlement(state, currency, viewModel, openDebt)
    } else {
        Plan(group, currency)
        if (group.expenses.isNotEmpty()) {
            Button(
                onClick = {
                    viewModel.startSettle(group)
                    backStack.add(GroupKey.Settle(group.id))
                },
                modifier = Modifier.padding(top = Spacing.content)
            ) { Text(stringResource(R.string.next_group_settle)) }
        }
        Balances(group, currency)
    }
    Expenses(group, currency, viewModel, backStack)
}

@Composable
private fun Plan(group: ExpenseGroup, currency: CurrencyInfo) {
    val formatter = LocalAmountFormatter.current
    val plan = settlementPlan(group.balances())
    SectionTitle(stringResource(R.string.next_group_plan))
    DetailCard {
        if (plan.isEmpty()) {
            HintRow(stringResource(R.string.next_group_plan_even), isFirst = true)
            return@DetailCard
        }
        plan.forEachIndexed { index, transfer ->
            val from = group.member(transfer.from)?.let { memberName(it) }.orEmpty()
            val to = group.member(transfer.to)?.let { memberName(it) }.orEmpty()
            InfoRow(
                stringResource(R.string.next_group_transfer, from, to),
                formatter.format(transfer.amount, currency),
                isFirst = index == 0
            )
        }
    }
}

@Composable
private fun Balances(group: ExpenseGroup, currency: CurrencyInfo) {
    if (group.expenses.isEmpty()) return
    val formatter = LocalAmountFormatter.current
    val colors = LocalSemanticColors.current
    SectionTitle(stringResource(R.string.next_group_balances))
    DetailCard {
        group.balances().forEachIndexed { index, balance ->
            InfoRow(
                memberName(balance.member),
                formatter.format(balance.balance, currency),
                isFirst = index == 0,
                valueColor = colors.amountColor(balance.balance.compareTo(0)),
                supportingText = stringResource(
                    R.string.next_group_balance_detail,
                    formatter.format(balance.paid, currency),
                    formatter.format(balance.share, currency)
                )
            )
        }
    }
}

@Composable
private fun Settlement(
    state: GroupState,
    currency: CurrencyInfo,
    viewModel: GroupsViewModel,
    openDebt: (Long) -> Unit
) {
    val settlement = state.group.settlement ?: return
    val dateFormatter = rememberDateFormatter(FormatStyle.MEDIUM)
    val formatter = LocalAmountFormatter.current
    val colors = LocalSemanticColors.current
    var forgiving by remember { mutableStateOf<MemberSettlement?>(null) }
    SectionTitle(
        stringResource(R.string.next_group_settlement, dateFormatter.format(settlement.date))
    )
    DetailCard {
        if (state.settlements.isEmpty()) {
            HintRow(stringResource(R.string.next_group_plan_even), isFirst = true)
        }
        state.settlements.forEachIndexed { index, member ->
            InfoRow(
                settlementTitle(member.member, member.amount),
                formatter.format(member.amount, currency),
                isFirst = index == 0,
                valueColor = colors.amountColor(member.amount.compareTo(0)),
                supportingText = stateText(member, currency)
            )
            member.debt?.let { debt ->
                LinkRow(stringResource(R.string.next_group_open_debt), onClick = {
                    openDebt(debt.id)
                })
                if (member.isWaiting) {
                    LinkRow(stringResource(R.string.next_group_forgive), onClick = {
                        forgiving =
                            member
                    })
                }
            }
        }
        if (state.settlements.any { it.isWaiting }) {
            HintRow(stringResource(R.string.next_group_settlement_hint), icon = Icons.Outlined.Info)
        }
    }
    forgiving?.let { member ->
        val debt = member.debt ?: return@let
        ConfirmDialog(
            title = stringResource(R.string.next_group_forgive_title),
            text = stringResource(
                R.string.next_group_forgive_text,
                member.member.name,
                formatter.format(kotlin.math.abs(member.left), currency)
            ),
            confirmLabel = stringResource(R.string.next_group_forgive),
            onConfirm = {
                viewModel.forgive(debt.id)
                forgiving = null
            },
            onDismiss = { forgiving = null }
        )
    }
}

@Composable
private fun Expenses(
    group: ExpenseGroup,
    currency: CurrencyInfo,
    viewModel: GroupsViewModel,
    backStack: NavBackStack<NavKey>
) {
    val formatter = LocalAmountFormatter.current
    val dateFormatter = rememberDateFormatter(FormatStyle.MEDIUM)
    SectionTitle(stringResource(R.string.next_group_expenses))
    DetailCard {
        if (group.expenses.isEmpty()) {
            HintRow(stringResource(R.string.next_group_expenses_empty), isFirst = true)
            return@DetailCard
        }
        group.expenses.sortedByDescending { it.date }.forEachIndexed { index, expense ->
            val payer = group.member(expense.paidBy)?.let { memberName(it) }.orEmpty()
            val supporting =
                stringResource(
                    R.string.next_group_paid_by,
                    payer,
                    dateFormatter.format(expense.date)
                )
            val value = formatter.format(expense.amount, currency)
            if (group.isSettled) {
                InfoRow(expense.label, value, isFirst = index == 0)
            } else {
                NavigationRow(
                    title = expense.label,
                    supportingText = supporting,
                    onClick = {
                        viewModel.startExpense(group, expense)
                        backStack.add(GroupKey.Expense(group.id))
                    },
                    isFirst = index == 0,
                    value = value
                )
            }
        }
    }
}
