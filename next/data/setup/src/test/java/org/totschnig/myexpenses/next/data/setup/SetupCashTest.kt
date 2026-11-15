package org.totschnig.myexpenses.next.data.setup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.totschnig.myexpenses.next.core.model.ledger.Ledger
import org.totschnig.myexpenses.next.core.model.ledger.LedgerTransaction
import org.totschnig.myexpenses.next.core.model.ledger.OwnAccounts

class SetupCashTest {

    private val today = LocalDate.of(2026, 11, 15)
    private var nextId = 1L

    private fun withdrawal(amount: Long, date: LocalDate, categoryId: Long? = null) =
        LedgerTransaction(
            nextId++,
            date,
            -amount,
            accountId = 1,
            payeeId = 1,
            payeeName = "Sparkasse",
            categoryId = categoryId,
            methodLabel = "BARGELDAUSZAHLUNG"
        )

    private fun ledger(vararg transactions: LedgerTransaction) =
        Ledger(transactions.toList(), OwnAccounts(emptySet(), emptyMap()))

    @Test
    fun countsTheMonthsUpToToday() {
        // 300 in September, nothing since: three months up to November
        val september = withdrawal(300, LocalDate.of(2026, 9, 3)).copy(comment = "Geldautomat")
        val cash = setupCash(ledger(september), today)!!
        val withdrawal = SetupTransaction(1, LocalDate.of(2026, 9, 3), 300, "Geldautomat")
        assertEquals(SetupCash(300, listOf(1), withdrawal.date, 100, listOf(withdrawal)), cash)
    }

    @Test
    fun countsWithdrawalsWithACategoryTooForTheMonth() {
        val ledger = ledger(
            withdrawal(200, LocalDate.of(2026, 10, 1), categoryId = 5),
            withdrawal(100, LocalDate.of(2026, 11, 2))
        )
        val cash = setupCash(ledger, today)!!
        // Only the one without category is to decide on
        assertEquals(100L, cash.amount)
        assertEquals(listOf(2L), cash.transactionIds)
        // 300 over October and November
        assertEquals(LocalDate.of(2026, 10, 1), cash.since)
        assertEquals(150L, cash.perMonth)
    }

    @Test
    fun looksAtTheLastTwelveMonths() {
        val ledger = ledger(
            withdrawal(5000, LocalDate.of(2025, 11, 30)),
            withdrawal(1200, LocalDate.of(2025, 12, 1))
        )
        val cash = setupCash(ledger, today)!!
        assertEquals(6200L, cash.amount)
        // December to November, without the one from a year ago
        assertEquals(LocalDate.of(2025, 12, 1), cash.since)
        assertEquals(100L, cash.perMonth)
    }

    @Test
    fun countsOlderOnesWhenThereAreNoneInTheLastTwelveMonths() {
        val cash = setupCash(ledger(withdrawal(2400, LocalDate.of(2024, 11, 10))), today)!!
        assertEquals(LocalDate.of(2024, 11, 10), cash.since)
        // November 2024 to November 2026
        assertEquals(96L, cash.perMonth)
    }

    @Test
    fun isNullWithoutWithdrawalsToDecideOn() {
        assertNull(setupCash(ledger(), today))
        val decided = ledger(withdrawal(100, today, categoryId = 5))
        assertNull(setupCash(decided, today))
    }
}
