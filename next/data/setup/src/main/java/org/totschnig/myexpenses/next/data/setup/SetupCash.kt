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
 * @param amount taken, in minor units of the home currency, positive
 * @param since the date of the first withdrawal
 * @param until the date of the last one
 */
data class SetupCash(
    val amount: Long,
    val transactionIds: List<Long>,
    val since: LocalDate,
    val until: LocalDate
) {
    /** The calendar months from [since] to [until], both counted */
    val months: Long
        get() = ChronoUnit.MONTHS.between(YearMonth.from(since), YearMonth.from(until)) + 1

    /** About the money taken in a month */
    val perMonth: Long get() = amount / months

    companion object {
        /** Stands for the cash withdrawals where the setup keeps keys of payees, see [Counterpart.key] */
        const val KEY = "cash"
    }
}

/**
 * The cash withdrawals of [ledger] without category, null if there are none
 *
 * @param cashSince the day the cash account was created: cash withdrawals from then on are left
 * out, they become transfers to it
 */
fun setupCash(ledger: Ledger, cashSince: LocalDate? = null): SetupCash? =
    ledger.categorizableDebits(cashSince)
        .filter { it.categoryId == null && it.isCashWithdrawal }
        .takeIf { it.isNotEmpty() }
        ?.let { withdrawals ->
            SetupCash(
                amount = withdrawals.sumOf { -it.homeAmount },
                transactionIds = withdrawals.map { it.id },
                since = withdrawals.minOf { it.date },
                until = withdrawals.maxOf { it.date }
            )
        }
