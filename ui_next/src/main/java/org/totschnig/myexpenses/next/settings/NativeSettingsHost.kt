package org.totschnig.myexpenses.next.settings

import org.totschnig.myexpenses.activity.ProtectedFragmentActivity
import org.totschnig.myexpenses.viewmodel.data.Currency

/**
 * The screen the [NativeSettings] are shown in, what they read and change besides the
 * preferences. [NextSettings] is the one, the settings only know this part of it.
 */
abstract class NativeSettingsHost : ProtectedFragmentActivity() {
    /** The currencies the home currency is picked from */
    internal abstract val currencies: List<Currency>

    /** The home currency picked, until the user agrees to calculate amounts anew */
    internal abstract var homeCurrencyRequest: String?

    /** As the old screen does, a language that is not installed yet is downloaded first */
    internal abstract fun changeLanguage(language: String)
}
