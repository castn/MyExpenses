package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import org.totschnig.myexpenses.next.core.model.ledger.Ledger
import org.totschnig.myexpenses.next.core.model.ledger.LedgerTransaction
import org.totschnig.myexpenses.next.data.debts.DebtTransaction

/**
 * The amount of an expense the user paid with [transaction], as typed into the form, in the
 * currency of the group: the amount of the transaction in the same currency, its value in the
 * home currency for a group in the home currency, else empty for the user to type
 */
fun paidAmountText(
    transaction: DebtTransaction,
    group: ExpenseGroup,
    homeCurrency: String,
    fractionDigits: Int
): String = when (group.currency) {
    transaction.currency -> amountText(-transaction.amount, fractionDigits)
    homeCurrency -> amountText(-transaction.homeAmount, fractionDigits)
    else -> ""
}

/**
 * Debits of the user that could have paid an expense of a group: no movements between own
 * accounts, not yet an expense of a group, from [since] on, the latest first
 */
fun expenseCandidates(
    ledger: Ledger,
    groups: List<ExpenseGroup>,
    since: LocalDate
): List<LedgerTransaction> {
    val taken = groups.flatMapTo(HashSet()) { group ->
        group.expenses.mapNotNull { it.transactionId }
    }
    return ledger.transactions
        .filter {
            it.amount < 0 && it.targetAccountId == null && it.transferAccountId == null &&
                it.id !in taken && !it.date.isBefore(since)
        }
        .sortedByDescending { it.date }
}
