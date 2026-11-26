package org.totschnig.myexpenses.next.data.categories

import org.totschnig.myexpenses.next.core.model.ledger.Ledger
import org.totschnig.myexpenses.next.core.model.ledger.LedgerTransaction
import org.totschnig.myexpenses.next.core.model.ledger.isCashWithdrawal

/**
 * A transaction as input for [CategorySuggester]: with a category to learn from, or without to get a
 * suggestion. Splits and transfers are left out before.
 */
data class CategoryInput(
    val id: Long,
    val amount: Long,
    val payeeId: Long? = null,
    val payeeName: String? = null,
    val comment: String? = null,
    val categoryId: Long? = null,
    /** See [org.totschnig.myexpenses.next.core.model.ledger.isCashWithdrawal] */
    val isCashWithdrawal: Boolean = false
)

/**
 * The transactions of [ledger] that can have a category: no transfers, no splits, and none whose
 * changes the database rejects
 */
fun categoryInputs(ledger: Ledger) = ledger.transactions
    .filter { it.transferAccountId == null && !it.isSplit && !it.isSealed }
    .map { it.categoryInput() }

/** The transaction as input for [CategorySuggester], e.g. to look at its counterpart */
fun LedgerTransaction.categoryInput() =
    CategoryInput(id, amount, payeeId, payeeName, comment, categoryId, isCashWithdrawal)
