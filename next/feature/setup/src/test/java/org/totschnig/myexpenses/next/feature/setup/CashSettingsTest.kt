package org.totschnig.myexpenses.next.feature.setup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.totschnig.myexpenses.next.core.model.ledger.CurrencyInfo
import org.totschnig.myexpenses.next.data.setup.CashChoice

class CashSettingsTest {

    private val currency = CurrencyInfo.Preview

    private fun settings(
        choice: CashChoice,
        toAccount: Boolean,
        balanceText: String = "",
        categoryId: Long? = null
    ) = CashSettings(choice, null, true, toAccount, balanceText, categoryId, null)

    @Test
    fun appliesOnlyAChangeWithWhatItNeeds() {
        val spending = CashChoice.Spending(30)
        // Unchanged: nothing to apply
        assertFalse(settings(spending, toAccount = false, categoryId = 30).canApply(currency))
        // Another category
        assertTrue(settings(spending, toAccount = false, categoryId = 31).canApply(currency))
        // To a cash account: only with what it holds
        assertFalse(settings(spending, toAccount = true).canApply(currency))
        assertTrue(settings(spending, toAccount = true, balanceText = "50").canApply(currency))
        // From the cash account: only with a category
        val account = CashChoice.Account(42)
        assertFalse(settings(account, toAccount = true).canApply(currency))
        assertFalse(settings(account, toAccount = false).canApply(currency))
        assertTrue(settings(account, toAccount = false, categoryId = 30).canApply(currency))
    }
}
