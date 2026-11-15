package org.totschnig.myexpenses.next.feature.setup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo

/**
 * The cash step: how the user keeps cash, on one card ([CashDecision]) confirmed with "Next" in the
 * bar at the bottom, as on the categories step
 *
 * @param onEnd with whether the step was left for later
 * @param onShowTransactions shows all withdrawals without category, see [CashDecision]
 */
@Composable
internal fun SetupCashPage(
    viewModel: SetupViewModel,
    currency: CurrencyInfo,
    onBack: () -> Unit,
    onEnd: (skipped: Boolean) -> Unit,
    onShowTransactions: (() -> Unit)? = null
) {
    val cash by viewModel.cash.collectAsStateWithLifecycle()
    // Taps on "Next" while something is missing, see [CardInput.missingTaps]
    var missingTaps by remember { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val card = cash
    Column(Modifier.fillMaxSize()) {
        DetailScaffold(
            onBack = onBack,
            title = stringResource(R.string.next_setup_cash_title),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                stringResource(R.string.next_setup_cash_text),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = Spacing.content)
            )
            card?.let {
                CashDecision(
                    it,
                    missingTaps,
                    currency,
                    viewModel,
                    viewModel::picked,
                    onShowTransactions
                )
            }
        }
        DecisionBar(
            onNext = {
                when {
                    // Still loading
                    card == null -> Unit

                    card.canConfirm(currency) -> {
                        viewModel.keepCash(card, card.balance(currency)?.takeIf { card.toAccount })
                        onEnd(false)
                    }

                    else -> {
                        missingTaps++
                        haptic.performHapticFeedback(HapticFeedbackType.Reject)
                    }
                }
            },
            onLater = {
                viewModel.leaveCash()
                onEnd(true)
            }
        )
    }
}
