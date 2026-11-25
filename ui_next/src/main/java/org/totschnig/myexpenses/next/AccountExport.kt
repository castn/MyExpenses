package org.totschnig.myexpenses.next

import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import java.util.Locale
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.activity.BaseActivity.Companion.PROGRESS_TAG
import org.totschnig.myexpenses.activity.ProtectedFragmentActivity
import org.totschnig.myexpenses.dialog.ExportDialogFragment
import org.totschnig.myexpenses.dialog.progress.NewProgressDialogFragment
import org.totschnig.myexpenses.injector
import org.totschnig.myexpenses.model.AccountGrouping
import org.totschnig.myexpenses.model.ExportFormat
import org.totschnig.myexpenses.preference.PrefKey
import org.totschnig.myexpenses.provider.DataBaseAccount.Companion.isAggregate
import org.totschnig.myexpenses.provider.filter.FilterPersistence
import org.totschnig.myexpenses.provider.filter.KEY_FILTER
import org.totschnig.myexpenses.util.safeMessage
import org.totschnig.myexpenses.viewmodel.CompletedAction
import org.totschnig.myexpenses.viewmodel.ExportViewModel
import org.totschnig.myexpenses.viewmodel.MainViewModel
import org.totschnig.myexpenses.viewmodel.ModalProgressViewModel
import org.totschnig.myexpenses.viewmodel.OpenAction
import org.totschnig.myexpenses.viewmodel.ShareAction
import org.totschnig.myexpenses.viewmodel.data.AggregateAccount
import org.totschnig.myexpenses.viewmodel.data.BaseAccount
import org.totschnig.myexpenses.viewmodel.data.FullAccount

/**
 * Export and reset of the account shown: [checkReset] opens the [ExportDialogFragment], which hands
 * its choice to [start]; progress and result are shown in a [NewProgressDialogFragment], whose
 * actions come back in [onAction].
 *
 * Create it in [MainActivity.onCreate], since it collects the progress of the export.
 */
class AccountExport(
    private val activity: ProtectedFragmentActivity,
    private val viewModel: MainViewModel
) {

    private val exportViewModel = ViewModelProvider(activity)[ExportViewModel::class.java]
    private val progressViewModel = ViewModelProvider(activity)[ModalProgressViewModel::class.java]

    private val currentFilter: FilterPersistence
        get() = viewModel.filterPersistence.getValue(viewModel.selectedAccountId.value)

    init {
        activity.injector.inject(exportViewModel)
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                exportViewModel.publishProgress.collect { progress ->
                    progress?.let { progressViewModel.appendToMessage(it) }
                }
            }
        }
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                exportViewModel.result.collect { result ->
                    result?.let { (exportFormat, documentList) ->
                        onExported(exportFormat, documentList.map { it.uri })
                        exportViewModel.resultProcessed()
                    }
                }
            }
        }
    }

    private fun onExported(format: ExportFormat, uriList: List<Uri>) {
        val legacyShare = activity.prefHandler.getBoolean(PrefKey.PERFORM_SHARE, false) &&
            activity.shareTarget.isNotEmpty()
        progressViewModel.onTaskCompleted(
            buildList {
                if (!legacyShare && uriList.isNotEmpty()) {
                    if (format == ExportFormat.CSV) {
                        add(OpenAction(mimeType = format.mimeType, targets = uriList))
                    }
                    add(ShareAction(mimeType = format.mimeType, targets = uriList))
                }
            }
        )
        if (legacyShare && uriList.isNotEmpty()) {
            activity.baseViewModel.share(
                activity,
                uriList,
                activity.shareTarget,
                "text/" + format.name.lowercase(Locale.US)
            )
        }
    }

    /** Runs the export chosen in the [ExportDialogFragment], with the filter of the account shown */
    fun start(args: Bundle) {
        args.putParcelable(KEY_FILTER, currentFilter.whereFilter.value)
        activity.supportFragmentManager.beginTransaction()
            .add(
                NewProgressDialogFragment.newInstance(
                    activity.getString(R.string.pref_category_title_export)
                ),
                PROGRESS_TAG
            )
            .commitNow()
        exportViewModel.startExport(args)
    }

    /** An action on the exported files, chosen in the [NewProgressDialogFragment] */
    fun onAction(action: CompletedAction, index: Int?) {
        when (action) {
            is ShareAction -> activity.baseViewModel.share(
                activity,
                action.targets,
                "",
                action.mimeType
            )

            is OpenAction -> activity.startActionView(action.targets[index ?: 0], action.mimeType)

            else -> {}
        }
    }

    /** Opens the export of [account], telling why it cannot be reset, if so */
    fun checkReset(account: BaseAccount) {
        exportViewModel.checkAppDir().observe(activity) { result ->
            result.onSuccess {
                when {
                    // For aggregate accounts, sealed is checked for each account during export
                    account.isAggregate -> showDialog(account, emptyList())

                    (account as FullAccount).sealed ->
                        showDialog(account, listOf(R.string.account_closed))

                    else -> activity.lifecycleScope.launch {
                        viewModel.checkSealedStatus(account.id).onSuccess {
                            showDialog(
                                account,
                                listOfNotNull(
                                    R.string.object_sealed.takeIf { _ -> it.hasSealedAccount },
                                    R.string.object_sealed_debt.takeIf { _ -> it.hasSealedDebt }
                                )
                            )
                        }.onFailure {
                            activity.showSnackBar(it.safeMessage)
                        }
                    }
                }
            }.onFailure {
                activity.showDismissibleSnackBar(it.safeMessage)
            }
        }
    }

    private fun showDialog(account: BaseAccount, cannotResetConditions: List<Int>) {
        exportViewModel.hasExported(account).observe(activity) { hasExported ->
            ExportDialogFragment.newInstance(
                ExportDialogFragment.AccountInfo(
                    id = account.id,
                    label = account.labelV2(activity),
                    currency = account.currency,
                    cannotResetConditions = cannotResetConditions,
                    hasExported = hasExported,
                    isFiltered = currentFilter.whereFilter.value != null,
                    aggregate = (account as? AggregateAccount)?.let {
                        it.accountGrouping.name to when (it.accountGrouping) {
                            AccountGrouping.CURRENCY -> it.currency to null
                            AccountGrouping.FLAG -> it.flag.title(activity) to it.flag.id
                            AccountGrouping.TYPE -> it.type.title(activity) to it.type.id
                            AccountGrouping.NONE -> null
                        }
                    }
                )
            ).show(activity.supportFragmentManager, "EXPORT")
        }
    }
}
