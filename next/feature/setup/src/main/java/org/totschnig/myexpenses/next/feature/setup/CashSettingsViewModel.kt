package org.totschnig.myexpenses.next.feature.setup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.totschnig.myexpenses.next.core.common.stateWhileShown
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.data.setup.CashChoice
import org.totschnig.myexpenses.next.data.setup.SetupRepository
import org.totschnig.myexpenses.next.data.transactions.parseAmountText

/**
 * How the user keeps cash, changed in the settings after the cash step: as spending with a category
 * or in a cash account in the app. What is chosen and not applied yet is kept in [savedState], so
 * that the category picker can return to a new process.
 */
class CashSettingsViewModel(
    private val repository: SetupRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val toAccount = savedState.getStateFlow<Boolean?>(KEY_TO_ACCOUNT, null)
    private val balanceText = savedState.getStateFlow(KEY_BALANCE, "")
    private val picked = savedState.getStateFlow<Long?>(KEY_CATEGORY, null)

    /** Null while loading */
    val state: StateFlow<CashSettings?> = combine(
        repository.cashChoice,
        repository.categoryPaths,
        toAccount,
        balanceText,
        picked
    ) { choice, paths, toAccount, balanceText, picked ->
        val current = choice as? CashChoice.Spending
        val categoryId = picked ?: current?.categoryId
        CashSettings(
            choice = choice,
            currentPath = current?.categoryId?.let(paths::get),
            canCreateAccount = repository.canCreateCashAccount,
            toAccount = repository.canCreateCashAccount &&
                (toAccount ?: (choice is CashChoice.Account)),
            balanceText = balanceText,
            categoryId = categoryId,
            categoryPath = categoryId?.let(paths::get)
        )
    }.stateWhileShown(viewModelScope, null)

    fun chooseAccount(toAccount: Boolean) {
        savedState[KEY_TO_ACCOUNT] = toAccount
    }

    fun setBalance(text: String) {
        savedState[KEY_BALANCE] = text
    }

    /** The category picker returned [categoryId], null if it was left without one */
    fun picked(categoryId: Long?) {
        categoryId?.let { savedState[KEY_CATEGORY] = it }
    }

    /** Applies [settings] if they can be, see [CashSettings.canApply]; then [onDone] */
    fun apply(settings: CashSettings, currency: CurrencyInfo, onDone: () -> Unit) {
        if (!settings.canApply(currency)) return
        viewModelScope.launch {
            if (settings.toAccount) {
                settings.balance(currency)?.let { repository.openCashAccount(it) }
            } else {
                settings.categoryId?.let { repository.keepCashAsSpending(it) }
            }
            listOf(KEY_TO_ACCOUNT, KEY_CATEGORY).forEach { savedState[it] = null }
            savedState[KEY_BALANCE] = ""
            onDone()
        }
    }

    private companion object {
        const val KEY_TO_ACCOUNT = "cash_settings_to_account"
        const val KEY_BALANCE = "cash_settings_balance"
        const val KEY_CATEGORY = "cash_settings_category"
    }
}

/**
 * The page of cash in the settings
 *
 * @param choice how the user keeps cash now
 * @param currentPath the category of cash as spending now, null if it is not spending
 * @param toAccount the user chose a cash account, else spending
 * @param balanceText what a new cash account is to hold, as typed
 * @param categoryId for spending: the one picked, else the one of now
 */
data class CashSettings(
    val choice: CashChoice,
    val currentPath: String?,
    val canCreateAccount: Boolean,
    val toAccount: Boolean,
    val balanceText: String,
    val categoryId: Long?,
    val categoryPath: String?
) {
    /** The choice is how cash is kept now already, nothing to apply */
    val isCurrent: Boolean
        get() = when (choice) {
            is CashChoice.Account -> toAccount
            is CashChoice.Spending -> !toAccount && categoryId == choice.categoryId
            CashChoice.Open -> false
        }

    /** What a new cash account is to hold in minor units of [currency], null if it is no amount */
    fun balance(currency: CurrencyInfo): Long? =
        parseAmountText(balanceText, currency.fractionDigits)

    /** Something changes, and what it needs is there: the balance or the category */
    fun canApply(currency: CurrencyInfo): Boolean = !isCurrent &&
        if (toAccount) balance(currency) != null else categoryId != null
}
