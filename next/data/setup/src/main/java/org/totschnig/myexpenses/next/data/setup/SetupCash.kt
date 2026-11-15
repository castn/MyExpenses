package org.totschnig.myexpenses.next.data.setup

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import org.totschnig.myexpenses.next.core.model.ledger.Ledger
import org.totschnig.myexpenses.next.core.model.ledger.isCashWithdrawal
import org.totschnig.myexpenses.next.data.categories.Counterpart

/**
 * The cash withdrawals without category, decided on once for all of them in a step of their own
 * rather than with their payee, e.g. the own bank
 *
 * @param amount taken by them, in minor units of the home currency, positive
 * @param since the date [perMonth] counts from, see [setupCash]
 * @param perMonth about the cash taken in a month, in minor units of the home currency
 * @param transactions the withdrawals without category, the latest first, to check that they are
 * cash indeed, since they are told by the booking text of the bank
 */
data class SetupCash(
    val amount: Long,
    val transactionIds: List<Long>,
    val since: LocalDate,
    val perMonth: Long,
    val transactions: List<SetupTransaction> = emptyList()
) {
    /** The last [SetupPayee.RECENT] [transactions] */
    val recent: List<SetupTransaction> get() = transactions.take(SetupPayee.RECENT)

    companion object {
        /** Stands for the cash withdrawals where the setup keeps keys of payees, see [Counterpart.key] */
        const val KEY = "cash"
    }
}

/** The calendar months, the current one included, that [SetupCash.perMonth] looks at */
const val CASH_MONTHS = 12L

/**
 * The cash withdrawals of [ledger] without category, null if there are none. How much cash is
 * taken in a month counts all withdrawals of the last [CASH_MONTHS] calendar months up to [today],
 * those with a category too, so that it tells what the user needs, also after a month without
 * any; since the first of them, or, if all are older, since the first without category.
 *
 * @param cashSince the day the cash account was created: cash withdrawals from then on are left
 * out, they become transfers to it
 */
fun setupCash(ledger: Ledger, today: LocalDate, cashSince: LocalDate? = null): SetupCash? {
    val withdrawals = ledger.categorizableDebits(cashSince).filter { it.isCashWithdrawal }
    val open = withdrawals.filter { it.categoryId == null }.takeIf { it.isNotEmpty() }
        ?: return null
    val start = YearMonth.from(today).minusMonths(CASH_MONTHS - 1).atDay(1)
    val counted = withdrawals.filter { !it.date.isBefore(start) }.ifEmpty { open }
    val since = counted.minOf { it.date }
    val months = ChronoUnit.MONTHS.between(YearMonth.from(since), YearMonth.from(today)) + 1
    return SetupCash(
        amount = open.sumOf { -it.homeAmount },
        transactionIds = open.map { it.id },
        since = since,
        perMonth = counted.sumOf { -it.homeAmount } / months.coerceAtLeast(1),
        transactions = open.toSetupTransactions()
    )
}
