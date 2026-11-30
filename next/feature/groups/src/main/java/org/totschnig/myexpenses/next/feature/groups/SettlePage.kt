package org.totschnig.myexpenses.next.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.totschnig.myexpenses.designsystem.ActionChip
import org.totschnig.myexpenses.designsystem.ActionChipRow
import org.totschnig.myexpenses.designsystem.DetailCard
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.FormTextField
import org.totschnig.myexpenses.designsystem.HintRow
import org.totschnig.myexpenses.designsystem.InfoRow
import org.totschnig.myexpenses.designsystem.SectionTitle
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.designsystem.theme.LocalSemanticColors
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.ui.LocalAmountFormatter
import org.totschnig.myexpenses.next.data.debts.payeeSuggestions

/**
 * Settling a group: for each member something is open with, the payee who gets the debt, and for
 * a group in another currency the value of the debt in the home currency
 */
@Composable
internal fun SettlePage(viewModel: GroupsViewModel, onBack: () -> Unit) {
    val form by viewModel.settleForm.collectAsStateWithLifecycle()
    val draft = form.draft ?: return
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val group = groups?.find { it.group.id == form.groupId }?.group ?: return
    val payees by viewModel.payees.collectAsStateWithLifecycle()
    val currency = viewModel.currencyOf(group)
    val home = viewModel.homeCurrency
    val isForeign = group.currency != home.code
    val formatter = LocalAmountFormatter.current
    val colors = LocalSemanticColors.current
    DetailScaffold(
        onBack = onBack,
        title = stringResource(R.string.next_group_settle_title),
        actions = {
            Button(onClick = viewModel::settle) { Text(stringResource(R.string.next_group_settle)) }
        }
    ) {
        DetailCard {
            HintRow(
                stringResource(
                    if (form.open.isEmpty()) {
                        R.string.next_group_settle_nothing
                    } else {
                        R.string.next_group_settle_intro
                    }
                ),
                isFirst = true
            )
        }
        form.open.forEach { (memberId, amount) ->
            val member = group.member(memberId) ?: return@forEach
            SectionTitle(member.name)
            DetailCard {
                InfoRow(
                    settlementTitle(member, amount),
                    formatter.format(amount, currency),
                    isFirst = true,
                    valueColor = colors.amountColor(amount.compareTo(0))
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val payee = draft.payees[memberId].orEmpty()
                val missing = memberId in form.problems.payees
                FormTextField(
                    label = stringResource(R.string.next_group_settle_payee, member.name),
                    value = payee,
                    onValueChange = {
                        viewModel.changeSettle(draft.copy(payees = draft.payees + (memberId to it)))
                    },
                    isError = missing,
                    supportingText = stringResource(R.string.next_group_settle_payee_missing)
                        .takeIf { missing }
                )
                val suggestions = payeeSuggestions(payees, payee)
                if (suggestions.isNotEmpty()) {
                    ActionChipRow {
                        suggestions.forEach { name ->
                            ActionChip(
                                text = name,
                                icon = Icons.Outlined.Person,
                                onClick = {
                                    viewModel.changeSettle(
                                        draft.copy(
                                            payees =
                                                draft.payees + (memberId to name)
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                if (isForeign) {
                    val equivalentMissing = memberId in form.problems.equivalents
                    FormTextField(
                        label = stringResource(R.string.next_group_settle_equivalent, home.code),
                        value = draft.equivalentTexts[memberId].orEmpty(),
                        onValueChange = {
                            viewModel.changeSettle(
                                draft.copy(
                                    equivalentTexts =
                                        draft.equivalentTexts + (memberId to it)
                                )
                            )
                        },
                        keyboardType = KeyboardType.Decimal,
                        isError = equivalentMissing,
                        supportingText = stringResource(
                            R.string.next_group_settle_equivalent_missing
                        )
                            .takeIf { equivalentMissing },
                        trailing = { Text(home.symbol) }
                    )
                }
            }
        }
    }
}
