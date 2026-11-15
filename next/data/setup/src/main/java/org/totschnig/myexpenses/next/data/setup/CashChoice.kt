package org.totschnig.myexpenses.next.data.setup

/** How the user keeps cash, decided in the cash step and changed in the settings */
sealed interface CashChoice {
    /** Not decided: withdrawals get no category by themselves */
    data object Open : CashChoice

    /** Withdrawals count as spending with [categoryId], by a rule for cash */
    data class Spending(val categoryId: Long) : CashChoice

    /** Withdrawals go to the account [accountId], the cash account of the user in the app */
    data class Account(val accountId: Long) : CashChoice
}
