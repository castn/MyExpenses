package org.totschnig.myexpenses.next

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import org.totschnig.myexpenses.compose.transactions.FutureCriterion
import org.totschnig.myexpenses.compose.transactions.TransactionEventHandler
import org.totschnig.myexpenses.compose.transactions.TransactionListContent
import org.totschnig.myexpenses.viewmodel.ContentResolvingAndroidViewModel.DeleteState.DeleteProgress
import org.totschnig.myexpenses.viewmodel.MainViewModel
import org.totschnig.myexpenses.viewmodel.data.HeaderDataEmpty
import org.totschnig.myexpenses.viewmodel.data.PageAccount
import org.totschnig.myexpenses.viewmodel.data.Transaction2

/**
 * The transactions of [account] on its page: loads the header with the sums and the paged rows and
 * hands them to [transactionList] together with the selection, once the header is known
 *
 * @param accountCount number of accounts, e.g. whether transfers can be offered
 * @param onEvent actions on a single transaction, e.g. from its details
 * @param onSelectAllTooLarge "select all" was asked for a list that is not fully loaded
 */
@Composable
fun AccountTransactions(
    viewModel: MainViewModel,
    account: PageAccount,
    accountCount: Int,
    onEvent: TransactionEventHandler,
    onSelectAllTooLarge: () -> Unit,
    transactionList: @Composable ColumnScope.(TransactionListContent) -> Unit
) {
    // A closed account allows no changes, so nothing stays selected
    LaunchedEffect(account.sealed) {
        if (account.sealed) viewModel.selectionState.value = emptyList()
    }
    val headerData by remember(account.queryKey, account.openingBalance) {
        viewModel.headerData(account, v2 = true)
    }.collectAsState()
    val filter by remember(account.id) {
        viewModel.filterPersistence.getValue(account.id).whereFilter
    }.collectAsState(null)
    val bulkDeleteState by viewModel.bulkDeleteState.collectAsState(initial = null)
    val futureCriterion by viewModel.futureCriterion.collectAsState(FutureCriterion.EndOfDay)
    Column(modifier = Modifier.fillMaxSize()) {
        val header = headerData.takeIf { it !is HeaderDataEmpty } ?: return@Column
        val lazyPagingItems = viewModel.getTransactions(account).collectAsLazyPagingItems()
        val modificationAllowed = !account.sealed && bulkDeleteState !is DeleteProgress
        if (!account.sealed) {
            SelectAll(viewModel, lazyPagingItems, onSelectAllTooLarge)
        }
        transactionList(
            TransactionListContent(
                lazyPagingItems = lazyPagingItems,
                headerData = header,
                selectionHandler = viewModel.selectionHandler.takeIf { modificationAllowed },
                onEvent = onEvent,
                modificationAllowed = modificationAllowed,
                accountCount = accountCount,
                isFiltered = filter != null,
                futureCriterion = futureCriterion
            )
        )
    }
}

/** Selects every row once "select all" was asked for, if all rows are loaded */
@Composable
private fun SelectAll(
    viewModel: MainViewModel,
    lazyPagingItems: LazyPagingItems<Transaction2>,
    onTooLarge: () -> Unit
) {
    LaunchedEffect(viewModel.selectAllState.value) {
        if (!viewModel.selectAllState.value) return@LaunchedEffect
        val isComplete = lazyPagingItems.loadState.prepend.endOfPaginationReached &&
            lazyPagingItems.loadState.append.endOfPaginationReached
        if (isComplete) {
            for (index in 0 until lazyPagingItems.itemCount) {
                val transaction = lazyPagingItems.peek(index) ?: continue
                viewModel.selectionHandler.selectConditional(transaction)
            }
        } else {
            onTooLarge()
        }
        viewModel.selectAllState.value = false
    }
}
