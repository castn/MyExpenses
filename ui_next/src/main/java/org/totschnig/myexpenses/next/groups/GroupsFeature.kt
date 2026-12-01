package org.totschnig.myexpenses.next.groups

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.next.BehindStatusBar
import org.totschnig.myexpenses.next.LocalNextNavigation
import org.totschnig.myexpenses.next.NextData
import org.totschnig.myexpenses.next.NextFeature
import org.totschnig.myexpenses.next.NextKey
import org.totschnig.myexpenses.next.NextNavigation
import org.totschnig.myexpenses.next.NextShell
import org.totschnig.myexpenses.next.core.model.transactions.ShownTransaction
import org.totschnig.myexpenses.next.feature.groups.GroupChip
import org.totschnig.myexpenses.next.feature.groups.GroupOverviewCard
import org.totschnig.myexpenses.next.feature.groups.GroupSection
import org.totschnig.myexpenses.next.feature.groups.GroupStart
import org.totschnig.myexpenses.next.feature.groups.GroupsFlow
import org.totschnig.myexpenses.next.feature.groups.GroupsViewModel
import org.totschnig.myexpenses.next.feature.groups.TripGroupCard
import org.totschnig.myexpenses.next.viewModelsOf

/**
 * Expenses shared with others: the group an expense of a transaction belongs to, in its details;
 * the pages of the groups, opened from the card of the overview, from the menu and from a trip
 */
class GroupsFeature(activity: ComponentActivity, data: NextData) : NextFeature {
    val viewModel by activity.viewModelsOf { GroupsViewModel(data.groups, data.ledgerSource, it) }

    @Composable
    override fun TransactionSections(transaction: ShownTransaction) {
        val navigation = LocalNextNavigation.current ?: return
        GroupSection(viewModel, transaction) { navigation.show(it.toKey()) }
    }

    @Composable
    override fun TransactionChips(transaction: ShownTransaction) {
        val navigation = LocalNextNavigation.current ?: return
        GroupChip(viewModel, transaction) { navigation.show(it.toKey()) }
    }

    @Composable
    override fun OverviewCard(navigation: NextNavigation) {
        GroupOverviewCard(viewModel) { navigation.show(NextKey.Groups()) }
    }

    /** In the evaluation of a trip: its group, or sharing it with others */
    @Composable
    fun TripCard(tagId: Long, label: String, navigation: NextNavigation) {
        TripGroupCard(viewModel, tagId, label) { navigation.show(it.toKey()) }
    }

    override fun onMenuCommand(command: Int, navigation: NextNavigation): Boolean {
        if (command != R.id.SHARED_EXPENSES_COMMAND) return false
        navigation.show(NextKey.Groups())
        return true
    }

    override fun EntryProviderScope<NavKey>.pages(shell: NextShell) {
        entry<NextKey.Groups> { key ->
            BehindStatusBar(MaterialTheme.colorScheme.surfaceContainer) {
                GroupsFlow(
                    viewModel,
                    onClose = { shell.navigation.close(key) },
                    openDebt = { shell.navigation.show(NextKey.Debts(openDebt = it)) },
                    start = key.toStart()
                )
            }
        }
    }
}

private fun GroupStart.toKey() = NextKey.Groups(groupId, transactionId, label, newName, newTagId)

private fun NextKey.Groups.toStart() = GroupStart(groupId, transactionId, label, newName, newTagId)
    .takeIf { groupId != null || newName != null }
