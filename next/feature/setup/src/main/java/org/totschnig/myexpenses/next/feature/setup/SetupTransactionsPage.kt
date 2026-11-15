package org.totschnig.myexpenses.next.feature.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.ui.rememberMonthFormatter
import org.totschnig.myexpenses.next.core.ui.shownOrLeave
import org.totschnig.myexpenses.next.core.ui.transactions.FixedTransactionsScreen
import org.totschnig.myexpenses.next.data.setup.SetupCash

/**
 * The debits without category of the payee of [key], to decide on its category, or the cash
 * withdrawals without category for [SetupCash.KEY], to check that they are cash. Once they all
 * have one, e.g. given in their details, the page leaves.
 */
@Composable
internal fun SetupTransactionsPage(
    viewModel: SetupViewModel,
    transactions: SetupTransactions,
    key: SetupKey.Transactions,
    onBack: () -> Unit
) {
    val payees by viewModel.payees.collectAsStateWithLifecycle()
    val cash by viewModel.cash.collectAsStateWithLifecycle()
    val isCash = key.payeeKey == SetupCash.KEY
    val shown = shownOrLeave(
        if (isCash) {
            cash?.cash?.let {
                Shown(it.transactionIds, it.transactions.lastOrNull()?.date ?: it.since)
            }
        } else {
            payees?.find { it.counterpart.key == key.payeeKey }?.let {
                Shown(it.transactionIds, it.since)
            }
        },
        isLoaded = if (isCash) cash != null else payees != null,
        onGone = onBack
    ) ?: return
    val ids = shown.ids
    LaunchedEffect(ids) { transactions.list.show(key.title, ids) }
    val month = rememberMonthFormatter()
    FixedTransactionsScreen(
        title = key.title,
        subtitle = pluralStringResource(
            R.plurals.next_setup_payee_transactions,
            ids.size,
            ids.size,
            month.format(shown.since)
        ),
        onBack = onBack
    ) {
        transactions.list.List(it, transactions.details)
    }
}

/** The transactions listed and the date of the first of them */
private data class Shown(val ids: List<Long>, val since: LocalDate)
