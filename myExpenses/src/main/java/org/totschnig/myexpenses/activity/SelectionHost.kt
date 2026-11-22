package org.totschnig.myexpenses.activity

import org.totschnig.myexpenses.viewmodel.MyExpensesViewModel
import org.totschnig.myexpenses.viewmodel.data.BaseAccount

/**
 * The screen whose selected transactions [TagHandler] and [RemapHandler] change: the selection is
 * [MyExpensesViewModel.selectionState] of [viewModel]
 */
interface SelectionHost {
    val activity: ProtectedFragmentActivity
    val viewModel: MyExpensesViewModel

    /** The account shown, an aggregate account for several */
    val currentAccount: BaseAccount?

    /** Whether [itemIds] may be changed, otherwise tells why not */
    suspend fun checkSealed(itemIds: List<Long>): Boolean

    /** Ends the selection after an action on it */
    fun finishActionMode()
}
