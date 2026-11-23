package org.totschnig.myexpenses.next.settings

import android.content.Context
import android.content.Intent
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.fragment.preferences.PreferenceUiFragment.Companion.compactItemRendererTitle
import org.totschnig.myexpenses.model.CommodityType
import org.totschnig.myexpenses.preference.PrefHandler
import org.totschnig.myexpenses.preference.PrefKey

/**
 * A setting as [settingDescriptions] describe it, with its texts read
 *
 * @param title the title, unless the old screen sets the title in code, see
 * [SettingSpecs.titleOverrides]
 * @param summary below the title, if there is a title
 * @param summaryOn / [summaryOff] instead of [summary] for a switch that is on or off
 * @param options value to label of a list
 * @param defaultValue as text, e.g. "true" or "80"
 * @param dependency key of the switch that turns this setting on and off, [dependencyDefault] its
 * default
 * @param intent started when the setting is tapped
 */
data class SettingSpec(
    val title: String?,
    val summary: String?,
    val summaryOn: String? = null,
    val summaryOff: String? = null,
    val options: List<Pair<String, String>>?,
    val defaultValue: String?,
    val dependency: String?,
    val dependencyDefault: Boolean = false,
    val max: Int?,
    val intent: Intent? = null
)

/** The settings of the [SettingsCatalog] as [settingDescriptions] describe them */
class SettingSpecs(private val context: Context, private val prefHandler: PrefHandler) {

    fun spec(entry: SettingEntry): SettingSpec? = settingDescriptions[entry.key]?.let {
        with(context) {
            SettingSpec(
                title = it.title?.invoke(this),
                summary = it.summary?.invoke(this),
                summaryOn = it.summaryOn?.invoke(this),
                summaryOff = it.summaryOff?.invoke(this),
                options = it.options?.invoke(this),
                defaultValue = it.defaultValue?.invoke(this),
                dependency = it.dependency?.let(prefHandler::getKey),
                dependencyDefault = it.dependencyDefault,
                max = it.max,
                intent = it.intent?.invoke(this)
            )
        }
    }

    fun title(entry: SettingEntry): String = when (val key = entry.key) {
        is SettingKey.Pref -> SettingTexts.titles[key.prefKey]?.let(context::getString)
            ?: titleOverrides[key.prefKey]?.invoke(context)
            ?: settingDescriptions[key]?.title?.invoke(context)

        is SettingKey.Plain -> settingDescriptions[key]?.title?.invoke(context)

        is SettingKey.Next -> context.getString(key.setting.title)
    } ?: entry.key.toString()

    companion object {
        /** Titles the old screens set in code */
        val titleOverrides: Map<PrefKey, (Context) -> String> = mapOf(
            PrefKey.NEWS to { "${it.getString(R.string.pref_news_title)} (Mastodon)" },
            // Upstream sets its title only at runtime, after reading the database
            PrefKey.ENCRYPT_DATABASE_INFO to { it.getString(R.string.database_is_encrypted) },
            PrefKey.MANAGE_CURRENCIES to { CommodityType.title(it.resources) },
            PrefKey.IMPORT_CSV to { it.getString(R.string.pref_import_title, "CSV") },
            PrefKey.CSV_EXPORT_ORIGINAL_EQUIVALENT_AMOUNTS to {
                it.getString(R.string.menu_original_amount) + " / " +
                    it.getString(R.string.menu_equivalent_amount)
            },
            PrefKey.SYNC_NOW_ALL to {
                it.getString(
                    R.string.pref_sync_now_all_summary,
                    it.getString(R.string.menu_sync_now)
                )
            },
            PrefKey.UI_ITEM_RENDERER_LEGACY to { it.compactItemRendererTitle() },
            PrefKey.OPTIMIZE_PICTURE_MAX_SIZE to {
                it.getString(R.string.maximum_size) + " (" + it.getString(R.string.pixels) + ")"
            }
        )
    }
}
