package org.totschnig.myexpenses.activity

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import androidx.core.os.BundleCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import eltos.simpledialogfragment.form.AmountInput
import eltos.simpledialogfragment.form.AmountInputHostDialog
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.contract.TransactionsContract.Transactions
import org.totschnig.myexpenses.contract.TransactionsContract.Transactions.TYPE_SPLIT
import org.totschnig.myexpenses.contract.TransactionsContract.Transactions.TYPE_TRANSFER
import org.totschnig.myexpenses.dialog.ArchiveDialogFragment
import org.totschnig.myexpenses.dialog.BalanceDialogFragment
import org.totschnig.myexpenses.dialog.ConfirmationDialogFragment.Companion.KEY_COMMAND_POSITIVE
import org.totschnig.myexpenses.dialog.ExportDialogFragment
import org.totschnig.myexpenses.dialog.progress.NewProgressDialogFragment
import org.totschnig.myexpenses.injector
import org.totschnig.myexpenses.model.AccountGrouping
import org.totschnig.myexpenses.model.ExportFormat
import org.totschnig.myexpenses.model.KEY_ACCOUNT_GROUPING
import org.totschnig.myexpenses.model.KEY_ACCOUNT_GROUPING_GROUP
import org.totschnig.myexpenses.model.Money
import org.totschnig.myexpenses.preference.PrefKey
import org.totschnig.myexpenses.provider.DataBaseAccount
import org.totschnig.myexpenses.provider.DataBaseAccount.Companion.isAggregate
import org.totschnig.myexpenses.provider.KEY_ACCOUNTID
import org.totschnig.myexpenses.provider.KEY_AMOUNT
import org.totschnig.myexpenses.provider.KEY_CLEARED_TOTAL
import org.totschnig.myexpenses.provider.KEY_COLOR
import org.totschnig.myexpenses.provider.KEY_CURRENCY
import org.totschnig.myexpenses.provider.KEY_GROUPING
import org.totschnig.myexpenses.provider.KEY_LABEL
import org.totschnig.myexpenses.provider.KEY_RECONCILED_TOTAL
import org.totschnig.myexpenses.provider.KEY_ROWID
import org.totschnig.myexpenses.provider.KEY_TRANSACTIONID
import org.totschnig.myexpenses.provider.TransactionDatabase.SQLiteDowngradeFailedException
import org.totschnig.myexpenses.provider.TransactionDatabase.SQLiteUpgradeFailedException
import org.totschnig.myexpenses.provider.TransactionProvider.TRANSACTIONS_URI
import org.totschnig.myexpenses.provider.filter.FilterPersistence
import org.totschnig.myexpenses.provider.filter.KEY_FILTER
import org.totschnig.myexpenses.ui.SnackbarAction
import org.totschnig.myexpenses.util.distrib.DistributionHelper
import org.totschnig.myexpenses.util.distrib.ReviewManager
import org.totschnig.myexpenses.util.formatMoney
import org.totschnig.myexpenses.util.safeMessage
import org.totschnig.myexpenses.viewmodel.CompletedAction
import org.totschnig.myexpenses.viewmodel.ExportViewModel
import org.totschnig.myexpenses.viewmodel.ModalProgressViewModel
import org.totschnig.myexpenses.viewmodel.MyExpensesViewModel
import org.totschnig.myexpenses.viewmodel.OpenAction
import org.totschnig.myexpenses.viewmodel.ShareAction
import org.totschnig.myexpenses.viewmodel.SumInfo
import org.totschnig.myexpenses.viewmodel.UpgradeHandlerViewModel
import org.totschnig.myexpenses.viewmodel.data.AggregateAccount
import org.totschnig.myexpenses.viewmodel.data.BaseAccount
import org.totschnig.myexpenses.viewmodel.data.FullAccount
import java.math.BigDecimal
import java.util.Locale
import java.util.Optional
import javax.inject.Inject
import kotlin.jvm.optionals.getOrNull

const val DIALOG_TAG_NEW_BALANCE = "NEW_BALANCE"

abstract class BaseMyExpenses<T : MyExpensesViewModel> : ProtectedFragmentActivity(),
    NewProgressDialogFragment.Host, ExportDialogFragment.Host {

    @Inject
    lateinit var reviewManager: ReviewManager

    lateinit var viewModel: T

    val upgradeHandlerViewModel: UpgradeHandlerViewModel by viewModels()
    private val exportViewModel: ExportViewModel by viewModels()
    private val progressViewModel: ModalProgressViewModel by viewModels()

    abstract val currentAccount: BaseAccount?

    val currentFilter: FilterPersistence
        get() = viewModel.filterPersistence.getValue(selectedAccountId)

    abstract val accountCount: Int

    abstract suspend fun accountForNewTransaction(): Optional<FullAccount>?

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        with(injector) {
            inject(upgradeHandlerViewModel)
            inject(exportViewModel)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                exportViewModel.publishProgress.collect { progress ->
                    progress?.let {
                        progressViewModel.appendToMessage(it)
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                exportViewModel.result.collect { result ->
                    result?.let { (exportFormat, documentList) ->
                        val legacyShare =
                            prefHandler.getBoolean(
                                PrefKey.PERFORM_SHARE,
                                false
                            ) && shareTarget.isNotEmpty()
                        val uriList = documentList.map { it.uri }
                        progressViewModel.onTaskCompleted(
                            buildList {
                                if (!legacyShare && documentList.isNotEmpty()) {
                                    if (exportFormat == ExportFormat.CSV) {
                                        add(
                                            OpenAction(
                                                mimeType = exportFormat.mimeType,
                                                targets = uriList
                                            )
                                        )
                                    }
                                    add(
                                        ShareAction(
                                            mimeType = exportFormat.mimeType,
                                            targets = uriList
                                        )
                                    )
                                }
                            }
                        )
                        if (legacyShare && documentList.isNotEmpty()) {
                            shareExport(exportFormat, uriList)
                        }
                        exportViewModel.resultProcessed()
                    }
                }
            }
        }
    }

    override fun startExport(args: Bundle) {
        args.addFilter()
        supportFragmentManager.beginTransaction()
            .add(
                NewProgressDialogFragment.newInstance(
                    getString(R.string.pref_category_title_export)
                ),
                PROGRESS_TAG
            )
            .commitNow()
        exportViewModel.startExport(args)
    }

    private fun Bundle.addFilter() {
        putParcelable(
            KEY_FILTER,
            currentFilter.whereFilter.value
        )
    }

    private fun shareExport(format: ExportFormat, uriList: List<Uri>) {
        baseViewModel.share(
            this, uriList,
            shareTarget,
            "text/" + format.name.lowercase(Locale.US)
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    abstract fun handleIntent(intent: Intent)

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (savedInstanceState == null) {
            newVersionCheck()
            //voteReminderCheck();

            showTransactionFromIntent(intent)
        }

        if (savedInstanceState == null) {
            if (this.intent.extras?.containsKey(KEY_ROWID) == true) {
                handleIntent(intent)
            } else if (prefHandler.isSet(PrefKey.CURRENT_ACCOUNT)) {
                selectedAccountId = prefHandler.getLong(PrefKey.CURRENT_ACCOUNT, 0L)
            }
        }
    }

    override fun dispatchCommand(command: Int, tag: Any?): Boolean {
        if (super.dispatchCommand(command, tag)) {
            return true
        } else when (command) {

            R.id.BACKUP_COMMAND -> startActivity(
                Intent(
                    this,
                    BackupRestoreActivity::class.java
                ).apply {
                    action = BackupRestoreActivity.ACTION_BACKUP
                })


            R.id.RESTORE_COMMAND -> startActivity(
                Intent(
                    this,
                    BackupRestoreActivity::class.java
                ).apply {
                    action = BackupRestoreActivity.ACTION_RESTORE
                })

            R.id.SHOW_STATUS_HANDLE_COMMAND -> {
                currentAccount?.let {
                    lifecycleScope.launch {
                        viewModel.showStatusHandle.set(tag as Boolean)
                        invalidateOptionsMenu()
                    }
                }
            }

            R.id.NEW_BALANCE_COMMAND -> {
                if (selectedAccountId > 0) {
                    (currentAccount as? FullAccount)?.let {
                        AmountInputHostDialog.build().title(R.string.new_balance)
                            .fields(
                                AmountInput.plain(KEY_AMOUNT)
                                    .label(R.string.new_balance)
                                    .fractionDigits(it.currencyUnit.fractionDigits)
                                    .withTypeSwitch(it.currentBalance > 0)
                            ).show(this, DIALOG_TAG_NEW_BALANCE)
                    }
                }
            }

            R.id.MANAGE_ACCOUNT_TYPES_COMMAND -> {
                startActivity(Intent(this, ManageAccountTypes::class.java))
            }

            R.id.ACCOUNT_FLAGS_COMMAND -> {
                startActivity(Intent(this, ManageAccountFlags::class.java))
            }

            R.id.CURRENCIES_COMMAND -> {
                startActivity(Intent(this, ManageCurrencies::class.java))
            }

            R.id.BALANCE_COMMAND -> {
                (currentAccount as? FullAccount)?.let {
                    if (it.hasCleared) {
                        BalanceDialogFragment.newInstance(Bundle().apply {

                            putLong(KEY_ROWID, it.id)
                            putString(KEY_LABEL, it.label)
                            putString(
                                KEY_RECONCILED_TOTAL,
                                currencyFormatter.formatMoney(
                                    Money(it.currencyUnit, it.reconciledTotal)
                                )
                            )
                            putString(
                                KEY_CLEARED_TOTAL,
                                currencyFormatter.formatMoney(
                                    Money(it.currencyUnit, it.clearedTotal)
                                )
                            )
                        }).show(supportFragmentManager, "BALANCE_ACCOUNT")
                    } else {
                        showSnackBar(R.string.dialog_command_disabled_balance)
                    }
                }
            }

            R.id.SYNC_COMMAND -> (currentAccount as? FullAccount)
                ?.takeIf { it.syncAccountName != null }
                ?.let {
                    requestSync(
                        accountName = it.syncAccountName!!,
                        uuid = if (prefHandler.getBoolean(
                                PrefKey.SYNC_NOW_ALL,
                                false
                            )
                        ) null else it.uuid
                    )
                }

            R.id.FINTS_SYNC_COMMAND -> (currentAccount as? FullAccount)
                ?.takeIf { it.bankId != null }
                ?.let {
                    bankingFeature.startSyncFragment(
                        it.bankId!!,
                        it.id,
                        it.type.id,
                        supportFragmentManager
                    )
                }

            R.id.OCR_DOWNLOAD_COMMAND -> {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = "market://details?id=org.totschnig.ocr.tesseract".toUri()
                }
                packageManager.queryIntentActivities(intent, 0)
                    .map { it.activityInfo }
                    .find {
                        it.packageName == "org.fdroid.fdroid" || it.packageName == "org.fdroid.basic"
                    }?.let {
                        intent.component = ComponentName(it.applicationInfo.packageName, it.name)
                        startActivity(intent)
                    }
                    ?: run {
                        Toast.makeText(this, "F-Droid not installed", Toast.LENGTH_LONG).show()
                    }
            }

            R.id.SAFE_MODE_COMMAND -> {
                prefHandler.putBoolean(PrefKey.DB_SAFE_MODE, true)
                viewModel.triggerAccountListRefresh()
                contentResolver.notifyChange(TRANSACTIONS_URI, null, false)
            }

            R.id.CREATE_ACCOUNT_FOR_TRANSFER_COMMAND -> {
                createAccountForTransfer.launch(Unit)
            }

            R.id.ARCHIVE_COMMAND -> {
                (currentAccount as? FullAccount)?.let {
                    ArchiveDialogFragment.newInstance(it).show(supportFragmentManager, "ARCHIVE")
                }
            }

            R.id.RESET_COMMAND -> checkReset()

            R.id.HISTORY_COMMAND -> openHistory()

            R.id.DISTRIBUTION_COMMAND -> openDistribution()

            R.id.BUDGET_COMMAND -> startActivity(Intent(this, ManageBudgets::class.java))

            R.id.MANAGE_PARTIES_COMMAND -> startActivity(
                Intent(this, ManageParties::class.java).apply {
                    action = Action.MANAGE.name
                }
            )

            R.id.CLEAR_FILTER_COMMAND -> {
                lifecycleScope.launch {
                    currentFilter.persist(null)
                    invalidateOptionsMenu()
                }
            }

            else -> return false
        }
        return true
    }

    private val createAccountForTransfer =
        registerForActivityResult(AccountEdit.Companion.CreateContract()) {
            if (it != null) {
                createRow(TYPE_TRANSFER, transferEnabled = accountCount > 1)
            }
        }

    private fun checkReset() {
        exportViewModel.checkAppDir().observe(this) { result ->
            result.onSuccess {
                currentAccount?.let { account ->
                    if (account.isAggregate) {
                        //for aggregate account sealed is checked for each account during export
                        showExportDialog(emptyList())
                    } else if ((account as FullAccount).sealed) {
                        showExportDialog(listOf(R.string.account_closed))
                    } else {
                        lifecycleScope.launch {
                            viewModel.checkSealedStatus(account.id).onSuccess {
                                showExportDialog(
                                    listOfNotNull(
                                        if (it.hasSealedAccount) R.string.object_sealed else null,
                                        if (it.hasSealedDebt) R.string.object_sealed_debt else null
                                    )
                                )
                            }
                                .onFailure {
                                    showSnackBar(it.safeMessage)
                                }
                        }
                    }
                }
            }.onFailure {
                showDismissibleSnackBar(it.safeMessage)
            }
        }
    }

    private fun showExportDialog(cannotResetConditions: List<Int>) {
        currentAccount?.let { account ->
            with(account) {
                exportViewModel.hasExported(this)
                    .observe(this@BaseMyExpenses) { hasExported ->
                        ExportDialogFragment.newInstance(
                            ExportDialogFragment.AccountInfo(
                                id = id,
                                label = labelV2(this@BaseMyExpenses),
                                currency = currency,
                                cannotResetConditions = cannotResetConditions,
                                hasExported = hasExported,
                                isFiltered = currentFilter.whereFilter.value != null,
                                aggregate = (this as? AggregateAccount)?.let {
                                    Pair(
                                        it.accountGrouping.name, when (it.accountGrouping) {
                                            AccountGrouping.CURRENCY -> it.currency to null
                                            AccountGrouping.FLAG ->
                                                it.flag.let { it.title(this@BaseMyExpenses) to it.id }
                                            AccountGrouping.TYPE ->
                                                it.type.let { it.title(this@BaseMyExpenses) to it.id }
                                            AccountGrouping.NONE -> null
                                        }
                                    )
                                }
                            )
                        ).show(supportFragmentManager, "EXPORT")
                    }
            }
        }
    }

    var selectedAccountId: Long
        get() = viewModel.selectedAccountId.value
        set(value) {
            viewModel.selectAccount(value)
        }

    protected val createAccount =
        registerForActivityResult(AccountEdit.Companion.CreateContract()) {
            if (it != null) {
                selectedAccountId = it
            }
        }

    protected fun createAccount() {
        createAccount.launch(Unit)
    }

    fun preCreateRowCheckForSealed() = if ((currentAccount as? FullAccount)?.sealed == true) {
        showSnackBar(
            message = getString(R.string.account_closed),
            snackBarAction = SnackbarAction(getString(R.string.menu_reopen)) {
                (currentAccount as? FullAccount)?.let { viewModel.setSealed(it.id, false) }
            }
        )
        false
    } else true

    fun createRow(
        @Transactions.TransactionType type: Int,
        transferEnabled: Boolean,
        isIncome: Boolean = false,
    ) {
        when (type) {
            TYPE_SPLIT -> createRowDo(TYPE_SPLIT, false)
            TYPE_TRANSFER if !transferEnabled -> showTransferAccountMissingMessage()
            else -> createRowDo(type, isIncome)
        }
    }

    fun createRowDo(type: Int, isIncome: Boolean) {
        lifecycleScope.launch {
            createRowIntent(type, isIncome)?.let { startEdit(it) }
        }
    }

    /**
     * The screen for a new transaction, see [TransactionEditorEntry]; transfers and splits are no longer
     * entered by hand, [type] only tells the classic form, which no longer opens from here
     */
    suspend fun createRowIntent(type: Int, isIncome: Boolean) = getEditIntent()?.apply {
        putExtra(Transactions.OPERATION_TYPE, type)
        putExtra(EXTRA_INCOME, isIncome)
    }

    private fun Intent.forwardCurrentConfiguration(currentAccount: DataBaseAccount) {
        if (currentAccount is AggregateAccount) {
            val accountGrouping = currentAccount.accountGrouping
            putExtra(KEY_ACCOUNT_GROUPING, accountGrouping.name)
            putExtra(
                KEY_ACCOUNT_GROUPING_GROUP,
                when (accountGrouping) {
                    AccountGrouping.CURRENCY -> currentAccount.currency
                    AccountGrouping.FLAG -> currentAccount.flagId.toString()
                    AccountGrouping.TYPE -> currentAccount.typeId.toString()
                    else -> "Unit"
                }
            )
        } else {
            putExtra(KEY_ACCOUNTID, currentAccount.id)
        }
        putExtra(KEY_GROUPING, currentAccount.grouping)
        if (currentFilter.whereFilter.value != null) {
            putExtra(KEY_FILTER, currentFilter.whereFilter.value)
        }
    }

    /** The distribution of the account shown */
    fun openDistribution() {
        currentAccount?.let {
            val intent = Intent(this, DistributionActivity::class.java).apply {
                forwardCurrentConfiguration(it)
            }
            startActivity(intent)
        }
    }

    private fun openHistory() {
        currentAccount?.let {
            val intent = Intent(this, HistoryActivity::class.java).apply {
                forwardCurrentConfiguration(it)
            }
            startActivity(intent)
        }
    }

    fun BaseAccount?.isMenuItemVisible(itemId: Int): Boolean {
        return when (itemId) {
            R.id.SEARCH_COMMAND -> hasItems
            R.id.DISTRIBUTION_COMMAND -> sumInfo.value.mappedCategories
            else -> if ((this as? FullAccount)?.isPortfolio == true) when (itemId) {
                R.id.TUNE_COMMAND -> true
                else -> false
            } else {
                val isReal = this is FullAccount && !isAggregate
                when (itemId) {
                    R.id.SYNC_COMMAND -> (this as? FullAccount)?.syncAccountName != null
                    R.id.HISTORY_COMMAND, R.id.RESET_COMMAND -> hasItems
                    R.id.DISTRIBUTION_COMMAND -> sumInfo.value.mappedCategories
                    R.id.BALANCE_COMMAND -> isReal && type.supportsReconciliation && !sealed
                    R.id.FINTS_SYNC_COMMAND -> (this as? FullAccount)?.bankId != null
                    R.id.ARCHIVE_COMMAND -> isReal && !sealed && hasItems
                    R.id.SEARCH_COMMAND -> hasItems
                    R.id.SHOW_STATUS_HANDLE_COMMAND -> (this as? FullAccount)?.reconciliationAvailable == true
                    else -> true
                }
            }
        }
    }

    override fun onPositive(args: Bundle, checked: Boolean) {
        super.onPositive(args, checked)
        when (args.getInt(KEY_COMMAND_POSITIVE)) {
            R.id.BALANCE_COMMAND_DO -> {
                balance(args.getLong(KEY_ROWID), checked)
            }
        }
    }

    fun balance(accountId: Long, reset: Boolean) {
        viewModel.balanceAccount(accountId, reset).observe(
            this
        ) { result ->
            result.onFailure {
                showSnackBar(it.safeMessage)
            }
        }
    }

    /**
     * check if this is the first invocation of a new version
     * in which case help dialog is presented
     * also is used for hooking version specific upgrade procedures
     * and display information to be presented upon app launch
     */
    fun newVersionCheck() {
        val prevVersion = prefHandler.getInt(PrefKey.CURRENT_VERSION, -1)
        val currentVersion = DistributionHelper.versionNumber
        if (prevVersion < currentVersion) {
            if (prevVersion == -1) {
                return
            }
            upgradeHandlerViewModel.upgrade(this, prevVersion, currentVersion)

            showVersionDialog(prevVersion)
        }
    }

    val sumInfo: MutableState<SumInfo> = mutableStateOf(SumInfo.EMPTY)

    val hasItems
        get() = sumInfo.value.hasItems

    fun showTransactionFromIntent(intent: Intent) {
        val transactionId = intent.getLongExtra(KEY_TRANSACTIONID, -1L)
        if (transactionId != -1L) {
            showDetails(transactionId)
            intent.removeExtra(KEY_TRANSACTIONID)
        }
    }

    fun Throwable.processDataLoadingFailure() = when (this) {
        is SQLiteDowngradeFailedException -> "Database cannot be downgraded from a newer version. Please either " +
            "uninstall MyExpenses, before reinstalling, or upgrade to a new version." to true
        is SQLiteUpgradeFailedException -> "Database upgrade failed. Please contact ${
            getString(
                R.string.support_email
            )
        } !" to true

        else -> "Data loading failed" to false
    }

    final override suspend fun getEditIntent(): Intent? {
        val candidate = accountForNewTransaction()
        return if (candidate != null) {
            super.getEditIntent()!!.apply {
                candidate.getOrNull()?.let {
                    putExtra(KEY_ACCOUNTID, it.id)
                    putExtra(KEY_CURRENCY, it.currency)
                    putExtra(KEY_COLOR, it.color)
                }
            }
        } else {
            showSnackBar(R.string.no_accounts)
            null
        }
    }

    override fun onAction(action: CompletedAction, index: Int?) {
        when (action) {
            is ShareAction -> baseViewModel.share(
                this,
                action.targets,
                "",
                action.mimeType
            )

            is OpenAction -> startActionView(action.targets[index ?: 0], action.mimeType)

            else -> {}
        }
    }

    override fun onResult(dialogTag: String, which: Int, extras: Bundle): Boolean =
        if (super.onResult(dialogTag, which, extras)) true
        else if (which == BUTTON_POSITIVE) {
            when (dialogTag) {

                DIALOG_TAG_NEW_BALANCE -> {
                    (currentAccount as? FullAccount)?.let {
                        lifecycleScope.launch {
                            createRowIntent(Transactions.TYPE_TRANSACTION, false)?.apply {
                                putExtra(
                                    KEY_AMOUNT,
                                    (BundleCompat.getSerializable(
                                        extras,
                                        KEY_AMOUNT,
                                        BigDecimal::class.java
                                    ))!! -
                                            Money(
                                                it.currencyUnit,
                                                it.currentBalance
                                            ).amountMajor
                                )
                            }?.let {
                                startEdit(it)
                            }
                        }
                    }
                    true
                }

                else -> false
            }
        } else false
}
