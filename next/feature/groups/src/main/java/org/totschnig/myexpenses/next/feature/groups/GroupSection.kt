package org.totschnig.myexpenses.next.feature.groups

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.totschnig.myexpenses.designsystem.ActionChip
import org.totschnig.myexpenses.designsystem.DetailCard
import org.totschnig.myexpenses.designsystem.HintRow
import org.totschnig.myexpenses.designsystem.LinkRow
import org.totschnig.myexpenses.designsystem.NavigationRow
import org.totschnig.myexpenses.designsystem.PickDialog
import org.totschnig.myexpenses.designsystem.SectionTitle
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.transactions.ShownTransaction
import org.totschnig.myexpenses.next.core.ui.LocalAmountFormatter
import org.totschnig.myexpenses.next.data.groups.shares
import org.totschnig.myexpenses.next.data.groups.total

/** A debit of the user that can pay an expense of a group */
private val ShownTransaction.canBeShared get() = amount < 0 && !isTransfer && !isSplitPart

/**
 * The expense of a group a transaction paid, in its details: the group and the share of the user;
 * opens the group. Shown only for a transaction that paid one, sharing is offered by [GroupChip].
 */
@Composable
fun GroupSection(
    viewModel: GroupsViewModel,
    transaction: ShownTransaction,
    onOpen: (GroupStart) -> Unit
) {
    if (!transaction.canBeShared) return
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val group = groups?.map { it.group }?.find { it.expenseOf(transaction.id) != null } ?: return
    val expense = group.expenseOf(transaction.id) ?: return
    val formatter = LocalAmountFormatter.current
    val currency = viewModel.currencyOf(group)
    val myShare = shares(expense, group.members.map { it.id })[group.me.id] ?: 0L
    SectionTitle(stringResource(R.string.next_group_section))
    DetailCard {
        HintRow(
            stringResource(
                R.string.next_group_section_share,
                group.name,
                formatter.format(myShare, currency),
                formatter.format(expense.amount, currency)
            ),
            isFirst = true,
            icon = Icons.Outlined.Groups
        )
        LinkRow(
            stringResource(R.string.next_group_section_open),
            onClick = { onOpen(GroupStart(groupId = group.id)) }
        )
    }
}

/**
 * Chip for the [org.totschnig.myexpenses.designsystem.ActionChipRow] below the details of a debit
 * that paid no expense of a group yet, while there are open groups: starts the form of an expense
 * of the group the user picks, paid with this transaction
 */
@Composable
fun GroupChip(
    viewModel: GroupsViewModel,
    transaction: ShownTransaction,
    onOpen: (GroupStart) -> Unit
) {
    if (!transaction.canBeShared) return
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val all = groups?.map { it.group } ?: return
    if (all.any { it.expenseOf(transaction.id) != null }) return
    val open = all.filter { !it.isSettled }
    if (open.isEmpty()) return
    var pick by rememberSaveable { mutableStateOf(false) }
    fun start(groupId: String) = onOpen(
        GroupStart(groupId, transaction.id, transaction.payeeName.orEmpty())
    )
    ActionChip(
        text = stringResource(R.string.next_group_chip),
        icon = Icons.Outlined.Groups,
        onClick = { open.singleOrNull()?.let { start(it.id) } ?: run { pick = true } }
    )
    if (!pick) return
    val formatter = LocalAmountFormatter.current
    PickDialog(
        title = stringResource(R.string.next_group_pick),
        options = open,
        label = { it.name },
        value = { formatter.format(it.total, viewModel.currencyOf(it)) },
        onSelect = {
            pick = false
            start(it.id)
        },
        onDismiss = { pick = false }
    )
}

/**
 * In the evaluation of a trip: the group of its tag, or sharing the trip with others, which starts
 * a new group with the name and tag of the trip
 */
@Composable
fun TripGroupCard(
    viewModel: GroupsViewModel,
    tagId: Long,
    label: String,
    onOpen: (GroupStart) -> Unit
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val shown = groups ?: return
    val state = shown.find { it.group.tagId == tagId }
    val formatter = LocalAmountFormatter.current
    SectionTitle(stringResource(R.string.next_group_trip))
    DetailCard {
        if (state != null) {
            NavigationRow(
                title = state.group.name,
                supportingText = groupSummary(state),
                onClick = { onOpen(GroupStart(groupId = state.group.id)) },
                isFirst = true,
                value = formatter.format(state.group.total, viewModel.currencyOf(state.group))
            )
        } else {
            HintRow(stringResource(R.string.next_group_trip_hint), isFirst = true)
            LinkRow(
                stringResource(R.string.next_group_trip_create),
                onClick = { onOpen(GroupStart(newName = label, newTagId = tagId)) }
            )
        }
    }
}
