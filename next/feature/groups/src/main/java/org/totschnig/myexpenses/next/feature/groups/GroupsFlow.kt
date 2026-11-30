package org.totschnig.myexpenses.next.feature.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import org.totschnig.myexpenses.designsystem.DetailCard
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.EmptyState
import org.totschnig.myexpenses.designsystem.InfoRow
import org.totschnig.myexpenses.designsystem.LoadingBlock
import org.totschnig.myexpenses.designsystem.NavigationRow
import org.totschnig.myexpenses.designsystem.OverviewCard
import org.totschnig.myexpenses.designsystem.SectionTitle
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.designsystem.theme.LocalSemanticColors
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.ui.LocalAmountFormatter
import org.totschnig.myexpenses.next.data.groups.GroupState
import org.totschnig.myexpenses.next.data.groups.isWaiting
import org.totschnig.myexpenses.next.data.groups.openForMe
import org.totschnig.myexpenses.next.data.groups.total

/**
 * The pages of the groups on a back stack of their own ([GroupKey]): the list, a group, the forms
 * of a group and of an expense, and settling
 *
 * @param start where to start besides the list, e.g. an expense paid with a transaction
 * @param openDebt shows the debt made when settling
 */
@Composable
fun GroupsFlow(
    viewModel: GroupsViewModel,
    onClose: () -> Unit,
    openDebt: (Long) -> Unit,
    start: GroupStart? = null
) {
    val keys = buildList<NavKey> {
        add(GroupKey.List)
        start?.groupId?.let { add(GroupKey.Detail(it)) }
        if (start?.groupId != null && start.transactionId != null) {
            add(GroupKey.Expense(start.groupId))
        }
        if (start?.newName != null) add(GroupKey.Form())
    }
    val backStack = rememberNavBackStack(*keys.toTypedArray())
    val snackbar = remember { SnackbarHostState() }
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(start) {
        if (started || start == null) return@LaunchedEffect
        started = true
        val groupId = start.groupId
        when {
            groupId != null && start.transactionId != null ->
                viewModel.startExpenseOf(groupId, start.transactionId, start.label)

            start.newName != null -> viewModel.startGroup(
                name = start.newName,
                tagId = start.newTagId
            )
        }
    }
    fun back() {
        when (backStack.lastOrNull()) {
            is GroupKey.Form -> viewModel.cancelGroup()
            is GroupKey.Expense -> viewModel.cancelExpense()
            is GroupKey.Settle -> viewModel.cancelSettle()
            else -> {}
        }
        if (backStack.size > 1) backStack.removeLastOrNull() else onClose()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .safeDrawingPadding()
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = ::back,
            entryProvider = entryProvider {
                entry<GroupKey.List> { GroupListPage(viewModel, backStack, ::back) }
                entry<GroupKey.Detail> { key ->
                    GroupDetailPage(viewModel, key.groupId, backStack, ::back, openDebt)
                }
                entry<GroupKey.Form> { GroupFormPage(viewModel, ::back) }
                entry<GroupKey.Expense> { ExpenseFormPage(viewModel, ::back) }
                entry<GroupKey.Settle> { SettlePage(viewModel, ::back) }
            }
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    GroupMessages(viewModel, snackbar)
    SavedNavigation(viewModel, backStack)
}

/** After saving, a form gives way to what was saved */
@Composable
private fun SavedNavigation(viewModel: GroupsViewModel, backStack: NavBackStack<NavKey>) {
    val savedId = viewModel.groupForm.collectAsStateWithLifecycle().value.savedId
    val expenseSaved = viewModel.expenseForm.collectAsStateWithLifecycle().value.isSaved
    val settled = viewModel.settleForm.collectAsStateWithLifecycle().value.isSettled
    LaunchedEffect(savedId, expenseSaved, settled) {
        val last = backStack.lastOrNull()
        when {
            savedId != null -> {
                if (last is GroupKey.Form) backStack.removeLastOrNull()
                val saved = GroupKey.Detail(savedId)
                if (backStack.lastOrNull() != saved) backStack.add(saved)
            }

            expenseSaved -> if (last is GroupKey.Expense) backStack.removeLastOrNull()

            settled -> if (last is GroupKey.Settle) backStack.removeLastOrNull()

            else -> return@LaunchedEffect
        }
        viewModel.savedShown()
    }
}

@Composable
private fun GroupMessages(viewModel: GroupsViewModel, snackbar: SnackbarHostState) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    val refused = stringResource(R.string.next_group_refused)
    val reopenRefused = stringResource(R.string.next_group_reopen_refused)
    LaunchedEffect(message) {
        val text = when (message) {
            GroupMessage.Refused -> refused
            GroupMessage.ReopenRefused -> reopenRefused
            null -> return@LaunchedEffect
        }
        viewModel.messageShown()
        snackbar.showSnackbar(text)
    }
}

@Composable
private fun GroupListPage(
    viewModel: GroupsViewModel,
    backStack: NavBackStack<NavKey>,
    onBack: () -> Unit
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        DetailScaffold(onBack = onBack, title = stringResource(R.string.next_groups_title)) {
            when (val shown = groups) {
                null -> LoadingBlock()
                else -> GroupList(shown, viewModel) { backStack.add(GroupKey.Detail(it)) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                viewModel.startGroup()
                backStack.add(GroupKey.Form())
            },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.next_groups_add)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.screen)
        )
    }
}

@Composable
private fun GroupList(
    groups: List<GroupState>,
    viewModel: GroupsViewModel,
    onOpen: (String) -> Unit
) {
    if (groups.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.next_groups_empty),
            hint = stringResource(R.string.next_groups_empty_hint)
        )
        return
    }
    val formatter = LocalAmountFormatter.current
    val (settled, open) = groups.partition { it.group.isSettled }
    listOf(R.string.next_groups_open to open, R.string.next_groups_settled to settled)
        .filter { it.second.isNotEmpty() }
        .forEach { (title, shown) ->
            SectionTitle(stringResource(title))
            DetailCard {
                shown.forEachIndexed { index, state ->
                    val group = state.group
                    NavigationRow(
                        title = group.name,
                        supportingText = groupSummary(state),
                        onClick = { onOpen(group.id) },
                        isFirst = index == 0,
                        value = formatter.format(group.total, viewModel.currencyOf(group))
                    )
                }
            }
        }
}

/** E.g. "Me, Anna, Ben" for an open group, what is left to be paid for a settled one */
@Composable
internal fun groupSummary(state: GroupState): String {
    val group = state.group
    if (!group.isSettled) return group.members.map { memberName(it) }.joinToString()
    val waiting = state.settlements.filter { it.isWaiting }
    return if (waiting.isEmpty()) {
        stringResource(R.string.next_group_state_settled)
    } else {
        waiting.map { settlementTitle(it.member, it.left) }.joinToString()
    }
}

/**
 * Card of the overview with the groups that are open or wait for payments, shown while there are
 * some; opens the groups
 */
@Composable
fun GroupOverviewCard(viewModel: GroupsViewModel, onOpen: () -> Unit) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val active = groups.orEmpty().filter { state ->
        !state.group.isSettled || state.settlements.any { it.isWaiting }
    }
    if (active.isEmpty()) return
    val formatter = LocalAmountFormatter.current
    val colors = LocalSemanticColors.current
    OverviewCard(title = stringResource(R.string.next_groups_title), onClick = onOpen) {
        active.take(OVERVIEW_GROUPS).forEachIndexed { index, state ->
            val mine = state.openForMe
            InfoRow(
                state.group.name,
                formatter.format(mine, viewModel.currencyOf(state.group)),
                isFirst = index == 0,
                valueColor = colors.amountColor(mine.compareTo(0))
            )
        }
    }
}

/** The overview card shows this many groups */
private const val OVERVIEW_GROUPS = 3
