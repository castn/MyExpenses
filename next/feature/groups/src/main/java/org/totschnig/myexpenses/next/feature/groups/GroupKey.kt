package org.totschnig.myexpenses.next.feature.groups

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The pages of the groups, the list at the bottom of the back stack */
@Serializable
sealed interface GroupKey : NavKey {
    @Serializable
    data object List : GroupKey

    /** A group with its expenses, who owes whom and its settlement */
    @Serializable
    data class Detail(val groupId: String) : GroupKey

    /** The form of a new group, or of the group with [groupId] */
    @Serializable
    data class Form(val groupId: String? = null) : GroupKey

    /** The form of an expense of the group */
    @Serializable
    data class Expense(val groupId: String) : GroupKey

    /** Settling the group */
    @Serializable
    data class Settle(val groupId: String) : GroupKey
}

/**
 * Where the groups start, besides their list
 *
 * @param groupId the group shown from the start
 * @param transactionId with [groupId]: the form of an expense the user paid with this transaction
 * @param label with [transactionId]: what the expense was for, e.g. the payee
 * @param newName the form of a new group with this name, e.g. of a trip
 * @param newTagId with [newName]: the tag of the new group
 */
@Serializable
data class GroupStart(
    val groupId: String? = null,
    val transactionId: Long? = null,
    val label: String = "",
    val newName: String? = null,
    val newTagId: Long? = null
)
