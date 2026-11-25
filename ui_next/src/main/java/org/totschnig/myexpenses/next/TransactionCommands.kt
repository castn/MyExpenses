package org.totschnig.myexpenses.next

import android.os.Bundle
import androidx.annotation.IdRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import java.util.Locale
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.activity.BaseActivity
import org.totschnig.myexpenses.activity.BaseActivity.Companion.PROGRESS_TAG
import org.totschnig.myexpenses.activity.ProtectedFragmentActivity
import org.totschnig.myexpenses.activity.RemapHandler
import org.totschnig.myexpenses.activity.SelectionHost
import org.totschnig.myexpenses.activity.TagHandler
import org.totschnig.myexpenses.activity.canBeEdited
import org.totschnig.myexpenses.activity.editTransactionIntent
import org.totschnig.myexpenses.compose.transactions.TransactionEvent
import org.totschnig.myexpenses.db2.SealedCheckResult
import org.totschnig.myexpenses.dialog.ConfirmationDialogFragment.Companion.KEY_COMMAND_POSITIVE
import org.totschnig.myexpenses.dialog.ProgressDialogFragment
import org.totschnig.myexpenses.dialog.select.SelectTransformToTransferTargetDialogFragment
import org.totschnig.myexpenses.dialog.select.SelectTransformToTransferTargetDialogFragment.Companion.KEY_IS_INCOME
import org.totschnig.myexpenses.dialog.select.SelectTransformToTransferTargetDialogFragment.Companion.KEY_SOURCE
import org.totschnig.myexpenses.dialog.select.SelectTransformToTransferTargetDialogFragment.Companion.TRANSFORM_TO_TRANSFER_REQUEST
import org.totschnig.myexpenses.model.CrStatus
import org.totschnig.myexpenses.model.PreDefinedPaymentMethod.Companion.translateIfPredefined
import org.totschnig.myexpenses.next.transactions.TemplatesActivity
import org.totschnig.myexpenses.provider.KEY_LABEL
import org.totschnig.myexpenses.provider.KEY_ROWID
import org.totschnig.myexpenses.provider.KEY_TRANSACTIONID
import org.totschnig.myexpenses.provider.filter.AmountCriterion
import org.totschnig.myexpenses.provider.filter.CategoryCriterion
import org.totschnig.myexpenses.provider.filter.CommentCriterion
import org.totschnig.myexpenses.provider.filter.MethodCriterion
import org.totschnig.myexpenses.provider.filter.Operation
import org.totschnig.myexpenses.provider.filter.PayeeCriterion
import org.totschnig.myexpenses.provider.filter.SimpleCriterion
import org.totschnig.myexpenses.provider.filter.TagCriterion
import org.totschnig.myexpenses.util.TextUtils
import org.totschnig.myexpenses.util.crashreporting.CrashHandler.Companion.report
import org.totschnig.myexpenses.util.safeMessage
import org.totschnig.myexpenses.viewmodel.ContentResolvingAndroidViewModel.DeleteState.DeleteComplete
import org.totschnig.myexpenses.viewmodel.ContentResolvingAndroidViewModel.DeleteState.DeleteProgress
import org.totschnig.myexpenses.viewmodel.KEY_ROW_IDS
import org.totschnig.myexpenses.viewmodel.MainViewModel
import org.totschnig.myexpenses.viewmodel.MyExpensesViewModel.SelectionInfo
import org.totschnig.myexpenses.viewmodel.data.BaseAccount
import org.totschnig.myexpenses.viewmodel.data.Transaction2

/**
 * The actions on transactions of the main screen: on a single one, e.g. from its details, and on the
 * selected ones of the account shown (the menu of the selection). Changes that need a confirmation
 * ask first and are done in [onPositive], which [activity] forwards.
 *
 * Create it in [MainActivity.onCreate], since it registers for results of dialogs and screens.
 */
class TransactionCommands(
    override val activity: ProtectedFragmentActivity,
    private val host: MainHost,
    override val viewModel: MainViewModel
) : SelectionHost {

    private val remapHandler = RemapHandler(this)
    private val tagHandler = TagHandler(this)
    private val confirmations = TransactionConfirmations(this)

    private val selection get() = viewModel.selectionState.value

    override val currentAccount: BaseAccount?
        get() = host.currentAccount

    private val currentFilter
        get() = viewModel.filterPersistence.getValue(viewModel.selectedAccountId.value)

    init {
        with(activity) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.bulkDeleteState.filterNotNull().collect { result ->
                        when (result) {
                            is DeleteProgress -> showProgressSnackBar(
                                getString(R.string.progress_dialog_deleting),
                                result.total,
                                result.count
                            )

                            is DeleteComplete -> {
                                showSnackBar(
                                    buildList {
                                        if (result.success > 0) {
                                            add(
                                                resources.getQuantityString(
                                                    R.plurals.delete_success,
                                                    result.success,
                                                    result.success
                                                )
                                            )
                                        }
                                        if (result.failure > 0) {
                                            add(deleteFailureMessage(null))
                                        }
                                    }.joinToString(" ")
                                )
                                viewModel.bulkDeleteCompleteShown()
                            }
                        }
                    }
                }
            }

            supportFragmentManager.setFragmentResultListener(
                TRANSFORM_TO_TRANSFER_REQUEST,
                this
            ) { _, bundle ->
                val isIncome = bundle.getBoolean(KEY_IS_INCOME)
                val target = bundle.getString(KEY_LABEL)
                val source = bundle.getString(KEY_SOURCE)
                val from = if (isIncome) target else source
                val to = if (isIncome) source else target
                showConfirmationDialog(
                    "TRANSFORM_TRANSFER",
                    getString(R.string.warning_transform_to_transfer, from, to),
                    R.id.TRANSFORM_TO_TRANSFER_COMMAND
                ) {
                    putAll(bundle)
                }
            }

            // Progress of "remap" as copies, see RemapHandler.remap
            viewModel.cloneAndRemapProgress.observe(this) { (first, second): Pair<Int, Int> ->
                val progressDialog = supportFragmentManager.findFragmentByTag(PROGRESS_TAG)
                    as? ProgressDialogFragment
                val totalProcessed = first + second
                if (progressDialog != null) {
                    if (totalProcessed < progressDialog.max) {
                        progressDialog.setProgress(totalProcessed)
                    } else {
                        if (second == 0) {
                            showSnackBar(R.string.clone_and_remap_result)
                        } else {
                            showSnackBar(
                                String.format(
                                    Locale.ROOT,
                                    "%d out of %d failed",
                                    second,
                                    totalProcessed
                                )
                            )
                        }
                        supportFragmentManager.beginTransaction().remove(progressDialog).commit()
                    }
                }
            }
        }
    }

    override fun finishActionMode() {
        viewModel.clearSelection()
    }

    override suspend fun checkSealed(itemIds: List<Long>): Boolean =
        viewModel.checkSealedStatus(itemIds, true).fold(
            onSuccess = {
                if (it.hasSealedAccount || it.hasSealedDebt) {
                    activity.warnSealed(it, itemIds.size > 1)
                    false
                } else {
                    true
                }
            },
            onFailure = {
                activity.showSnackBar(it.safeMessage)
                false
            }
        )

    /** An action on [transaction], e.g. from its details or its menu in the list */
    fun onTransactionEvent(event: TransactionEvent, transaction: Transaction2) {
        when (event) {
            TransactionEvent.ShowDetails -> activity.showDetails(
                transaction.id,
                transaction.isArchive,
                currentFilter.takeIf { transaction.isArchive },
                currentAccount?.sortOrder.takeIf { transaction.isArchive }
            )

            TransactionEvent.UnArchive -> confirmations.unarchive(transaction.id)

            TransactionEvent.Delete -> activity.lifecycleScope.launch {
                if (transaction.isArchive) {
                    confirmations.deleteArchive(transaction)
                } else {
                    confirmations.delete(listOf(transaction.id to transaction.crStatus))
                }
            }

            TransactionEvent.Edit -> edit(transaction)

            TransactionEvent.CreateTemplate -> activity.startActivity(
                TemplatesActivity.fromTransaction(activity, transaction.id)
            )

            TransactionEvent.UnDelete -> undelete(listOf(transaction.id))

            TransactionEvent.Select ->
                viewModel.selectionState.value =
                    listOf(SelectionInfo(transaction))

            TransactionEvent.Ungroup -> confirmations.ungroupSplit(transaction)

            TransactionEvent.Unlink -> confirmations.unlinkTransfer(transaction)

            TransactionEvent.TransformToTransfer ->
                SelectTransformToTransferTargetDialogFragment.newInstance(transaction)
                    .show(activity.supportFragmentManager, "SELECT_ACCOUNT")

            TransactionEvent.AddFilterCategory -> addFilterCriterion(
                CategoryCriterion(transaction.categoryPath!!, transaction.catId!!)
            )

            TransactionEvent.AddFilterPayee -> addFilterCriterion(
                transaction.party!!.let { PayeeCriterion(it.name, it.id!!) }
            )

            TransactionEvent.AddFilterAmount -> addFilterCriterion(
                AmountCriterion(
                    operation = Operation.EQ,
                    values = listOf(transaction.displayAmount.amountMinor),
                    currency = transaction.displayAmount.currencyUnit.code,
                    sign = transaction.displayAmount.amountMinor > 0
                )
            )

            TransactionEvent.AddFilterMethod -> addFilterCriterion(
                MethodCriterion(
                    transaction.methodLabel!!.translateIfPredefined(activity),
                    transaction.methodId!!
                )
            )

            TransactionEvent.AddFilterTag -> addFilterCriterion(
                TagCriterion(
                    transaction.tagList.joinToString { it.label },
                    transaction.tagList.map { it.id }
                )
            )

            TransactionEvent.AddFilterComment -> addFilterCriterion(
                CommentCriterion(transaction.comment)
            )
        }
    }

    /** Whether the menu of the selection offers [itemId] for the transactions selected */
    fun isSelectionItemVisible(@IdRes itemId: Int): Boolean {
        val hasTransfer = selection.any { it.isTransfer }
        val hasSplit = selection.any { it.isSplit }
        val hasVoid = selection.any { it.crStatus == CrStatus.VOID }
        val hasTrade = selection.any { it.isPortfolio }
        return when (itemId) {
            R.id.REMAP_ACCOUNT_COMMAND -> host.accountCount > 1 && !hasTrade

            R.id.REMAP_PAYEE_COMMAND -> !hasTransfer && !hasTrade

            R.id.REMAP_CATEGORY_COMMAND -> !hasSplit

            R.id.REMAP_METHOD_COMMAND -> !hasTransfer && !hasTrade

            R.id.SPLIT_TRANSACTION_COMMAND -> !hasSplit && !hasVoid

            R.id.LINK_TRANSFER_COMMAND ->
                selection.count() == 2 &&
                    !hasSplit && !hasTransfer && !hasVoid &&
                    viewModel.canLinkSelection()

            R.id.UNDELETE_COMMAND -> hasVoid

            else -> true
        }
    }

    /** [itemId] was chosen in the menu of the selection */
    fun onSelectionItemClicked(@IdRes itemId: Int): Boolean {
        if (remapHandler.handleActionItemClick(itemId)) return true
        when (itemId) {
            R.id.DELETE_COMMAND -> confirmations.delete(selection.map { it.id to it.crStatus })
            R.id.MAP_TAG_COMMAND -> tagHandler.tag()
            R.id.SPLIT_TRANSACTION_COMMAND -> confirmations.split(selection.map { it.id })
            R.id.LINK_TRANSFER_COMMAND -> confirmations.linkTransfer(selection.map { it.id })
            R.id.SELECT_ALL_COMMAND -> viewModel.selectAllState.value = true
            R.id.UNDELETE_COMMAND -> undelete(selection.map { it.id })
            else -> return false
        }
        return true
    }

    /** The user confirmed one of the actions here; false if [args] are not for one of them */
    fun onPositive(args: Bundle, checked: Boolean): Boolean {
        when (args.getInt(KEY_COMMAND_POSITIVE)) {
            R.id.DELETE_COMMAND_DO -> {
                finishActionMode()
                viewModel.deleteTransactions(args.getLongArray(KEY_ROW_IDS)!!, checked)
            }

            R.id.REMAP_COMMAND -> {
                remapHandler.remap(args, checked)
                finishActionMode()
            }

            R.id.SPLIT_TRANSACTION_COMMAND -> {
                finishActionMode()
                val ids = args.getLongArray(KEY_ROW_IDS)!!
                viewModel.split(ids).observe(activity) { result ->
                    activity.showSnackBar(activity.splitMessage(result, ids.size))
                }
            }

            R.id.UNGROUP_SPLIT_COMMAND -> {
                viewModel.revokeSplit(args.getLong(KEY_ROWID)).observe(activity) { result ->
                    result.onSuccess {
                        activity.showSnackBar(
                            activity.getString(R.string.ungroup_split_transaction_success)
                        )
                    }.onFailure {
                        report(it)
                        activity.showSnackBar(it.safeMessage)
                    }
                }
            }

            R.id.LINK_TRANSFER_COMMAND -> {
                viewModel.linkTransfer(args.getLongArray(KEY_ROW_IDS)!!)
                    .observeAndReportFailure(activity)
                viewModel.linkTransfer(
                    args.getLongArray(KEY_ROW_IDS)!!
                ).observeAndReportFailure(activity)
            }

            R.id.UNLINK_TRANSFER_COMMAND ->
                viewModel.unlinkTransfer(args.getLong(KEY_ROWID)).observeAndReportFailure(activity)

            R.id.TRANSFORM_TO_TRANSFER_COMMAND -> {
                val transactionId = args.getLong(KEY_TRANSACTIONID)
                activity.lifecycleScope.launch {
                    if (checkSealed(listOf(transactionId))) {
                        viewModel.transformToTransfer(transactionId, args.getLong(KEY_ROWID))
                            .observeAndReportFailure(activity)
                    }
                }
            }

            R.id.UNARCHIVE_COMMAND -> viewModel.unarchive(args.getLong(KEY_ROWID))

            else -> return false
        }
        return true
    }

    private fun addFilterCriterion(criterion: SimpleCriterion<*>) {
        activity.lifecycleScope.launch { currentFilter.addCriterion(criterion) }
    }

    private fun edit(transaction: Transaction2) {
        activity.lifecycleScope.launch {
            if (checkSealed(listOf(transaction.id))) {
                when {
                    transaction.transferPeerIsArchived == true ->
                        activity.showSnackBar(R.string.warning_archived_transfer_cannot_be_edited)

                    // Trades of portfolios are only shown, they are no longer entered in the app
                    transaction.isPortfolio || transaction.transferPeerIsPortfolio == true -> Unit

                    transaction.canBeEdited ->
                        activity.startEdit(activity.editTransactionIntent(transaction.id))

                    // Splits and transfers are only shown and deleted, the menus offer no editing
                    else -> Unit
                }
            }
        }
    }

    private fun undelete(itemIds: List<Long>) {
        activity.lifecycleScope.launch {
            if (checkSealed(itemIds)) {
                viewModel.undeleteTransactions(itemIds).observe(activity) { result: Int ->
                    finishActionMode()
                    activity.showSnackBar(
                        "${activity.getString(R.string.menu_undelete_transaction)}: $result"
                    )
                }
            }
        }
    }
}

/** Why some of the transactions to change are not open for changes */
private fun BaseActivity.warnSealed(result: SealedCheckResult, multiple: Boolean) {
    val resIds = buildList {
        if (multiple) add(R.string.warning_account_for_transaction_is_closed)
        if (result.hasSealedAccount) add(R.string.object_sealed)
        if (result.hasSealedDebt) add(R.string.object_sealed_debt)
    }
    showSnackBar(TextUtils.concatResStrings(this, *resIds.toIntArray()))
}

/** The result of grouping [count] transactions to a split */
private fun BaseActivity.splitMessage(result: Result<Boolean>, count: Int) = result.fold(
    onSuccess = {
        when {
            !it -> getString(R.string.split_transaction_not_possible)
            count > 1 -> getString(R.string.split_transaction_group_success, count)
            else -> getString(R.string.split_transaction_one_success)
        }
    },
    onFailure = {
        report(it)
        it.safeMessage
    }
)

private fun LiveData<Result<Unit>>.observeAndReportFailure(activity: BaseActivity) {
    observe(activity) { result ->
        result.onFailure {
            report(it)
            activity.showSnackBar(it.safeMessage)
        }
    }
}
