package org.totschnig.myexpenses.next.data.setup

import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.totschnig.myexpenses.next.core.common.ledger.Memo
import org.totschnig.myexpenses.next.core.common.ledger.mapMemo
import org.totschnig.myexpenses.next.core.common.logTimings
import org.totschnig.myexpenses.next.core.common.shareWhileShown
import org.totschnig.myexpenses.next.core.model.ledger.CategoryInfo
import org.totschnig.myexpenses.next.core.model.ledger.Ledger
import org.totschnig.myexpenses.next.core.model.ledger.LedgerSource
import org.totschnig.myexpenses.next.data.cash.CashAccount
import org.totschnig.myexpenses.next.data.cash.CashRepository
import org.totschnig.myexpenses.next.data.categories.CategoryAnalysis
import org.totschnig.myexpenses.next.data.categories.CategoryPlan
import org.totschnig.myexpenses.next.data.categories.CategoryRepository
import org.totschnig.myexpenses.next.data.categories.CategoryRule
import org.totschnig.myexpenses.next.data.categories.cashRuleCategory

/**
 * The guided setup, once for the process: the payees to decide on, how much of the money has a
 * category, what will be categorized without asking, and how far the user is, see [SetupProgress].
 * Categories are written through [categories]. The flows run in [scope] while they are collected.
 *
 * @param contracts what the contracts step needs, [SetupContracts.None] without contracts
 * @param cash creates a cash account for the cash withdrawals; without it they can only get a
 * category
 */
class SetupRepository(
    private val ledgerSource: LedgerSource,
    private val categories: CategoryRepository,
    val store: SetupStore,
    scope: CoroutineScope,
    val contracts: Flow<SetupContracts> = flowOf(SetupContracts.None),
    private val cash: CashRepository? = null
) {
    private val decisions = categories.store.decisions

    private data class QueueInput(
        val ledger: Ledger,
        val unclear: Set<String>,
        val cashSince: LocalDate?
    )

    private val queueMemo = Memo<QueueInput, CategoryQueue>("setup: queue") { input ->
        categoryQueue(input.ledger, input.unclear, cashSince = input.cashSince)
    }

    /** Null while loading */
    val categoryQueue: SharedFlow<CategoryQueue?> =
        combine(
            ledgerSource.ledger,
            decisions.map { it.unclear }.distinctUntilChanged(),
            cash?.account?.map { it?.since } ?: flowOf(null)
        ) { ledger, unclear, cashSince ->
            ledger?.let { QueueInput(it, unclear, cashSince) }
        }
            .mapMemo(queueMemo)
            .logTimings("setup: queue")
            .flowOn(Dispatchers.Default)
            .shareWhileShown(scope)

    private data class CashInput(
        val ledger: Ledger,
        val today: LocalDate,
        val cashSince: LocalDate?
    )

    private val cashMemo = Memo<CashInput, SetupCash?>("setup: cash") { input ->
        setupCash(input.ledger, input.today, input.cashSince)
    }

    /**
     * The cash withdrawals without category, decided on in a step of their own; null if there are
     * none. Nothing is emitted while the ledger is loading.
     */
    val cashWithdrawals: SharedFlow<SetupCash?> =
        combine(
            ledgerSource.ledger.filterNotNull(),
            ledgerSource.today,
            cash?.account?.map { it?.since } ?: flowOf(null)
        ) { ledger, today, cashSince -> CashInput(ledger, today, cashSince) }
            .distinctUntilChanged()
            .map(cashMemo::of)
            .flowOn(Dispatchers.Default)
            .shareWhileShown(scope)

    private data class ShareInput(
        val ledger: Ledger,
        val rules: List<CategoryRule>,
        val categories: List<CategoryInfo>,
        val today: LocalDate
    )

    private val shareMemo = Memo<ShareInput, AutomaticShare>("setup: automatic share") { input ->
        with(input) { automaticShare(ledger, rules, categories, today) }
    }

    /** Null while loading */
    val automaticShare: SharedFlow<AutomaticShare?> =
        combine(
            ledgerSource.ledger,
            decisions.map { it.rules }.distinctUntilChanged(),
            ledgerSource.catalog.map { it.categories }.distinctUntilChanged(),
            ledgerSource.today
        ) { ledger, rules, categories, today ->
            ledger?.let { ShareInput(it, rules, categories, today) }
        }
            .mapMemo(shareMemo)
            .logTimings("setup: automatic share")
            .flowOn(Dispatchers.Default)
            .shareWhileShown(scope)

    /**
     * How far the user is. The cash step is open again when there are [cashWithdrawals] although
     * it was done, without a cash account or a rule for cash that takes them: e.g. the user had none
     * and keeps no cash account, then the account with them was synchronized.
     */
    val progress: Flow<SetupProgress> = combine(
        store.progress,
        cashWithdrawals,
        decisions.map { it.cashRuleCategory != null }.distinctUntilChanged()
    ) { progress, withdrawals, hasCashRule ->
        if (SetupStep.CASH in progress.finished && withdrawals != null && !hasCashRule) {
            progress.copy(finished = progress.finished - SetupStep.CASH)
        } else {
            progress
        }
    }

    /** Today, to tell whether the card on the overview is still put away, see [SetupReminder] */
    val today: Flow<LocalDate> = ledgerSource.today

    private val _dismissedThisStart = MutableStateFlow(false)

    /** The card on the overview was put away since the app started, kept for the process only */
    val dismissedThisStart: StateFlow<Boolean> = _dismissedThisStart

    /** The card on the overview was put away with [decisions] open, see [SetupReminder.dismissed] */
    suspend fun dismiss(decisions: Int) {
        _dismissedThisStart.value = true
        store.dismiss(ledgerSource.today.first(), decisions)
    }

    /**
     * The steps there are: contracts only with [contracts], incomes only if it found some, cash
     * unless there is a cash account, also one made by hand, and then only if a cash account can be
     * created or there are [cashWithdrawals] to decide on. Cash is asked also without withdrawals,
     * since they may be on an account not synchronized yet.
     */
    val steps: Flow<List<SetupStep>> = combine(
        contracts,
        cash?.hasAnyAccount ?: flowOf(false),
        cashWithdrawals
    ) { contracts, hasCashAccount, withdrawals ->
        val available = contracts as? SetupContracts.Available
        SetupStep.entries.filter {
            when (it) {
                SetupStep.INCOME -> available?.hasIncomes == true
                SetupStep.CASH -> !hasCashAccount && (cash != null || withdrawals != null)
                SetupStep.CATEGORIES -> true
                SetupStep.CONTRACTS -> available != null
            }
        }
    }.distinctUntilChanged()

    /** The suggestions of categories, null without consent to the analysis or while loading */
    val analysis: Flow<CategoryAnalysis?> = categories.analysis

    /**
     * Transactions from before the suggestions started that can be categorized for sure, asked
     * once at the start of the categories step, see [CategoryPlan.backlog]; 0 if none or answered
     */
    val backlog: Flow<Int> =
        categories.analysis.map { it?.plan?.backlog?.size ?: 0 }.distinctUntilChanged()

    /** Applies the [backlog] if the user agrees; either way it is not asked again */
    suspend fun answerBacklog(accept: Boolean) {
        if (accept) {
            categories.analysis.first()?.plan?.backlog?.takeIf { it.isNotEmpty() }?.let {
                categories.applyAutomatically(it)
            }
        }
        categories.store.update { it.copy(backlogAnswered = true) }
    }

    /** The debits of [payee] without category get [categoryId], with [always] also later ones */
    suspend fun categorize(
        payee: SetupPayee,
        categoryId: Long,
        always: Boolean
    ): SetupDecision.Categorized = SetupDecision.Categorized(
        categories.categorize(payee.counterpart, payee.transactionIds, categoryId, always)
    )

    /**
     * The debits [transactionIds] of [payee] get [categoryId], no rule: the payee's debits are for
     * different things ("Unterschiedlich")
     */
    suspend fun assign(
        payee: SetupPayee,
        transactionIds: List<Long>,
        categoryId: Long
    ): SetupDecision.Assigned = SetupDecision.Assigned(
        categories.categorize(payee.counterpart, transactionIds, categoryId, always = false)
    )

    /** Whether the cash withdrawals can go to a cash account: the app can create one, and there is none yet */
    val canOpenCashAccount: Flow<Boolean> =
        cash?.account?.map { it == null }?.distinctUntilChanged() ?: flowOf(false)

    /** Whether a cash account can be created: without a way to, cash can only be spending */
    val canCreateCashAccount: Boolean get() = cash != null

    /** The paths of the categories by id, to name the category of cash */
    val categoryPaths: Flow<Map<Long, String>> =
        ledgerSource.catalog.map { it.categoryPaths }.distinctUntilChanged()

    /** How the user keeps cash, see [CashChoice] */
    val cashChoice: Flow<CashChoice> = combine(
        cash?.account ?: flowOf(null),
        decisions.map { it.cashRuleCategory }
    ) { account, ruleCategory ->
        when {
            account != null -> CashChoice.Account(account.id)
            ruleCategory != null -> CashChoice.Spending(ruleCategory)
            else -> CashChoice.Open
        }
    }.distinctUntilChanged()

    /**
     * The withdrawals of [cash] get [categoryId]. With [balance], what the user holds in cash now in
     * minor units of the home currency, a cash account is created holding it, which later
     * withdrawals go to, see [openCashAccount]; otherwise they get [categoryId] too, by a rule for
     * cash, unless there is a cash account already, which they go to.
     */
    suspend fun keepCash(cash: SetupCash, categoryId: Long, balance: Long?): SetupDecision.Cash {
        val hasAccount = this.cash?.account?.first() != null
        val opened = balance?.let { openAccountFor(it) }
        val always = opened == null && !hasAccount
        val categorization = categories.categorizeCash(cash.transactionIds, categoryId, always)
        return SetupDecision.Cash(categorization, opened?.first, opened?.second)
    }

    /**
     * Creates a cash account holding [balance], what the user holds in cash now in minor units of
     * the home currency, which later withdrawals go to. A rule for cash goes, else it would give
     * them a category first, and they would stay spending.
     */
    suspend fun openCashAccount(balance: Long) {
        openAccountFor(balance)
    }

    /** See [openCashAccount]; the account and the category of the rule for cash before, if any */
    private suspend fun openAccountFor(balance: Long): Pair<CashAccount, Long?> {
        val account = requireNotNull(cash) { "No cash account without CashRepository" }
            .open(balance, ledgerSource.today.first())
        return account to categories.setCashRule(null)
    }

    /**
     * Later cash withdrawals count as spending with [categoryId], by a rule for cash. A cash account
     * is no longer one: withdrawals no longer go to it, but it keeps what was booked on it. Past
     * withdrawals stay as they are.
     */
    suspend fun keepCashAsSpending(categoryId: Long) {
        cash?.leave()
        categories.setCashRule(categoryId)
    }

    /** The user knows no category for [payee] ("Weiß ich nicht") */
    suspend fun markUnclear(payee: SetupPayee): SetupDecision.Unclear {
        categories.markUnclear(payee.counterpart)
        return SetupDecision.Unclear(payee.counterpart)
    }

    /** Takes back what [decision] wrote, so that its payee can be decided on again */
    suspend fun takeBack(decision: SetupDecision) {
        when (decision) {
            is SetupDecision.Categorized -> categories.takeBack(decision.categorization)

            is SetupDecision.Assigned -> categories.takeBack(decision.categorization)

            is SetupDecision.Cash -> {
                categories.takeBack(decision.categorization)
                decision.account?.let { cash?.takeBack(it) }
                decision.cashRuleBefore?.let { categories.setCashRule(it) }
            }

            is SetupDecision.Unclear -> categories.unmarkUnclear(decision.counterpart)

            is SetupDecision.Later -> Unit
        }
    }
}
