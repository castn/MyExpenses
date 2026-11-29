package org.totschnig.myexpenses.next.data.tips

import kotlin.math.absoluteValue
import org.totschnig.myexpenses.next.data.contracts.ContractTransaction

/**
 * What a bank charges for, in the order the fees are shown
 */
enum class BankFeeKind { ACCOUNT, CARD, FOREIGN, ATM, OVERDRAFT, OTHER }

/**
 * @param transactions debits of this kind, oldest first
 */
data class BankFeeGroup(val kind: BankFeeKind, val transactions: List<ContractTransaction>) {
    /** Absolute, in minor units of the home currency */
    val amount: Long get() = transactions.sumOf { it.amount.absoluteValue }
}
