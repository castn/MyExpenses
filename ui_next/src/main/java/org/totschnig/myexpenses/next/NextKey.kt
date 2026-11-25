package org.totschnig.myexpenses.next

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * The pages of the new design, the overview with the accounts at the bottom of the back stack; each area adds the keys
 * of its pages here
 */
@Serializable
sealed interface NextKey : NavKey {
    @Serializable
    data object Overview : NextKey

    /** @param openContract signature of a contract shown from the start */
    @Serializable
    data class Contracts(val openContract: String? = null) : NextKey

    @Serializable
    data object SavingTips : NextKey

    @Serializable
    data object Analysis : NextKey

    /**
     * @param openPot id of a pot shown from the start, e.g. tapped in the overview
     * @param addPot whether to start with adding a pot
     */
    @Serializable
    data class Budget(val openPot: String? = null, val addPot: Boolean = false) : NextKey

    /** The breakdown behind the balance card */
    @Serializable
    data object Balance : NextKey

    /** @param openDebt id of a debt shown from the start */
    @Serializable
    data class Debts(val openDebt: Long? = null) : NextKey

    /** The guided setup after the first start, opened from its card on the overview */
    @Serializable
    data object Setup : NextKey
}
