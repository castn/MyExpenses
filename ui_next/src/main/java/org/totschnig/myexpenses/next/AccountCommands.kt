package org.totschnig.myexpenses.next

import android.content.Intent
import android.os.Bundle
import androidx.core.os.BundleCompat
import androidx.lifecycle.lifecycleScope
import eltos.simpledialogfragment.SimpleDialog.OnDialogResultListener.BUTTON_POSITIVE
import eltos.simpledialogfragment.form.AmountInput
import eltos.simpledialogfragment.form.AmountInputHostDialog
import java.math.BigDecimal
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.activity.Action
import org.totschnig.myexpenses.activity.BackupRestoreActivity
import org.totschnig.myexpenses.activity.DistributionActivity
import org.totschnig.myexpenses.activity.HistoryActivity
import org.totschnig.myexpenses.activity.ManageBudgets
import org.totschnig.myexpenses.activity.ManageParties
import org.totschnig.myexpenses.activity.ProtectedFragmentActivity
import org.totschnig.myexpenses.dialog.ArchiveDialogFragment
import org.totschnig.myexpenses.dialog.BalanceDialogFragment
import org.totschnig.myexpenses.dialog.ConfirmationDialogFragment.Companion.KEY_COMMAND_POSITIVE
import org.totschnig.myexpenses.model.AccountGrouping
import org.totschnig.myexpenses.model.KEY_ACCOUNT_GROUPING
import org.totschnig.myexpenses.model.KEY_ACCOUNT_GROUPING_GROUP
import org.totschnig.myexpenses.model.Money
import org.totschnig.myexpenses.preference.PrefKey
import org.totschnig.myexpenses.provider.DataBaseAccount.Companion.isAggregate
import org.totschnig.myexpenses.provider.KEY_ACCOUNTID
import org.totschnig.myexpenses.provider.KEY_AMOUNT
import org.totschnig.myexpenses.provider.KEY_CLEARED_TOTAL
import org.totschnig.myexpenses.provider.KEY_GROUPING
import org.totschnig.myexpenses.provider.KEY_LABEL
import org.totschnig.myexpenses.provider.KEY_RECONCILED_TOTAL
import org.totschnig.myexpenses.provider.KEY_ROWID
import org.totschnig.myexpenses.provider.TransactionProvider.TRANSACTIONS_URI
import org.totschnig.myexpenses.provider.filter.KEY_FILTER
import org.totschnig.myexpenses.util.formatMoney
import org.totschnig.myexpenses.util.safeMessage
import org.totschnig.myexpenses.viewmodel.MainViewModel
import org.totschnig.myexpenses.viewmodel.data.AggregateAccount
import org.totschnig.myexpenses.viewmodel.data.BaseAccount
import org.totschnig.myexpenses.viewmodel.data.FullAccount

private const val DIALOG_TAG_NEW_BALANCE = "NEW_BALANCE"

/**
 * The commands of the menu of the account shown ([org.totschnig.myexpenses.dialog.MenuItem]), and
 * of the main screen when the data cannot be loaded: [dispatch] runs them, [isMenuItemVisible]
 * tells which ones the account offers. Answers of their dialogs come back in [onPositive] and
 * [onResult], which [activity] forwards.
 */
class AccountCommands(
    private val activity: ProtectedFragmentActivity,
    private val host: MainHost,
    private val viewModel: MainViewModel,
    private val export: AccountExport
) {

    private val currentAccount get() = host.currentAccount

    private val currentFilter
        get() = viewModel.filterPersistence.getValue(viewModel.selectedAccountId.value)

    /** Runs [command], false if it is not one of the commands of the account */
    fun dispatch(command: Int, tag: Any?): Boolean {
        val account = currentAccount
        val fullAccount = account as? FullAccount
        when (command) {
            R.id.BACKUP_COMMAND -> startBackupRestore(BackupRestoreActivity.ACTION_BACKUP)

            R.id.RESTORE_COMMAND -> startBackupRestore(BackupRestoreActivity.ACTION_RESTORE)

            R.id.SHOW_STATUS_HANDLE_COMMAND -> activity.lifecycleScope.launch {
                viewModel.showStatusHandle.set(tag as Boolean)
            }

            R.id.NEW_BALANCE_COMMAND -> fullAccount?.let(::askNewBalance)

            R.id.BALANCE_COMMAND -> fullAccount?.let(::askBalance)

            R.id.SYNC_COMMAND -> fullAccount?.let(::syncNow)

            R.id.FINTS_SYNC_COMMAND -> fullAccount?.takeIf { it.bankId != null }?.let {
                activity.bankingFeature.startSyncFragment(
                    it.bankId!!,
                    it.id,
                    it.type.id,
                    activity.supportFragmentManager
                )
            }

            R.id.SAFE_MODE_COMMAND -> enableSafeMode()

            R.id.ARCHIVE_COMMAND -> fullAccount?.let {
                ArchiveDialogFragment.newInstance(it)
                    .show(activity.supportFragmentManager, "ARCHIVE")
            }

            R.id.RESET_COMMAND -> account?.let(export::checkReset)

            R.id.HISTORY_COMMAND -> account?.let { open(HistoryActivity::class.java, it) }

            R.id.DISTRIBUTION_COMMAND ->
                account?.let { open(DistributionActivity::class.java, it) }

            R.id.BUDGET_COMMAND ->
                activity.startActivity(Intent(activity, ManageBudgets::class.java))

            R.id.MANAGE_PARTIES_COMMAND -> activity.startActivity(
                Intent(activity, ManageParties::class.java).setAction(Action.MANAGE.name)
            )

            else -> return false
        }
        return true
    }

    /** Whether the menu of [account] offers [itemId] */
    fun isMenuItemVisible(account: BaseAccount?, itemId: Int): Boolean {
        val sumInfo = host.sumInfo.value
        val fullAccount = account as? FullAccount
        val isReal = fullAccount != null && !fullAccount.isAggregate
        return when {
            itemId == R.id.SEARCH_COMMAND -> sumInfo.hasItems

            itemId == R.id.DISTRIBUTION_COMMAND -> sumInfo.mappedCategories

            fullAccount?.isPortfolio == true -> itemId == R.id.TUNE_COMMAND

            else -> when (itemId) {
                R.id.SYNC_COMMAND -> fullAccount?.syncAccountName != null

                R.id.HISTORY_COMMAND, R.id.RESET_COMMAND -> sumInfo.hasItems

                R.id.BALANCE_COMMAND ->
                    isReal && fullAccount.type.supportsReconciliation && !fullAccount.sealed

                R.id.FINTS_SYNC_COMMAND -> fullAccount?.bankId != null

                R.id.ARCHIVE_COMMAND -> isReal && !fullAccount.sealed && sumInfo.hasItems

                R.id.SHOW_STATUS_HANDLE_COMMAND -> fullAccount?.reconciliationAvailable == true

                else -> true
            }
        }
    }

    /** The user confirmed the reconciliation of an account in the [BalanceDialogFragment] */
    fun onPositive(args: Bundle, checked: Boolean) {
        if (args.getInt(KEY_COMMAND_POSITIVE) == R.id.BALANCE_COMMAND_DO) {
            viewModel.balanceAccount(args.getLong(KEY_ROWID), checked)
                .observe(activity) { result ->
                    result.onFailure { activity.showSnackBar(it.safeMessage) }
                }
        }
    }

    /**
     * The user entered a new balance: opens a new transaction with the difference, false if
     * [dialogTag] is not that dialog
     */
    fun onResult(dialogTag: String, which: Int, extras: Bundle): Boolean {
        if (dialogTag != DIALOG_TAG_NEW_BALANCE) return false
        val account = currentAccount as? FullAccount
        if (which == BUTTON_POSITIVE && account != null) {
            val newBalance =
                BundleCompat.getSerializable(extras, KEY_AMOUNT, BigDecimal::class.java)!!
            activity.lifecycleScope.launch {
                host.createRowIntent(isIncome = false)?.let {
                    it.putExtra(
                        KEY_AMOUNT,
                        newBalance - Money(account.currencyUnit, account.currentBalance).amountMajor
                    )
                    activity.startEdit(it)
                }
            }
        }
        return true
    }

    private fun startBackupRestore(action: String) {
        activity.startActivity(
            Intent(activity, BackupRestoreActivity::class.java).setAction(action)
        )
    }

    private fun askNewBalance(account: FullAccount) {
        AmountInputHostDialog.build().title(R.string.new_balance)
            .fields(
                AmountInput.plain(KEY_AMOUNT)
                    .label(R.string.new_balance)
                    .fractionDigits(account.currencyUnit.fractionDigits)
                    .withTypeSwitch(account.currentBalance > 0)
            ).show(activity, DIALOG_TAG_NEW_BALANCE)
    }

    private fun askBalance(account: FullAccount) {
        if (!account.hasCleared) {
            activity.showSnackBar(R.string.dialog_command_disabled_balance)
            return
        }
        val formatter = activity.currencyFormatter
        BalanceDialogFragment.newInstance(
            Bundle().apply {
                putLong(KEY_ROWID, account.id)
                putString(KEY_LABEL, account.label)
                putString(
                    KEY_RECONCILED_TOTAL,
                    formatter.formatMoney(Money(account.currencyUnit, account.reconciledTotal))
                )
                putString(
                    KEY_CLEARED_TOTAL,
                    formatter.formatMoney(Money(account.currencyUnit, account.clearedTotal))
                )
            }
        ).show(activity.supportFragmentManager, "BALANCE_ACCOUNT")
    }

    private fun syncNow(account: FullAccount) {
        val accountName = account.syncAccountName ?: return
        val syncAll = activity.prefHandler.getBoolean(PrefKey.SYNC_NOW_ALL, false)
        activity.requestSync(accountName = accountName, uuid = account.uuid.takeUnless { syncAll })
    }

    private fun enableSafeMode() {
        activity.prefHandler.putBoolean(PrefKey.DB_SAFE_MODE, true)
        viewModel.triggerAccountListRefresh()
        activity.contentResolver.notifyChange(TRANSACTIONS_URI, null, false)
    }

    /** Opens [screen] for [account] with its grouping and filter */
    private fun open(screen: Class<*>, account: BaseAccount) {
        val intent = Intent(activity, screen)
        if (account is AggregateAccount) {
            val accountGrouping = account.accountGrouping
            intent.putExtra(KEY_ACCOUNT_GROUPING, accountGrouping.name)
            intent.putExtra(
                KEY_ACCOUNT_GROUPING_GROUP,
                when (accountGrouping) {
                    AccountGrouping.CURRENCY -> account.currency
                    AccountGrouping.FLAG -> account.flagId.toString()
                    AccountGrouping.TYPE -> account.typeId.toString()
                    else -> "Unit"
                }
            )
        } else {
            intent.putExtra(KEY_ACCOUNTID, account.id)
        }
        intent.putExtra(KEY_GROUPING, account.grouping)
        currentFilter.whereFilter.value?.let { intent.putExtra(KEY_FILTER, it) }
        activity.startActivity(intent)
    }
}
