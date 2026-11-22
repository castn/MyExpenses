package org.totschnig.myexpenses.next

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.activity.SelectionHost
import org.totschnig.myexpenses.dialog.ConfirmationDialogFragment
import org.totschnig.myexpenses.dialog.ConfirmationDialogFragment.Companion.KEY_CHECKBOX_LABEL
import org.totschnig.myexpenses.model.CrStatus
import org.totschnig.myexpenses.provider.KEY_ROWID
import org.totschnig.myexpenses.viewmodel.KEY_ROW_IDS
import org.totschnig.myexpenses.viewmodel.data.Transaction2

/**
 * The questions before transactions are changed: each one asks, once [SelectionHost.checkSealed]
 * allows the change, and the answer goes to [TransactionCommands.onPositive]
 */
internal class TransactionConfirmations(private val host: SelectionHost) {

    private val activity get() = host.activity

    fun delete(transactions: List<Pair<Long, CrStatus>>) {
        val hasReconciled = transactions.any { it.second == CrStatus.RECONCILED }
        val hasNotVoid = transactions.any { it.second != CrStatus.VOID }
        val itemIds = transactions.map { it.first }
        activity.lifecycleScope.launch {
            if (host.checkSealed(itemIds)) {
                var message = activity.resources.getQuantityString(
                    R.plurals.warning_delete_transaction,
                    transactions.size,
                    transactions.size
                )
                if (hasReconciled) {
                    message += " " + activity.getString(R.string.warning_delete_reconciled)
                }
                activity.showConfirmationDialog(
                    tag = "DELETE_TRANSACTION",
                    message = message,
                    commandPositive = R.id.DELETE_COMMAND_DO,
                    commandPositiveLabel = R.string.menu_delete
                ) {
                    putInt(
                        ConfirmationDialogFragment.KEY_TITLE,
                        R.string.dialog_title_warning_delete_transaction
                    )
                    if (hasNotVoid) {
                        putString(
                            KEY_CHECKBOX_LABEL,
                            activity.getString(R.string.mark_void_instead_of_delete)
                        )
                    }
                    putLongArray(KEY_ROW_IDS, itemIds.toLongArray())
                }
            }
        }
    }

    /** Deleting an archive deletes the transactions in it */
    suspend fun deleteArchive(transaction: Transaction2) {
        val count = withContext(Dispatchers.IO) {
            host.viewModel.childCount(transaction.id)
        }
        if (host.checkSealed(listOf(transaction.id))) {
            val message = buildString {
                append(activity.getString(R.string.warning_delete_archive, count))
                if (transaction.crStatus == CrStatus.RECONCILED) {
                    append(" ")
                    append(activity.getString(R.string.warning_delete_reconciled))
                }
            }
            activity.showConfirmationDialog(
                tag = "DELETE_TRANSACTION",
                message = message,
                commandPositive = R.id.DELETE_COMMAND_DO,
                commandPositiveLabel = R.string.menu_delete
            ) {
                putInt(
                    ConfirmationDialogFragment.KEY_TITLE,
                    R.string.dialog_title_warning_delete_archive
                )
                putLongArray(KEY_ROW_IDS, longArrayOf(transaction.id))
            }
        }
    }

    fun unarchive(transactionId: Long) {
        activity.showConfirmationDialog(
            tag = "UNARCHIVE",
            message = activity.getString(R.string.warning_unarchive),
            commandPositive = R.id.UNARCHIVE_COMMAND,
            commandPositiveLabel = R.string.menu_unpack
        ) {
            putLong(KEY_ROWID, transactionId)
        }
    }

    /** Groups [itemIds] to one split */
    fun split(itemIds: List<Long>) {
        activity.lifecycleScope.launch {
            if (host.checkSealed(itemIds)) {
                activity.showConfirmationDialog(
                    tag = "SPLIT_TRANSACTION",
                    message = activity.getString(R.string.warning_split_transactions),
                    commandPositive = R.id.SPLIT_TRANSACTION_COMMAND,
                    commandPositiveLabel = R.string.menu_split_transaction
                ) {
                    putLongArray(KEY_ROW_IDS, itemIds.toLongArray())
                }
            }
        }
    }

    fun ungroupSplit(transaction: Transaction2) {
        activity.showConfirmationDialog(
            tag = "UNSPLIT_TRANSACTION",
            message = activity.getString(R.string.warning_ungroup_split_transactions),
            commandPositive = R.id.UNGROUP_SPLIT_COMMAND,
            commandPositiveLabel = R.string.menu_ungroup_split_transaction
        ) {
            putLong(KEY_ROWID, transaction.id)
        }
    }

    /** Links the two transactions [itemIds] to a transfer */
    fun linkTransfer(itemIds: List<Long>) {
        activity.lifecycleScope.launch {
            if (host.checkSealed(itemIds)) {
                activity.showConfirmationDialog(
                    tag = "LINK_TRANSFER",
                    message = activity.getString(R.string.warning_link_transfer) + " " +
                        activity.getString(R.string.continue_confirmation),
                    commandPositive = R.id.LINK_TRANSFER_COMMAND,
                    commandPositiveLabel = R.string.menu_create_transfer
                ) {
                    putLongArray(KEY_ROW_IDS, itemIds.toLongArray())
                }
            }
        }
    }

    fun unlinkTransfer(transaction: Transaction2) {
        activity.showConfirmationDialog(
            tag = "UNLINK_TRANSFER",
            message = activity.getString(R.string.warning_unlink_transfer),
            commandPositive = R.id.UNLINK_TRANSFER_COMMAND,
            commandPositiveLabel = R.string.menu_unlink_transfer
        ) {
            putLong(KEY_ROWID, transaction.id)
        }
    }
}
