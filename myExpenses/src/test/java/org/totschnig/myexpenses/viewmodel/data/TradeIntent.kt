package org.totschnig.myexpenses.viewmodel.data

import java.math.BigDecimal
import java.time.LocalDateTime
import org.totschnig.myexpenses.model.CurrencyUnit
import org.totschnig.myexpenses.model.Money

// What the removed trade form passed to TradeSaver, kept for the tests of existing trades

enum class FundingSource {
    PORTFOLIO, // Uses the portfolio's cash balance
    EXTERNAL,  // Not tracked in the app (no balance impact)
    ACCOUNT    // Transfer from a specific bank/cash account
}

data class TradeIntent(
    // The Asset being acquired or disposed of (e.g., AAPL, BTC)
    val targetAsset: CurrencyUnit,
    val type: TradeType,
    val date: LocalDateTime,
    val quantity: Money,
    val price: BigDecimal,
    val principal: Money,
    val fundingSource: FundingSource = FundingSource.PORTFOLIO,
    val peerAccountId: Long?,
    val additionalCosts: List<CostLeg> = emptyList(),
    val comment: String = "",
    val linkedTransactionId: Long? = null,
    //edit of existing trade
    val tradeId: Long? = null,
) {
    constructor(
        targetAsset: CurrencyUnit,
        type: TradeType,
        date: LocalDateTime,
        quantity: Money,
        price: BigDecimal,
        principal: Money,
        fundingSource: FundingSource = FundingSource.PORTFOLIO,
        peerAccountId: Long?,
        fee: Money,
        comment: String = "",
        linkedTransactionId: Long? = null,
        tradeId: Long? = null,
    ) : this(
        targetAsset = targetAsset,
        type = type,
        date = date,
        quantity = quantity,
        price = price,
        principal = principal,
        fundingSource = fundingSource,
        peerAccountId = peerAccountId,
        additionalCosts = if (fee.amountMinor != 0L) listOf(CostLeg(fee)) else emptyList(),
        comment = comment,
        linkedTransactionId = linkedTransactionId,
        tradeId = tradeId
    )

    init {
        if (type is TradeType.CashMovement) {
            require(fundingSource != FundingSource.PORTFOLIO)
        }
    }

    val fee: Money
        get() = additionalCosts.fold(Money(principal.currencyUnit, 0L)) { acc, leg -> acc + leg.amount }
}
