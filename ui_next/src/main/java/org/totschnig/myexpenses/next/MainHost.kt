package org.totschnig.myexpenses.next

import android.content.Intent
import androidx.compose.runtime.State
import org.totschnig.myexpenses.viewmodel.SumInfo
import org.totschnig.myexpenses.viewmodel.data.BaseAccount

/**
 * What the commands of the main screen ([TransactionCommands], [AccountCommands]) need from
 * [MainActivity] beyond the activity itself, so they do not depend on it.
 */
interface MainHost {
    /** The account shown, an aggregate account for several */
    val currentAccount: BaseAccount?

    val accountCount: Int

    /** The sums of the account shown, e.g. whether it has transactions */
    val sumInfo: State<SumInfo>

    /** The screen for a new expense or income in the account shown */
    suspend fun createRowIntent(isIncome: Boolean): Intent?
}
