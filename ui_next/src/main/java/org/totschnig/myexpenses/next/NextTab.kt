package org.totschnig.myexpenses.next

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Menu
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import org.totschnig.myexpenses.next.core.common.R

/**
 * A tab of the bar at the bottom or the rail at the start, which shows the page of [key]. The
 * overview and the menu are always there, the areas bring theirs, see [NextFeature.tab]. Icons are
 * placeholders.
 */
class NextTab(val icon: ImageVector, @param:StringRes val labelRes: Int, val key: NextKey?) {
    /** Whether [page] belongs to this tab, e.g. a contract opened from a saving tip to the contracts */
    fun selects(page: NavKey) = key != null && key::class == page::class

    companion object {
        val Overview =
            NextTab(Icons.Default.DashboardCustomize, R.string.next_tab_overview, NextKey.Overview)

        /** Opens the menu, has no page */
        val Menu = NextTab(Icons.Default.Menu, R.string.next_tab_menu, null)
    }
}
