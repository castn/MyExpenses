package org.totschnig.myexpenses.next.data.analysis

import java.time.LocalDate
import org.totschnig.myexpenses.next.core.model.ledger.Ledger

enum class PeriodKind {
    MONTH,
    YEAR,

    /** The twelve months up to today, e.g. from 14 October 2025 to 13 October 2026 */
    TWELVE_MONTHS
}

/**
 * A calendar month or year, or twelve months, from [start] to [end], both included. The current one
 * ends today.
 */
data class SpendingPeriod(val kind: PeriodKind, val start: LocalDate, val end: LocalDate) {

    /** The whole period before this one */
    fun previous(): SpendingPeriod = when (kind) {
        PeriodKind.MONTH -> start.minusMonths(1).let {
            SpendingPeriod(kind, it, it.plusMonths(1).minusDays(1))
        }

        PeriodKind.YEAR -> start.minusYears(1).let {
            SpendingPeriod(kind, it, it.plusYears(1).minusDays(1))
        }

        PeriodKind.TWELVE_MONTHS -> SpendingPeriod(kind, start.minusYears(1), start.minusDays(1))
    }

    /** Whether the whole period is in a ledger read [today], see [Ledger.HISTORY_MONTHS] */
    fun isInLedger(today: LocalDate) = !start.isBefore(today.minusMonths(Ledger.HISTORY_MONTHS))

    companion object {
        /**
         * @param offset 0 for the current month or year, 1 for the one before and so on
         */
        fun of(kind: PeriodKind, offset: Int, today: LocalDate): SpendingPeriod {
            val current = when (kind) {
                PeriodKind.MONTH -> SpendingPeriod(kind, today.withDayOfMonth(1), today)

                PeriodKind.YEAR -> SpendingPeriod(kind, today.withDayOfYear(1), today)

                PeriodKind.TWELVE_MONTHS -> SpendingPeriod(
                    kind,
                    today.minusYears(1).plusDays(1),
                    today
                )
            }
            return (0 until offset).fold(current) { period, _ -> period.previous() }
        }
    }
}
