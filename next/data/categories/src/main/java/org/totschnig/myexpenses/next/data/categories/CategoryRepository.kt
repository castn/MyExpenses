package org.totschnig.myexpenses.next.data.categories

import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import org.totschnig.myexpenses.next.core.common.ledger.Memo
import org.totschnig.myexpenses.next.core.common.ledger.mapMemo
import org.totschnig.myexpenses.next.core.common.logTimings
import org.totschnig.myexpenses.next.core.common.shareWhileShown
import org.totschnig.myexpenses.next.core.model.ledger.CategoryInfo
import org.totschnig.myexpenses.next.core.model.ledger.LedgerSource

/**
 * The suggestions of categories for transactions without one, once for the process, see
 * [CategorySuggester]. Certain suggestions for new transactions are applied without asking by
 * [appliedAutomatically]; the decisions of the user are kept in [store]. The flows run in [scope]
 * while they are collected.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoryRepository(
    val ledgerSource: LedgerSource,
    val store: CategoryStore,
    val writing: CategoryWriting,
    scope: CoroutineScope
) {
    private val decisions: Flow<CategoryDecisions> = store.decisions

    private val categories: Flow<List<CategoryInfo>> = ledgerSource.catalog.map {
        it.categories
    }.distinctUntilChanged()

    private val inputs: Flow<List<CategoryInput>> =
        ledgerSource.ledger.mapMemo(Memo("categories: inputs", ::categoryInputs)).filterNotNull()

    /** Everything the suggestions depend on; decisions other than the rules only change the plan */
    private data class SuggestionInput(
        val inputs: List<CategoryInput>,
        val rules: List<CategoryRule>,
        val categories: List<CategoryInfo>
    )

    private val suggestionMemo = Memo<SuggestionInput, List<CategorySuggestion>>(
        "categories: suggestions"
    ) { (inputs, rules, categories) ->
        CategorySuggester(inputs, rules, categories).suggestAll(
            inputs.filter {
                it.categoryId == null
            }
        )
    }

    /** Null without consent or while loading */
    val analysis: SharedFlow<CategoryAnalysis?> =
        ledgerSource.consent
            .flatMapLatest { hasConsent ->
                if (hasConsent) {
                    combine(inputs, categories, decisions) { inputs, categories, decisions ->
                        val suggestions = suggestionMemo.of(
                            SuggestionInput(inputs, decisions.rules, categories)
                        )
                        val unclear = unclearIds(inputs, decisions.unclear)
                        CategoryAnalysis(
                            inputs,
                            decisions,
                            decisions.plan(suggestions, unclear),
                            categories,
                            unclear
                        )
                    }
                } else {
                    flowOf(null)
                }
            }
            .logTimings("categories: suggestions")
            .flowOn(Dispatchers.Default)
            .shareWhileShown(scope)

    /**
     * Ids of the transactions without category whose counterpart the user knows no category for, see
     * [CategoryDecisions.unclear]. Also without consent to the analysis, it is a decision of the user.
     */
    val unclear: SharedFlow<Set<Long>> =
        combine(inputs, decisions.map { it.unclear }.distinctUntilChanged(), ::unclearIds)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .shareWhileShown(scope)

    /** The user knows no category for [counterpart] ("Weiß ich nicht"), see [CategoryDecisions.unclear] */
    suspend fun markUnclear(counterpart: Counterpart) {
        store.update { it.withUnclear(counterpart) }
    }

    /**
     * The user chose [categoryId] for [counterpart]: those of [transactionIds] without category get
     * it, and with [always] the transactions of the counterpart get it from now on ("Immer so
     * machen"), if a rule can name it, see [CategoryRule]. The counterpart is no longer unclear.
     *
     * @return what was changed, for [takeBack]
     */
    suspend fun categorize(
        counterpart: Counterpart,
        transactionIds: List<Long>,
        categoryId: Long,
        always: Boolean
    ): Categorization {
        writing.setMissingCategory(transactionIds, categoryId)
        val withRule = always && (counterpart.payeeId != null || counterpart.merchant != null)
        var ruleBefore: Long? = null
        store.update { decisions ->
            if (withRule) {
                ruleBefore = decisions.ruleCategory(counterpart)
                decisions.withRule(counterpart, categoryId) { UUID.randomUUID().toString() }
            } else {
                decisions.withoutUnclear(counterpart)
            }
        }
        return Categorization(counterpart, transactionIds, categoryId, withRule, ruleBefore)
    }

    /**
     * Takes back [categorize]: the transactions lose the category, if they still have it, and the
     * counterpart gets back the rule it had. That it was unclear is not restored, the setup only
     * asks for counterparts that are not.
     */
    suspend fun takeBack(categorization: Categorization) {
        with(categorization) {
            transactionIds.forEach { writing.removeCategory(it, categoryId) }
            if (hasSetRule) {
                store.update { decisions ->
                    ruleBefore?.let { before ->
                        decisions.withRule(counterpart, before) { UUID.randomUUID().toString() }
                    } ?: decisions.withoutRule(counterpart)
                }
            }
        }
    }

    /**
     * The user chose [categoryId] for cash withdrawals: those of [transactionIds] without category
     * get it, and with [always] cash withdrawals get it from now on, see [CategoryRule.isCash]
     *
     * @return what was changed, for [takeBack]
     */
    suspend fun categorizeCash(
        transactionIds: List<Long>,
        categoryId: Long,
        always: Boolean
    ): CashCategorization {
        writing.setMissingCategory(transactionIds, categoryId)
        var ruleBefore: Long? = null
        if (always) {
            store.update { decisions ->
                ruleBefore = decisions.cashRuleCategory
                decisions.withCashRule(categoryId) { UUID.randomUUID().toString() }
            }
        }
        return CashCategorization(transactionIds, categoryId, always, ruleBefore)
    }

    /**
     * Cash withdrawals get [categoryId] from now on, or with null none by rule, see
     * [CategoryRule.isCash]
     *
     * @return the category of the rule before, null if there was none
     */
    suspend fun setCashRule(categoryId: Long?): Long? {
        var before: Long? = null
        store.update { decisions ->
            before = decisions.cashRuleCategory
            categoryId?.let { decisions.withCashRule(it) { UUID.randomUUID().toString() } }
                ?: decisions.withoutCashRule()
        }
        return before
    }

    /** Takes back [categorizeCash]: the transactions lose the category, the rule before comes back */
    suspend fun takeBack(categorization: CashCategorization) {
        with(categorization) {
            transactionIds.forEach { writing.removeCategory(it, categoryId) }
            if (hasSetRule) {
                store.update { decisions ->
                    ruleBefore?.let { before ->
                        decisions.withCashRule(before) { UUID.randomUUID().toString() }
                    } ?: decisions.withoutCashRule()
                }
            }
        }
    }

    /** Takes back [markUnclear] */
    suspend fun unmarkUnclear(counterpart: Counterpart) {
        store.update { it.withoutUnclear(counterpart) }
    }

    /** Whether the user knows no category for the counterpart of [transaction], see [CategoryDecisions.unclear] */
    suspend fun isUnclear(transaction: CategoryInput): Boolean {
        val unclear = decisions.first().unclear
        return unclear.isNotEmpty() && transaction.counterpart()?.key in unclear
    }

    /** The analysis the automatic decisions were last made for */
    @Volatile
    private var decidedAnalysis: CategoryAnalysis? = null

    /**
     * Applies certain suggestions for new transactions while it is collected: while the app is
     * shown and right after an import, never in the background otherwise. On the first analysis,
     * the transactions so far become the backlog.
     */
    val appliedAutomatically: SharedFlow<CategoryAnalysis> =
        analysis.filterNotNull()
            .onEach { analysis ->
                // A reused analysis was decided on already, e.g. the last one after a restart
                if (analysis === decidedAnalysis) return@onEach
                decidedAnalysis = analysis
                if (analysis.decisions.firstNewId == null) {
                    val firstNewId = (analysis.inputs.maxOfOrNull { it.id } ?: 0) + 1
                    store.update { it.copy(firstNewId = firstNewId) }
                } else if (analysis.plan.apply.isNotEmpty()) {
                    applyAutomatically(analysis.plan.apply)
                }
            }
            .shareWhileShown(scope)

    /** Gives the transactions the categories suggested for sure and remembers it was done without asking */
    suspend fun applyAutomatically(suggestions: List<CategorySuggestion>) {
        suggestions.groupBy { it.categoryId }.forEach { (categoryId, group) ->
            writing.setMissingCategory(group.map { it.transactionId }, categoryId)
        }
        store.update { it.withAutomatic(suggestions) }
    }
}

/**
 * The suggestions for the transactions analysed
 *
 * @param inputs the transactions analysed, to find those of a payee
 * @param categories the categories there are, to show and suggest them
 * @param unclear ids of the transactions without category the user knows none for, see [CategoryDecisions.unclear]
 */
class CategoryAnalysis(
    val inputs: List<CategoryInput>,
    val decisions: CategoryDecisions,
    val plan: CategoryPlan,
    val categories: List<CategoryInfo>,
    val unclear: Set<Long> = emptySet()
) {
    /** Paths of the categories by id, to show suggestions */
    val paths: Map<Long, String> = categories.associate { it.id to it.path }

    /** Learns from [inputs] only when a transaction that is typed asks for a suggestion */
    private val suggester by lazy { CategorySuggester(inputs, decisions.rules, categories) }

    /** The suggestion for a transaction that is entered and not saved yet, see [CategorySuggester] */
    fun suggestFor(input: CategoryInput): CategorySuggestion? = suggester.suggest(input)
}
