package org.totschnig.myexpenses.next.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.format.FormatStyle
import org.totschnig.myexpenses.designsystem.ChoiceChips
import org.totschnig.myexpenses.designsystem.DateDialog
import org.totschnig.myexpenses.designsystem.DetailCard
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.FormPickerField
import org.totschnig.myexpenses.designsystem.FormTextField
import org.totschnig.myexpenses.designsystem.HintRow
import org.totschnig.myexpenses.designsystem.LinkRow
import org.totschnig.myexpenses.designsystem.PickDialog
import org.totschnig.myexpenses.designsystem.SectionTitle
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.designsystem.SwitchRow
import org.totschnig.myexpenses.designsystem.TopBarAction
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.core.ui.LocalAmountFormatter
import org.totschnig.myexpenses.next.core.ui.rememberDateFormatter
import org.totschnig.myexpenses.next.data.groups.ExpenseDraft
import org.totschnig.myexpenses.next.data.groups.ExpenseGroup
import org.totschnig.myexpenses.next.data.groups.ExpenseProblem
import org.totschnig.myexpenses.next.data.groups.SplitMode
import org.totschnig.myexpenses.next.data.transactions.parseAmountText

/**
 * The form of an expense: what for, amount, day, who paid, the transaction of the user that paid
 * it, and how it is shared: equally among those switched on, by shares or by fixed amounts
 */
@Composable
internal fun ExpenseFormPage(viewModel: GroupsViewModel, onBack: () -> Unit) {
    val form by viewModel.expenseForm.collectAsStateWithLifecycle()
    val draft = form.draft ?: return
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val group = groups?.find { it.group.id == form.groupId }?.group ?: return
    DetailScaffold(
        onBack = onBack,
        title = stringResource(
            if (draft.id == null) {
                R.string.next_group_expense_new
            } else {
                R.string.next_group_expense_edit
            }
        ),
        actions = {
            val id = draft.id
            if (id != null) {
                TopBarAction(
                    Icons.Outlined.Delete,
                    stringResource(R.string.next_group_expense_delete)
                ) {
                    viewModel.deleteExpense(group.id, id)
                    onBack()
                }
            }
            Button(onClick = viewModel::saveExpense) {
                Text(stringResource(R.string.next_group_save))
            }
        }
    ) {
        ExpenseFields(draft, form.problems, group, viewModel)
    }
}

@Composable
private fun ExpenseFields(
    draft: ExpenseDraft,
    problems: Set<ExpenseProblem>,
    group: ExpenseGroup,
    viewModel: GroupsViewModel
) {
    var showDate by rememberSaveable { mutableStateOf(false) }
    val dateFormatter = rememberDateFormatter(FormatStyle.FULL)
    val currency = viewModel.currencyOf(group)
    val onChange = viewModel::changeExpense
    Column(
        modifier = Modifier.padding(horizontal = Spacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FormTextField(
            label = stringResource(R.string.next_group_expense_label),
            value = draft.label,
            onValueChange = { onChange(draft.copy(label = it)) },
            isError = ExpenseProblem.Label in problems,
            supportingText = stringResource(R.string.next_group_expense_label_missing)
                .takeIf { ExpenseProblem.Label in problems }
        )
        FormTextField(
            label = stringResource(R.string.next_group_expense_amount),
            value = draft.amountText,
            onValueChange = { onChange(draft.copy(amountText = it)) },
            keyboardType = KeyboardType.Decimal,
            isError = ExpenseProblem.Amount in problems,
            supportingText = stringResource(R.string.next_group_expense_amount_invalid)
                .takeIf { ExpenseProblem.Amount in problems },
            trailing = { Text(currency.symbol) }
        )
        FormPickerField(
            label = stringResource(R.string.next_group_expense_date),
            value = dateFormatter.format(draft.date),
            onClick = { showDate = true }
        )
    }
    SectionTitle(stringResource(R.string.next_group_expense_paid_by))
    ChoiceChips(
        options = group.members,
        selected = group.member(draft.paidBy),
        label = { memberName(it) },
        onSelect = { member ->
            // Only the user pays with a transaction of theirs
            onChange(
                draft.copy(
                    paidBy = member.id,
                    transactionId = draft.transactionId.takeIf { member.isMe }
                )
            )
        },
        modifier = Modifier.padding(horizontal = Spacing.screen)
    )
    if (draft.paidBy == group.me.id) Transaction(draft, viewModel)
    SectionTitle(stringResource(R.string.next_group_expense_split))
    Split(draft, problems, group, currency, onChange)
    if (showDate) {
        DateDialog(
            initial = draft.date,
            onConfirm = {
                onChange(draft.copy(date = it))
                showDate = false
            },
            onDismiss = { showDate = false }
        )
    }
}

/** The transaction of the user that paid the expense, picked from the latest debits */
@Composable
private fun Transaction(draft: ExpenseDraft, viewModel: GroupsViewModel) {
    val candidates by viewModel.candidates.collectAsStateWithLifecycle()
    var pick by rememberSaveable { mutableStateOf(false) }
    val formatter = LocalAmountFormatter.current
    val dateFormatter = rememberDateFormatter(FormatStyle.MEDIUM)
    if (draft.transactionId == null && candidates.isEmpty()) return
    DetailCard(Modifier.padding(top = 8.dp)) {
        if (draft.transactionId != null) {
            HintRow(stringResource(R.string.next_group_expense_transaction), isFirst = true)
            LinkRow(
                stringResource(R.string.next_group_expense_transaction_unlink),
                onClick = { viewModel.changeExpense(draft.copy(transactionId = null)) }
            )
        } else {
            LinkRow(
                stringResource(R.string.next_group_expense_transaction_pick),
                onClick = { pick = true },
                isFirst = true
            )
        }
    }
    if (!pick) return
    PickDialog(
        title = stringResource(R.string.next_group_expense_transaction_pick),
        options = candidates,
        label = { it.payeeName ?: it.comment ?: it.accountLabel.orEmpty() },
        supportingText = { dateFormatter.format(it.date) },
        value = {
            formatter.format(
                it.amount,
                viewModel.currencyOf(it.currency ?: viewModel.homeCurrency.code)
            )
        },
        onSelect = {
            viewModel.pickTransaction(it)
            pick = false
        },
        onDismiss = { pick = false }
    )
}

@Composable
private fun Split(
    draft: ExpenseDraft,
    problems: Set<ExpenseProblem>,
    group: ExpenseGroup,
    currency: CurrencyInfo,
    onChange: (ExpenseDraft) -> Unit
) {
    ChoiceChips(
        options = SplitMode.entries,
        selected = draft.mode,
        label = { stringResource(it.label) },
        onSelect = { mode -> onChange(draft.switchTo(mode, group)) },
        modifier = Modifier.padding(horizontal = Spacing.screen)
    )
    val missing = ExpenseProblem.Shares in problems
    when (draft.mode) {
        SplitMode.EQUAL -> DetailCard(Modifier.padding(top = 8.dp)) {
            group.members.forEachIndexed { index, member ->
                SwitchRow(
                    label = memberName(member),
                    checked = draft.values[member.id] == "1",
                    onCheckedChange = { on ->
                        onChange(
                            draft.copy(
                                values =
                                    draft.values + (member.id to if (on) "1" else "0")
                            )
                        )
                    },
                    isFirst = index == 0
                )
            }
            if (missing) {
                HintRow(
                    stringResource(R.string.next_group_split_missing),
                    isWarning = true
                )
            }
        }

        SplitMode.WEIGHTS, SplitMode.AMOUNTS -> Column(
            modifier = Modifier.padding(horizontal = Spacing.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isAmount = draft.mode == SplitMode.AMOUNTS
            group.members.forEach { member ->
                FormTextField(
                    label = stringResource(
                        if (isAmount) {
                            R.string.next_group_split_amount
                        } else {
                            R.string.next_group_split_weight
                        },
                        memberName(member)
                    ),
                    value = draft.values[member.id].orEmpty(),
                    onValueChange = {
                        onChange(draft.copy(values = draft.values + (member.id to it)))
                    },
                    keyboardType = if (isAmount) KeyboardType.Decimal else KeyboardType.Number,
                    isError = missing,
                    trailing = if (isAmount) {
                        { Text(currency.symbol) }
                    } else {
                        null
                    }
                )
            }
            if (isAmount) AmountsSum(draft, currency, missing)
        }
    }
}

/** E.g. "25.00 € of 30.00 €", so that the user sees what is still to share */
@Composable
private fun AmountsSum(draft: ExpenseDraft, currency: CurrencyInfo, missing: Boolean) {
    val formatter = LocalAmountFormatter.current
    val digits = currency.fractionDigits
    val sum = draft.values.values.sumOf { parseAmountText(it, digits) ?: 0L }
    val amount = parseAmountText(draft.amountText, digits) ?: 0L
    DetailCard {
        HintRow(
            stringResource(
                R.string.next_group_split_sum,
                formatter.format(sum, currency),
                formatter.format(amount, currency)
            ),
            isFirst = true,
            isWarning = missing || sum != amount
        )
    }
}

private val SplitMode.label
    get() = when (this) {
        SplitMode.EQUAL -> R.string.next_group_split_equal
        SplitMode.WEIGHTS -> R.string.next_group_split_weights
        SplitMode.AMOUNTS -> R.string.next_group_split_amounts
    }

/**
 * The draft in another mode: equal parts and shares start with all who shared it so far, amounts
 * start empty
 */
private fun ExpenseDraft.switchTo(mode: SplitMode, group: ExpenseGroup): ExpenseDraft {
    if (mode == this.mode) return this
    val sharing = group.members.map { it.id }.filter { id ->
        this.mode == SplitMode.AMOUNTS || (values[id]?.trim()?.toLongOrNull() ?: 0L) > 0
    }
    val values = when (mode) {
        SplitMode.EQUAL, SplitMode.WEIGHTS -> group.members.associate {
            it.id to
                if (it.id in sharing) "1" else "0"
        }

        SplitMode.AMOUNTS -> emptyMap()
    }
    return copy(mode = mode, values = values)
}
