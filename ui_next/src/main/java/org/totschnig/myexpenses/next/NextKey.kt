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

    /**
     * The groups of shared expenses
     *
     * @param groupId a group shown from the start
     * @param transactionId with [groupId]: the form of an expense paid with this transaction
     * @param label with [transactionId]: what the expense was for
     * @param newName the form of a new group with this name, e.g. of a trip
     * @param newTagId with [newName]: the tag of the new group
     */
    @Serializable
    data class Groups(
        val groupId: String? = null,
        val transactionId: Long? = null,
        val label: String = "",
        val newName: String? = null,
        val newTagId: Long? = null
    ) : NextKey

    /** The guided setup after the first start, opened from its card on the overview */
    @Serializable
    data object Setup : NextKey
}
