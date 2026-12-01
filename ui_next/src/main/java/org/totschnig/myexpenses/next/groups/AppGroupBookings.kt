package org.totschnig.myexpenses.next.groups

import org.totschnig.myexpenses.next.data.categories.CategoryWriting
import org.totschnig.myexpenses.next.data.groups.GroupBookings
import org.totschnig.myexpenses.next.data.tags.TagDatabase
import org.totschnig.myexpenses.next.data.tags.addTag

/** The category and tag of the payments of a settlement, through the writing of categories and tags */
class AppGroupBookings(private val categories: CategoryWriting, private val tags: TagDatabase) :
    GroupBookings {
    override suspend fun setMissingCategory(transactionIds: List<Long>, categoryId: Long) =
        categories.setMissingCategory(transactionIds, categoryId)

    override fun addTag(transactionIds: List<Long>, tagId: Long) =
        tags.addTag(transactionIds, tagId)
}
