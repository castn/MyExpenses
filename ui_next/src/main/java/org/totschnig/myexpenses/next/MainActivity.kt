package org.totschnig.myexpenses.next

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.activity.AccountEdit
import org.totschnig.myexpenses.activity.EXTRA_INCOME
import org.totschnig.myexpenses.activity.ProtectedFragmentActivity
import org.totschnig.myexpenses.compose.main.AppEvent
import org.totschnig.myexpenses.compose.main.AppEventHandler
import org.totschnig.myexpenses.compose.transactions.Action
import org.totschnig.myexpenses.compose.transactions.TransactionEvent
import org.totschnig.myexpenses.compose.transactions.TransactionEventHandler
import org.totschnig.myexpenses.designsystem.ActionChipRow
import org.totschnig.myexpenses.dialog.ExportDialogFragment
import org.totschnig.myexpenses.dialog.progress.NewProgressDialogFragment
import org.totschnig.myexpenses.injector
import org.totschnig.myexpenses.model.Grouping
import org.totschnig.myexpenses.next.core.common.R as NextR
import org.totschnig.myexpenses.next.core.model.transactions.ShownTransaction
import org.totschnig.myexpenses.next.onboarding.NextOnboarding
import org.totschnig.myexpenses.next.search.SearchResult
import org.totschnig.myexpenses.next.settings.NextSettings
import org.totschnig.myexpenses.next.settings.SettingsGroup
import org.totschnig.myexpenses.next.transactions.AppFixedTransactions
import org.totschnig.myexpenses.next.transactions.FixedTransactionsViewModel
import org.totschnig.myexpenses.next.transactions.TransactionActions
import org.totschnig.myexpenses.next.transactions.TransactionEditing
import org.totschnig.myexpenses.next.transactions.toShown
import org.totschnig.myexpenses.next.update.Release
import org.totschnig.myexpenses.next.update.UpdateCheckViewModel
import org.totschnig.myexpenses.preference.PrefKey
import org.totschnig.myexpenses.preference.isOnboardingCompleted
import org.totschnig.myexpenses.provider.KEY_ACCOUNTID
import org.totschnig.myexpenses.provider.KEY_COLOR
import org.totschnig.myexpenses.provider.KEY_CURRENCY
import org.totschnig.myexpenses.provider.KEY_DATE
import org.totschnig.myexpenses.provider.KEY_ROWID
import org.totschnig.myexpenses.provider.KEY_TRANSACTIONID
import org.totschnig.myexpenses.provider.TransactionDatabase.SQLiteDowngradeFailedException
import org.totschnig.myexpenses.provider.TransactionDatabase.SQLiteUpgradeFailedException
import org.totschnig.myexpenses.ui.SnackbarAction
import org.totschnig.myexpenses.util.distrib.DistributionHelper
import org.totschnig.myexpenses.viewmodel.CompletedAction
import org.totschnig.myexpenses.viewmodel.MainViewModel
import org.totschnig.myexpenses.viewmodel.SumInfo
import org.totschnig.myexpenses.viewmodel.UpgradeHandlerViewModel
import org.totschnig.myexpenses.viewmodel.data.AggregateAccount
import org.totschnig.myexpenses.viewmodel.data.BaseAccount
import org.totschnig.myexpenses.viewmodel.data.FullAccount
import org.totschnig.myexpenses.viewmodel.data.HeaderData
import org.totschnig.myexpenses.viewmodel.data.Transaction2

/**
 * The main screen of the app, started by the launcher, widgets, notifications and after a restore
 * (see `MainScreenEntry` in :myExpenses).
 *
 * It shows:
 * - the main screen of the new UI ([NextMainScreen]) in its theme ([NextTheme])
 * - navigation to screens of the new UI ([NextRouter])
 * - the actions on transactions ([TransactionCommands])
 * - the commands of the menu of an account ([AccountCommands]), with export and reset ([AccountExport])
 */
class MainActivity :
    ProtectedFragmentActivity(),
    NewProgressDialogFragment.Host,
    ExportDialogFragment.Host,
    MainHost {

    private lateinit var viewModel: MainViewModel
    private lateinit var transactionCommands: TransactionCommands
    private lateinit var accountExport: AccountExport
    private lateinit var accountCommands: AccountCommands

    private val upgradeHandlerViewModel: UpgradeHandlerViewModel by viewModels()

    /** The sums of the account shown, e.g. whether it has transactions, see [AccountCommands] */
    override val sumInfo: MutableState<SumInfo> = mutableStateOf(SumInfo.EMPTY)

    private val createAccount =
        registerForActivityResult(AccountEdit.Companion.CreateContract()) {
            if (it != null) viewModel.selectAccount(it)
        }

    /** Actions on single transactions, in the list of an account and elsewhere, e.g. of a contract */
    private val transactionEvents = object : TransactionEventHandler {
        override fun invoke(event: TransactionEvent, transaction: Transaction2) {
            transactionCommands.onTransactionEvent(event, transaction)
        }
    }

    /** The ledger of the process, shared with other screens, see [NextData] */
    private val nextData get() = NextData.of(this)

    // The features get the ledger, the facts of other features and the home currency from NextData,
    // see the README of the ledger package, never from another view model.
    private val features by lazy { NextFeatures(this, nextData) }

    private val fixedTransactionsViewModel by viewModelsOf {
        FixedTransactionsViewModel(application, injector.currencyContext(), prefHandler)
    }

    private val updateCheck by viewModelsOf { UpdateCheckViewModel() }

    // Changes transactions from their details, see [TransactionEditActions]
    private val transactionEditViewModel get() = features.transactions.viewModel

    override fun handleRootWindowInsets() {}

    /** The account shown, an aggregate account for several */
    override val currentAccount: BaseAccount?
        get() = viewModel.accountList.value.find { it.id == viewModel.selectedAccountId.value }

    override val accountCount: Int
        get() = viewModel.accountDataV2.value?.getOrNull()?.size ?: 0

    override fun onEditTransactionResult(isOk: Boolean) {
        if (isOk) {
            injector.reviewManager().onEditTransactionResult(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        injector.inject(upgradeHandlerViewModel)
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        injector.inject(viewModel)
        transactionCommands = TransactionCommands(this, this, viewModel)
        accountExport = AccountExport(this, viewModel)
        accountCommands = AccountCommands(this, this, viewModel, accountExport)
        if (!prefHandler.isOnboardingCompleted) {
            // Fresh install: the first start of the new UI, which opens this screen again once done
            startActivity(Intent(this, NextOnboarding::class.java))
            finish()
            return
        }

        // Automatic decisions for new transactions, while the app is shown, see NextData
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { nextData.applyAutomaticDecisions() }
        }

        // Builds on GitHub point to a newer release, see UpdateCheck
        if (DistributionHelper.isGithub) {
            updateCheck.check(DistributionHelper.versionNumber)
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    updateCheck.newRelease.filterNotNull().collect(::showNewRelease)
                }
            }
        }

        setContent {
            NextTheme {
                val result = viewModel.accountDataV2.collectAsStateWithLifecycle().value
                val availableFilters =
                    viewModel.availableGroupFilters.collectAsStateWithLifecycle().value
                when {
                    result?.isFailure == true -> LoadingFailure(result.exceptionOrNull()!!)

                    result == null || availableFilters == null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    else -> Main(result.getOrThrow())
                }
            }
        }
    }

    @Composable
    private fun LoadingFailure(throwable: Throwable) {
        val (message, forceQuit) = dataLoadingFailure(throwable)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(dimensionResource(R.dimen.padding_main_screen)),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(message)
            // Spacing by hand, since Arrangement.Center takes precedence over Arrangement.spacedBy
            Spacer(modifier = Modifier.height(4.dp))
            if (!forceQuit) {
                Button(onClick = { dispatchCommand(R.id.SAFE_MODE_COMMAND, null) }) {
                    Text(stringResource(R.string.safe_mode))
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            Button(onClick = { dispatchCommand(R.id.QUIT_COMMAND, null) }) {
                Text(stringResource(R.string.button_label_close))
            }
        }
    }

    @Composable
    private fun Main(accounts: List<FullAccount>) {
        val selectedAccountIdFromState = viewModel.selectedAccountId.collectAsState().value
        LaunchedEffect(
            viewModel.accountList.collectAsState().value.isNotEmpty(),
            selectedAccountIdFromState,
            // reloading when filter changes, because aggregate accounts have same id (0)
            viewModel.activeFilter.collectAsState().value
        ) {
            currentAccount?.let { account ->
                sumInfo.value = SumInfo.EMPTY
                viewModel.sumInfo(account.toPageAccount(this@MainActivity)).collect {
                    sumInfo.value = it
                }
            }
        }
        val banks = viewModel.banks.collectAsState()
        var isNavigationVisible by rememberSaveable { mutableStateOf(false) }

        val onAppEvent = object : AppEventHandler {
            override fun invoke(event: AppEvent) {
                when (event) {
                    AppEvent.CreateAccount -> createAccount.launch(Unit)

                    is AppEvent.CreateTransaction -> if (preCreateRowCheckForSealed()) {
                        when (event.action) {
                            Action.Scan -> startScan()

                            // The new editor in the account shown or the one used last, see getEditIntent; its
                            // result calls onTransactionSaved. Transfers and splits are not offered.
                            Action.Expense -> createRowDo(isIncome = false)

                            Action.Income -> createRowDo(isIncome = true)

                            else -> Unit
                        }
                    }

                    is AppEvent.SetAccountGrouping -> viewModel.setGrouping(event.newGrouping)

                    is AppEvent.SetTransactionGrouping -> viewModel.persistGroupingV2(
                        event.grouping
                    )

                    is AppEvent.SetTransactionSort -> viewModel.persistSortV2(event.transactionSort)

                    is AppEvent.ContextMenuItemClicked ->
                        transactionCommands.onSelectionItemClicked(event.itemId)

                    is AppEvent.MenuItemClicked -> dispatchCommand(event.itemId, event.tag)

                    // The new UI sorts the accounts on its own screen
                    AppEvent.Sort -> Unit

                    is AppEvent.CopyToClipBoard -> copyToClipboard(event.text)

                    AppEvent.ToggleNavigation -> isNavigationVisible = !isNavigationVisible
                }
            }
        }

        MainScreen(
            accounts = accounts,
            selectedAccountId = selectedAccountIdFromState,
            onAppEvent = onAppEvent,
            bankIcon = { modifier, id ->
                banks.value.find { it.id == id }?.let { bank ->
                    bankingFeature.bankIconRenderer?.invoke(modifier, bank)
                }
            },
            isNavigationVisible = isNavigationVisible
        )
    }

    @Composable
    private fun MainScreen(
        accounts: List<FullAccount>,
        selectedAccountId: Long,
        onAppEvent: AppEventHandler,
        bankIcon: @Composable (Modifier, Long) -> Unit,
        isNavigationVisible: Boolean
    ) {
        val transactionActions =
            remember(accounts.size) { TransactionActions(transactionEvents, accounts.size) }
        val fixedTransactions =
            remember(transactionActions) {
                AppFixedTransactions(fixedTransactionsViewModel, transactionActions)
            }
        // What the new UI adds to the details of a transaction, in the accounts and in lists of
        // other screens
        val transactionDetails: @Composable (ShownTransaction) -> Unit = { transaction ->
            features.all.forEach { it.TransactionSections(transaction) }
            ActionChipRow { features.all.forEach { it.TransactionChips(transaction) } }
        }
        val rows = features.all.mapNotNull { it.rowDecorations() }
        val editState by transactionEditViewModel.state.collectAsStateWithLifecycle()
        CompositionLocalProvider(*features.all.flatMap { it.provided() }.toTypedArray()) {
            NextMainScreen(
                viewModel = viewModel,
                accounts = accounts,
                selectedAccountId = selectedAccountId,
                onAppEvent = onAppEvent,
                onPrepareContextMenuItem = transactionCommands::isSelectionItemVisible,
                onPrepareMenuItem = { itemId ->
                    accountCommands.isMenuItemVisible(currentAccount, itemId)
                },
                bankIcon = bankIcon,
                isNavigationVisible = isNavigationVisible,
                transactionList = { pageAccount, search ->
                    // Day groups with the balance at the end of each day only make sense when
                    // sorted by date
                    val byDate = pageAccount.sortBy == KEY_DATE
                    val grouping = if (byDate) Grouping.DAY else Grouping.NONE
                    AccountTransactions(
                        viewModel = viewModel,
                        account = pageAccount.copy(grouping = grouping),
                        accountCount = accounts.size,
                        onEvent = transactionEvents,
                        onSelectAllTooLarge = {
                            showSnackBar(
                                getString(
                                    R.string.select_all_list_too_large,
                                    getString(android.R.string.selectAll)
                                )
                            )
                        },
                        transactionList = { content ->
                            if (content.isFiltered) {
                                (content.headerData as? HeaderData)?.let { headerData ->
                                    val items = content.lazyPagingItems
                                    SearchResult(
                                        headerData,
                                        count = items.itemCount.takeIf {
                                            items.loadState.append.endOfPaginationReached
                                        },
                                        onReset = search::reset
                                    )
                                }
                            }
                            NextTransactionList(
                                content,
                                Modifier.weight(1f),
                                detailsContent = { transactionDetails(it.toShown()) },
                                suggestedCategory =
                                    rows.firstNotNullOfOrNull { it.suggestedCategory } ?: { null },
                                categoryChip =
                                    rows.firstNotNullOfOrNull { it.categoryChip } ?: { null },
                                tagChips = rows.firstNotNullOfOrNull { it.tagChips } ?: { null },
                                isMarker = rows.firstNotNullOfOrNull { it.isMarker } ?: { false },
                                payeeImage = rows.firstNotNullOfOrNull {
                                    it.payeeImage
                                } ?: { null },
                                payeeImageDialog = rows.firstNotNullOfOrNull {
                                    it.payeeImageDialog
                                },
                                editing = TransactionEditing(
                                    editState,
                                    transactionEditViewModel,
                                    features.transactions.tagField
                                )
                            )
                        }
                    )
                },
                fixedTransactions = fixedTransactions,
                transactionDetails = transactionDetails,
                onInsightSettings = ::openInsightSettings,
                features = features.all
            )
        }
    }

    private fun openInsightSettings() {
        startActivity(NextSettings.intent(this, SettingsGroup.INSIGHTS))
    }

    /** Offers the page of [release] with its APK, for some seconds, since it comes on every start */
    private fun showNewRelease(release: Release) {
        showSnackBar(
            message = getString(NextR.string.next_update_available, release.version),
            duration = 10_000,
            snackBarAction = SnackbarAction(getString(NextR.string.next_update_open)) {
                startActivity(Intent(Intent.ACTION_VIEW, release.url.toUri()))
            }
        )
        updateCheck.consumed()
    }

    /** The account of a new transaction: the one shown, or for several the one used last */
    private fun accountForNewTransaction(): FullAccount? = when (val account = currentAccount) {
        is FullAccount -> account

        is AggregateAccount -> viewModel.accountDataV2.value?.getOrNull()
            ?.filter { it.currency == account.currency }
            ?.maxByOrNull { it.lastUsed }

        else -> null
    }

    override suspend fun getEditIntent(): Intent? = super.getEditIntent()!!.apply {
        accountForNewTransaction()?.let {
            putExtra(KEY_ACCOUNTID, it.id)
            putExtra(KEY_CURRENCY, it.currency)
            putExtra(KEY_COLOR, it.color)
        }
    }

    /** A closed account takes no new transactions, the message offers to reopen it */
    private fun preCreateRowCheckForSealed() =
        if ((currentAccount as? FullAccount)?.sealed == true) {
            showSnackBar(
                message = getString(R.string.account_closed),
                snackBarAction = SnackbarAction(getString(R.string.menu_reopen)) {
                    (currentAccount as? FullAccount)?.let { viewModel.setSealed(it.id, false) }
                }
            )
            false
        } else {
            true
        }

    private fun createRowDo(isIncome: Boolean) {
        lifecycleScope.launch {
            createRowIntent(isIncome)?.let { startEdit(it) }
        }
    }

    /**
     * The screen for a new expense or income in the account of [accountForNewTransaction], see
     * `TransactionEditorEntry`
     */
    override suspend fun createRowIntent(isIncome: Boolean) = getEditIntent()?.apply {
        putExtra(EXTRA_INCOME, isIncome)
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (savedInstanceState == null) {
            newVersionCheck()
            showTransactionFromIntent(intent)
            if (intent.extras?.containsKey(KEY_ROWID) == true) {
                handleIntent(intent)
            } else if (prefHandler.isSet(PrefKey.CURRENT_ACCOUNT)) {
                viewModel.selectAccount(prefHandler.getLong(PrefKey.CURRENT_ACCOUNT, 0L))
            }
        }
    }

    /**
     * On the first start of a new version: runs its upgrade steps and shows what is new; not on
     * the first start after the install
     */
    private fun newVersionCheck() {
        val prevVersion = prefHandler.getInt(PrefKey.CURRENT_VERSION, -1)
        val currentVersion = DistributionHelper.versionNumber
        if (prevVersion in 0 until currentVersion) {
            upgradeHandlerViewModel.upgrade(this, prevVersion, currentVersion)
            showVersionDialog(prevVersion)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** An account to show or a transaction to open, e.g. from a widget or a notification */
    private fun handleIntent(intent: Intent) {
        viewModel.handleIntent(intent)
        showTransactionFromIntent(intent)
    }

    private fun showTransactionFromIntent(intent: Intent) {
        val transactionId = intent.getLongExtra(KEY_TRANSACTIONID, -1L)
        if (transactionId != -1L) {
            showDetails(transactionId)
            intent.removeExtra(KEY_TRANSACTIONID)
        }
    }

    override fun onTransactionSaved(transactionId: Long) {
        features.all.forEach { it.onTransactionSaved(transactionId) }
    }

    override fun onPositive(args: Bundle, checked: Boolean) {
        super.onPositive(args, checked)
        transactionCommands.onPositive(args, checked)
        accountCommands.onPositive(args, checked)
    }

    override fun onResult(dialogTag: String, which: Int, extras: Bundle): Boolean =
        super.onResult(dialogTag, which, extras) ||
            accountCommands.onResult(dialogTag, which, extras)

    override fun startExport(args: Bundle) = accountExport.start(args)

    override fun onAction(action: CompletedAction, index: Int?) =
        accountExport.onAction(action, index)

    override fun dispatchCommand(command: Int, tag: Any?): Boolean =
        NextRouter.route(this, command, tag) ||
            super.dispatchCommand(command, tag) ||
            accountCommands.dispatch(command, tag)
}

/** What to tell when the data cannot be loaded, and whether the app has to close */
private fun Context.dataLoadingFailure(throwable: Throwable) = when (throwable) {
    is SQLiteDowngradeFailedException ->
        "Database cannot be downgraded from a newer version. Please either uninstall MyExpenses, " +
            "before reinstalling, or upgrade to a new version." to true

    is SQLiteUpgradeFailedException ->
        "Database upgrade failed. Please contact ${getString(R.string.support_email)} !" to true

    else -> "Data loading failed" to false
}

/**
 * A view model of the activity created by [create], e.g. with the facts it reads. [create] gets the
 * saved state of the view model, for what has to survive when Android ends the process.
 */
internal inline fun <reified VM : ViewModel> ComponentActivity.viewModelsOf(
    noinline create: (SavedStateHandle) -> VM
) = viewModels<VM> { viewModelFactory { initializer { create(createSavedStateHandle()) } } }
