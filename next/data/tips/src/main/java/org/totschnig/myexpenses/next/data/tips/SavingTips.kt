package org.totschnig.myexpenses.next.data.tips

import java.time.LocalDate
import org.totschnig.myexpenses.next.core.model.receipts.ReceiptFacts
import org.totschnig.myexpenses.next.core.model.receipts.ScannedItem
import org.totschnig.myexpenses.next.data.budgets.BudgetFacts
import org.totschnig.myexpenses.next.data.contracts.Contract
import org.totschnig.myexpenses.next.data.contracts.ContractFacts
import org.totschnig.myexpenses.next.data.contracts.ContractTransaction
import org.totschnig.myexpenses.next.data.tags.TagFacts

/**
 * All tips from what the features know, highest amount first
 */
fun savingTips(
    contracts: ContractFacts,
    tags: TagFacts,
    receipts: ReceiptFacts,
    today: LocalDate,
    budget: BudgetFacts? = null
) = savingTips(
    contracts.active,
    contracts.transactions,
    today,
    contracts.paymentIds,
    tags.excludedFromSpending,
    receipts.items,
    budget
)

/**
 * All tips, highest amount first
 *
 * @param contracts active, confirmed contracts that are not cancelled
 * @param transactions all transactions of the analysis
 * @param contractPayments ids of the payments of all contracts, suggestions included, see [spending]
 * @param receipts items of scanned receipts by transaction
 * @param budget the pots of the budget, null without
 */
fun savingTips(
    contracts: List<Contract>,
    transactions: List<ContractTransaction>,
    today: LocalDate,
    contractPayments: Set<Long> = emptySet(),
    excludedFromSpending: Set<Long> = emptySet(),
    receipts: Map<Long, List<ScannedItem>> = emptyMap(),
    budget: BudgetFacts? = null
): List<SavingTip> {
    val spending = spending(transactions, contractPayments, today, excludedFromSpending)
    val scanned = scannedPurchases(spending, receipts)
    return (
        listOfNotNull(
            priceIncreases(contracts, today),
            bankFees(transactions, today),
            longRunningContracts(contracts, today),
            frequentPayments(contracts),
            smallPurchases(spending, today),
            eatingOut(spending, today),
            supermarkets(spending, today),
            outliers(spending, today),
            depositNotReturned(scanned, today),
            drugstoreInSupermarkets(scanned, today),
            potsOverspent(budget)
        ) + duplicateContracts(contracts) + itemGroupsRising(scanned, today)
        )
        .sortedByDescending { it.yearlyAmount }
}
