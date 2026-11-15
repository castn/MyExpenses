package org.totschnig.myexpenses.next.feature.setup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.FormPickerField
import org.totschnig.myexpenses.designsystem.FormTextField
import org.totschnig.myexpenses.designsystem.ProsAndCons
import org.totschnig.myexpenses.designsystem.SegmentedChoice
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.core.ui.categories.LocalCategoryPicker
import org.totschnig.myexpenses.next.data.setup.CashChoice

/**
 * Cash in the settings: how it is kept now, and the change to spending with a category or to a
 * cash account in the app. Past transactions stay as they are.
 */
@Composable
fun CashSettingsPage(viewModel: CashSettingsViewModel, currency: CurrencyInfo, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(LocalCategoryPicker.current) { picked ->
        viewModel.picked(picked?.first)
    }
    DetailScaffold(onBack = onBack, title = stringResource(R.string.next_setup_cash_title)) {
        val settings = state ?: return@DetailScaffold
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.content)) {
            Text(cashChoiceText(settings.choice, settings.currentPath))
            Hint(R.string.next_settings_cash_text)
            if (settings.canCreateAccount) {
                SegmentedChoice(
                    options = listOf(false, true),
                    selected = settings.toAccount,
                    onSelect = viewModel::chooseAccount,
                    label = { stringResource(if (it) ACCOUNT else SPENDING) }
                ) { toAccount ->
                    if (toAccount) {
                        AccountPart(settings, currency, viewModel)
                    } else {
                        SpendingPart(settings) {
                            // Expenses only, cash withdrawals are debits
                            pick.launch(false)
                        }
                    }
                }
            } else {
                SpendingPart(settings) { pick.launch(false) }
            }
            Button(
                onClick = { viewModel.apply(settings, currency, onBack) },
                enabled = settings.canApply(currency),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.next_settings_cash_apply))
            }
        }
    }
}

@Composable
private fun AccountPart(
    settings: CashSettings,
    currency: CurrencyInfo,
    viewModel: CashSettingsViewModel
) {
    if (settings.choice is CashChoice.Account) {
        Hint(R.string.next_settings_cash_account_now)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Hint(R.string.next_setup_cash_account_text)
            ProsAndCons(
                pros = listOf(stringResource(R.string.next_setup_cash_account_pro)),
                cons = listOf(stringResource(R.string.next_setup_cash_account_con))
            )
            FormTextField(
                label = stringResource(R.string.next_setup_cash_balance),
                value = settings.balanceText,
                onValueChange = viewModel::setBalance,
                keyboardType = KeyboardType.Decimal,
                isError = settings.balanceText.isNotBlank() && settings.balance(currency) == null,
                trailing = { Text(currency.symbol) }
            )
        }
    }
}

@Composable
private fun SpendingPart(settings: CashSettings, onPick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Hint(R.string.next_setup_cash_spending_text)
        if (settings.canCreateAccount) {
            ProsAndCons(
                pros = listOf(stringResource(R.string.next_setup_cash_spending_pro)),
                cons = listOf(stringResource(R.string.next_setup_cash_spending_con))
            )
        }
        FormPickerField(
            label = stringResource(R.string.next_setup_category),
            value = settings.categoryPath.orEmpty(),
            onClick = onPick,
            placeholder = stringResource(R.string.next_setup_choose_category)
        )
    }
}

/** How cash is kept now, e.g. "As spending: Bargeld" */
@Composable
fun cashChoiceText(choice: CashChoice, categoryPath: String?): String = when (choice) {
    CashChoice.Open -> stringResource(R.string.next_settings_cash_open)

    is CashChoice.Spending ->
        stringResource(R.string.next_settings_cash_spending, categoryPath ?: "…")

    is CashChoice.Account -> stringResource(R.string.next_settings_cash_account)
}

@Composable
private fun Hint(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private val ACCOUNT = R.string.next_setup_cash_account
private val SPENDING = R.string.next_setup_cash_spending
