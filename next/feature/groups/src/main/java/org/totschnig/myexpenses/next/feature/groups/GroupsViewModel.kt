package org.totschnig.myexpenses.next.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.next.core.common.stateWhileShown
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.core.model.ledger.LedgerSource
import org.totschnig.myexpenses.next.core.model.ledger.LedgerTransaction
import org.totschnig.myexpenses.next.core.model.ledger.TagInfo
import org.totschnig.myexpenses.next.data.groups.ExpenseCheck
import org.totschnig.myexpenses.next.data.groups.ExpenseDraft
import org.totschnig.myexpenses.next.data.groups.ExpenseGroup
import org.totschnig.myexpenses.next.data.groups.ExpenseProblem
import org.totschnig.myexpenses.next.data.groups.GroupCheck
import org.totschnig.myexpenses.next.data.groups.GroupDraft
import org.totschnig.myexpenses.next.data.groups.GroupExpense
import org.totschnig.myexpenses.next.data.groups.GroupProblem
import org.totschnig.myexpenses.next.data.groups.GroupRepository
import org.totschnig.myexpenses.next.data.groups.GroupState
import org.totschnig.myexpenses.next.data.groups.SettleDraft
import org.totschnig.myexpenses.next.data.groups.SettleProblems
import org.totschnig.myexpenses.next.data.groups.amountText
import org.totschnig.myexpenses.next.data.groups.expenseCandidates
import org.totschnig.myexpenses.next.data.groups.newExpense
import org.totschnig.myexpenses.next.data.groups.openWithMe
import org.totschnig.myexpenses.next.data.groups.toDraft
import org.totschnig.myexpenses.next.data.groups.validate
import timber.log.Timber

/**
 * The form of a group
 *
 * @param savedId set once the draft is saved, until [GroupActions.savedShown]
 */
data class GroupFormState(
    val draft: GroupDraft? = null,
    val problems: Set<GroupProblem> = emptySet(),
    val savedId: String? = null
)

/** The form of an expense of the group [groupId] */
data class ExpenseFormState(
    val groupId: String? = null,
    val draft: ExpenseDraft? = null,
    val problems: Set<ExpenseProblem> = emptySet(),
    val isSaved: Boolean = false
)

/**
 * Settling the group [groupId]
 *
 * @param open see [openWithMe]
 */
data class SettleFormState(
    val groupId: String? = null,
    val draft: SettleDraft? = null,
    val open: Map<String, Long> = emptyMap(),
    val problems: SettleProblems = SettleProblems(emptySet(), emptySet()),
    val isSettled: Boolean = false
)

/** What a change resulted in, shown once */
enum class GroupMessage { Refused, ReopenRefused }

/**
 * What can be done on the pages of the groups, apart from expenses ([ExpenseActions]) and settling
 * ([SettleActions])
 */
interface GroupActions {
    /** Starts the form of a new group, with [name] and [tagId] if given, or of [group] to change it */
    fun startGroup(group: ExpenseGroup? = null, name: String = "", tagId: Long? = null)

    fun changeGroup(draft: GroupDraft)

    /** @param me the name of the user in a new group */
    fun saveGroup(me: String)

    fun cancelGroup()

    fun deleteGroup(groupId: String)

    fun reopen(groupId: String)

    /** Closes the debt with what is left of it */
    fun forgive(debtId: Long)

    fun savedShown()

    fun messageShown()
}

/** What can be done with the expenses of a group */
interface ExpenseActions {
    /** Starts the form of a new expense of the group, or of [expense] to change it */
    fun startExpense(group: ExpenseGroup, expense: GroupExpense? = null)

    /** Starts the form of an expense the user paid with the transaction */
    fun startExpenseOf(groupId: String, transactionId: Long, label: String)

    fun changeExpense(draft: ExpenseDraft)

    /** Takes label, amount and day of the expense from [transaction], which paid it */
    fun pickTransaction(transaction: LedgerTransaction)

    fun saveExpense()

    fun cancelExpense()

    fun deleteExpense(groupId: String, expenseId: String)
}

/** Settling a group */
interface SettleActions {
    fun startSettle(group: ExpenseGroup)

    fun changeSettle(draft: SettleDraft)

    fun settle()

    fun cancelSettle()
}

/** The pages of the groups: the list, a group, its form, the form of an expense and settling */
class GroupsViewModel(
    private val repository: GroupRepository,
    private val ledgerSource: LedgerSource,
    private val savedState: SavedStateHandle,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : ViewModel(),
    GroupActions,
    ExpenseActions,
    SettleActions {

    /** Null while loading */
    val groups: StateFlow<List<GroupState>?> =
        repository.groups.stateWhileShown(viewModelScope, null)

    /** The tags the payments of a settlement can get */
    val tags: StateFlow<List<TagInfo>> =
        ledgerSource.catalog.map { it.tags }.stateWhileShown(viewModelScope, emptyList())

    /** Paths of the categories by id, to show the category of a group */
    val categoryPaths: StateFlow<Map<Long, String>> =
        ledgerSource.catalog.map { it.categoryPaths }.stateWhileShown(viewModelScope, emptyMap())

    private val _currencies = MutableStateFlow(listOf(repository.homeCurrency))

    /** The currencies a group can be in, the home currency first */
    val currencies: StateFlow<List<CurrencyInfo>> = _currencies.asStateFlow()

    val homeCurrency: CurrencyInfo get() = repository.homeCurrency

    /** The currency of [group], with its fraction digits */
    fun currencyOf(group: ExpenseGroup): CurrencyInfo = currencyOf(group.currency)

    /** The currency with [code], with its fraction digits */
    fun currencyOf(code: String): CurrencyInfo = _currencies.value.find { it.code == code }
        ?: CurrencyInfo(code, code, homeCurrency.fractionDigits)

    private val _groupForm = MutableStateFlow(GroupFormState(draft = savedState[KEY_GROUP]))
    val groupForm: StateFlow<GroupFormState> = _groupForm.asStateFlow()

    private val _expenseForm = MutableStateFlow(
        ExpenseFormState(groupId = savedState[KEY_EXPENSE_GROUP], draft = savedState[KEY_EXPENSE])
    )
    val expenseForm: StateFlow<ExpenseFormState> = _expenseForm.asStateFlow()

    private val _settleForm = MutableStateFlow(
        SettleFormState(groupId = savedState[KEY_SETTLE_GROUP], draft = savedState[KEY_SETTLE])
    )
    val settleForm: StateFlow<SettleFormState> = _settleForm.asStateFlow()

    private val _payees = MutableStateFlow<List<String>>(emptyList())

    /** The names of the payees, to pick one when settling */
    val payees: StateFlow<List<String>> = _payees.asStateFlow()

    private val _message = MutableStateFlow<GroupMessage?>(null)
    val message: StateFlow<GroupMessage?> = _message.asStateFlow()

    /**
     * Debits of the last months that could have paid an expense of a group, none without consent
     * to analyse the transactions
     */
    val candidates: StateFlow<List<LedgerTransaction>> =
        combine(ledgerSource.ledger, repository.groups, ledgerSource.today) {
                ledger,
                groups,
                today
            ->
            ledger?.let {
                expenseCandidates(
                    it,
                    groups.map { state ->
                        state.group
                    },
                    today.minusMonths(CANDIDATE_MONTHS)
                )
            }.orEmpty()
        }.flowOn(io).stateWhileShown(viewModelScope, emptyList())

    init {
        viewModelScope.launch {
            _currencies.value = repository.currencies()
            val settling = _settleForm.value
            if (settling.groupId != null) {
                group(settling.groupId)?.let { group ->
                    _settleForm.update { it.copy(open = group.openWithMe()) }
                }
                _payees.value = repository.settling.payeeNames()
            }
        }
    }

    /** The group with [groupId] and the state of its settlement; null if it is gone */
    fun state(groupId: String): Flow<GroupState?> =
        repository.groups.map { states -> states.find { it.group.id == groupId } }

    private suspend fun group(groupId: String) =
        repository.groups.first().find { it.group.id == groupId }?.group

    override fun startGroup(group: ExpenseGroup?, name: String, tagId: Long?) {
        val draft = group?.toDraft(group.categoryId?.let { categoryPaths.value[it] })
            ?: GroupDraft(name = name, currency = homeCurrency.code, tagId = tagId)
        setGroupDraft(draft)
        _groupForm.update { it.copy(problems = emptySet(), savedId = null) }
    }

    override fun changeGroup(draft: GroupDraft) = setGroupDraft(draft)

    private fun setGroupDraft(draft: GroupDraft?) {
        savedState[KEY_GROUP] = draft
        _groupForm.update { it.copy(draft = draft) }
    }

    override fun saveGroup(me: String) {
        val draft = _groupForm.value.draft ?: return
        viewModelScope.launch {
            val existing = draft.id?.let { group(it) }
            when (val check = draft.validate(existing, me)) {
                is GroupCheck.Invalid -> _groupForm.update { it.copy(problems = check.problems) }

                is GroupCheck.Valid -> {
                    repository.save(check.group)
                    setGroupDraft(null)
                    _groupForm.update { it.copy(problems = emptySet(), savedId = check.group.id) }
                }
            }
        }
    }

    override fun cancelGroup() {
        setGroupDraft(null)
        _groupForm.update { it.copy(problems = emptySet()) }
    }

    override fun deleteGroup(groupId: String) {
        viewModelScope.launch { repository.delete(groupId) }
    }

    override fun startExpense(group: ExpenseGroup, expense: GroupExpense?) {
        val draft = expense?.toDraft(currencyOf(group).fractionDigits)
            ?: group.newExpense(LocalDate.now())
        setExpenseDraft(group.id, draft)
    }

    override fun startExpenseOf(groupId: String, transactionId: Long, label: String) {
        viewModelScope.launch {
            val group = group(groupId) ?: return@launch
            val existing = group.expenseOf(transactionId)
            if (existing != null) {
                startExpense(group, existing)
                return@launch
            }
            val draft = repository.expenseOf(
                group,
                transactionId,
                label,
                currencyOf(group).fractionDigits,
                LocalDate.now()
            ) ?: return@launch
            setExpenseDraft(groupId, draft)
        }
    }

    private fun setExpenseDraft(groupId: String?, draft: ExpenseDraft?) {
        savedState[KEY_EXPENSE_GROUP] = groupId
        savedState[KEY_EXPENSE] = draft
        _expenseForm.value = ExpenseFormState(groupId = groupId, draft = draft)
    }

    override fun changeExpense(draft: ExpenseDraft) {
        savedState[KEY_EXPENSE] = draft
        _expenseForm.update { it.copy(draft = draft) }
    }

    override fun pickTransaction(transaction: LedgerTransaction) {
        val form = _expenseForm.value
        val draft = form.draft ?: return
        viewModelScope.launch {
            val group = form.groupId?.let { group(it) } ?: return@launch
            val currency = currencyOf(group)
            val amount = when (group.currency) {
                transaction.currency -> amountText(-transaction.amount, currency.fractionDigits)
                homeCurrency.code -> amountText(-transaction.homeAmount, currency.fractionDigits)
                else -> draft.amountText
            }
            changeExpense(
                draft.copy(
                    label = draft.label.ifBlank {
                        transaction.payeeName
                            ?: transaction.comment.orEmpty()
                    },
                    amountText = amount,
                    date = transaction.date,
                    paidBy = group.me.id,
                    transactionId = transaction.id
                )
            )
        }
    }

    override fun saveExpense() {
        val form = _expenseForm.value
        val draft = form.draft ?: return
        val groupId = form.groupId ?: return
        viewModelScope.launch {
            val group = group(groupId) ?: return@launch
            when (val check = draft.validate(currencyOf(group).fractionDigits)) {
                is ExpenseCheck.Invalid -> _expenseForm.update {
                    it.copy(problems = check.problems)
                }

                is ExpenseCheck.Valid -> {
                    repository.saveExpense(groupId, check.expense)
                    savedState[KEY_EXPENSE] = null
                    _expenseForm.value = ExpenseFormState(groupId = groupId, isSaved = true)
                }
            }
        }
    }

    override fun cancelExpense() = setExpenseDraft(null, null)

    override fun deleteExpense(groupId: String, expenseId: String) {
        viewModelScope.launch { repository.deleteExpense(groupId, expenseId) }
        setExpenseDraft(null, null)
    }

    override fun startSettle(group: ExpenseGroup) {
        val open = group.openWithMe()
        val draft =
            SettleDraft(payees = open.mapValues { (id, _) -> group.member(id)?.name.orEmpty() })
        setSettleDraft(group.id, draft)
        _settleForm.update { it.copy(open = open) }
        viewModelScope.launch {
            _payees.value = repository.settling.payeeNames()
            val equivalents = repository.settling.suggestedEquivalents(group)
            if (equivalents.isNotEmpty()) {
                val digits = homeCurrency.fractionDigits
                val texts = equivalents.mapValues { (_, value) -> amountText(value, digits) }
                _settleForm.value.draft?.let { changeSettle(it.copy(equivalentTexts = texts)) }
            }
        }
    }

    private fun setSettleDraft(groupId: String?, draft: SettleDraft?) {
        savedState[KEY_SETTLE_GROUP] = groupId
        savedState[KEY_SETTLE] = draft
        _settleForm.value = SettleFormState(groupId = groupId, draft = draft)
    }

    override fun changeSettle(draft: SettleDraft) {
        savedState[KEY_SETTLE] = draft
        _settleForm.update { it.copy(draft = draft) }
    }

    override fun settle() {
        val form = _settleForm.value
        val draft = form.draft ?: return
        val groupId = form.groupId ?: return
        viewModelScope.launch {
            val group = group(groupId) ?: return@launch
            val isForeign = group.currency != homeCurrency.code
            val (debts, problems) =
                draft.validate(group.openWithMe(), isForeign, homeCurrency.fractionDigits)
            if (!problems.isEmpty) {
                _settleForm.update { it.copy(problems = problems) }
                return@launch
            }
            try {
                repository.settling.settle(groupId, debts, LocalDate.now())
                savedState[KEY_SETTLE_GROUP] = null
                savedState[KEY_SETTLE] = null
                _settleForm.value = SettleFormState(groupId = groupId, isSettled = true)
            } catch (e: IllegalStateException) {
                Timber.w(e)
                _message.value = GroupMessage.Refused
            }
        }
    }

    override fun cancelSettle() = setSettleDraft(null, null)

    override fun reopen(groupId: String) {
        viewModelScope.launch {
            try {
                if (!repository.settling.reopen(groupId)) {
                    _message.value =
                        GroupMessage.ReopenRefused
                }
            } catch (e: IllegalStateException) {
                Timber.w(e)
                _message.value = GroupMessage.Refused
            }
        }
    }

    override fun forgive(debtId: Long) {
        viewModelScope.launch {
            try {
                repository.settling.forgive(debtId)
            } catch (e: IllegalStateException) {
                Timber.w(e)
                _message.value = GroupMessage.Refused
            }
        }
    }

    override fun savedShown() {
        _groupForm.update { it.copy(savedId = null) }
        _expenseForm.update { it.copy(isSaved = false) }
        _settleForm.update { it.copy(isSettled = false) }
    }

    override fun messageShown() {
        _message.value = null
    }

    private companion object {
        const val KEY_GROUP = "groupDraft"
        const val KEY_EXPENSE_GROUP = "groupExpenseGroup"
        const val KEY_EXPENSE = "groupExpenseDraft"
        const val KEY_SETTLE_GROUP = "groupSettleGroup"
        const val KEY_SETTLE = "groupSettleDraft"

        /** How far back transactions are offered for an expense */
        const val CANDIDATE_MONTHS = 3L
    }
}
