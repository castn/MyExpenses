package org.totschnig.myexpenses.next.settings

import android.content.Context
import android.content.Intent
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.core.net.toUri
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.preference.PrefKey

/** A text of a setting, read when it is shown, so that it follows the language of the app */
internal typealias SettingText = Context.() -> String

/**
 * What a setting of the [SettingsCatalog] shows, as the old preference screens describe it in
 * their XML, which is no longer read
 *
 * @param title the title, or else the summary of the old screen
 * @param summary below the title, if there is a title
 * @param summaryOn / [summaryOff] instead of [summary] for a switch that is on or off
 * @param options value to label of a list
 * @param defaultValue as text, e.g. "true" or "80"
 * @param dependency the switch that turns this setting on and off, [dependencyDefault] its default
 * @param max of a slider
 * @param intent started when the setting is tapped
 */
internal class SettingDescription(
    val title: SettingText? = null,
    val summary: SettingText? = null,
    val summaryOn: SettingText? = null,
    val summaryOff: SettingText? = null,
    val options: (Context.() -> List<Pair<String, String>>)? = null,
    val defaultValue: SettingText? = null,
    val dependency: PrefKey? = null,
    val dependencyDefault: Boolean = false,
    val max: Int? = null,
    val intent: (Context.() -> Intent)? = null
)

private fun res(@StringRes id: Int): SettingText = { getString(id) }

/** A text the old screens do not translate either */
private fun literal(text: String): SettingText = { text }

private fun options(
    @ArrayRes values: Int,
    @ArrayRes entries: Int
): Context.() -> List<Pair<String, String>> = {
    resources.getTextArray(values).map { it.toString() }
        .zip(resources.getTextArray(entries).map { it.toString() })
}

private fun intent(
    action: String? = null,
    data: SettingText? = null,
    targetPackage: SettingText? = null,
    targetClass: String? = null
): Context.() -> Intent = {
    Intent(action).apply {
        data?.let { setData(it().toUri()) }
        if (targetPackage != null && targetClass != null) {
            setClassName(targetPackage(), targetClass)
        }
    }
}

/** The descriptions of the settings of the catalog that come from the old screens */
internal val settingDescriptions: Map<SettingKey, SettingDescription> = buildMap {
    put(
        SettingKey.Pref(PrefKey.UI_THEME),
        SettingDescription(
            title = res(R.string.pref_ui_theme_title),
            options = options(R.array.pref_ui_theme_values, R.array.pref_ui_theme_entries),
            defaultValue = res(R.string.pref_ui_theme_default)
        )
    )
    put(
        SettingKey.Pref(PrefKey.UI_FONT_SIZE),
        SettingDescription(
            title = res(R.string.title_font_size),
            defaultValue = literal("0")
        )
    )
    put(
        SettingKey.Pref(PrefKey.UI_LANGUAGE),
        SettingDescription(
            title = res(R.string.pref_ui_language_title),
            defaultValue = literal("default")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CONTENT_BASED_COLORS),
        SettingDescription(
            title = res(R.string.pref_content_based_colors_title),
            summary = res(R.string.pref_content_based_colors_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CUSTOM_DECIMAL_FORMAT),
        SettingDescription(
            title = res(R.string.pref_custom_decimal_format_title),
            summary = res(R.string.pref_custom_decimal_format_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.CUSTOM_DATE_FORMAT),
        SettingDescription(
            title = res(R.string.date_format),
            summary = res(R.string.pref_custom_decimal_format_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.UI_START_SCREEN),
        SettingDescription(
            title = res(R.string.pref_ui_start_screen_title),
            options = options(
                R.array.pref_start_screen_values,
                R.array.pref_start_screen_entries
            ),
            defaultValue = literal("Accounts")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CUSTOMIZE_MENU_V2),
        SettingDescription(
            title = res(R.string.menu),
            summary = res(R.string.customize)
        )
    )
    put(
        SettingKey.Pref(PrefKey.UI_ITEM_RENDERER_LEGACY),
        SettingDescription(
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.UI_ITEM_RENDERER_ORIGINAL_AMOUNT),
        SettingDescription(
            title = res(R.string.menu_original_amount),
            defaultValue = literal("false"),
            dependency = PrefKey.UI_ITEM_RENDERER_LEGACY,
            dependencyDefault = false
        )
    )
    put(
        SettingKey.Pref(PrefKey.TRANSACTION_AMOUNT_COLOR_SOURCE),
        SettingDescription(
            title = res(R.string.pref_transaction_amount_color_source_title),
            defaultValue = literal("TYPE")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CRITERION_FUTURE),
        SettingDescription(
            title = res(R.string.pref_criterion_futur_title),
            options = options(
                R.array.pref_criterion_future_values,
                R.array.pref_criterion_future_entries
            ),
            defaultValue = literal("EndOfDay")
        )
    )
    put(
        SettingKey.Pref(PrefKey.GROUP_WEEK_STARTS),
        SettingDescription(
            title = res(R.string.preferences_week_start_day_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.GROUP_MONTH_STARTS),
        SettingDescription(
            title = res(R.string.preferences_month_start_date_title),
            defaultValue = literal("1")
        )
    )
    put(
        SettingKey.Pref(PrefKey.DEFAULT_ACTION),
        SettingDescription(
            title = res(R.string.default_action),
            options = options(
                R.array.pref_default_action_values,
                R.array.pref_default_action_entries
            ),
            defaultValue = literal("LastVisited")
        )
    )
    put(
        SettingKey.Pref(PrefKey.SHORTCUT_CREATE_TRANSACTION),
        SettingDescription(
            title = res(R.string.menu_create_transaction),
            summary = res(R.string.pref_shortcut_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.DEFAULT_TRANSFER_CATEGORY),
        SettingDescription(
            title = res(R.string.default_transfer_category)
        )
    )
    put(
        SettingKey.Pref(PrefKey.TRANSACTION_WITH_TIME),
        SettingDescription(
            title = res(R.string.pref_transaction_time_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.TRANSACTION_WITH_VALUE_DATE),
        SettingDescription(
            title = res(R.string.pref_value_date_summary),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CAMERA_APP),
        SettingDescription(
            title = res(R.string.default_camera_app_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.CAMERA_CHOOSER),
        SettingDescription(
            // The title is in SettingTexts, the one of the old screen comes from the image cropper
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.ATTACHMENT_MIME_TYPES),
        SettingDescription(
            title = res(R.string.pref_attachment_mime_types_title),
            defaultValue = res(R.string.default_attachment_mime_types)
        )
    )
    put(
        SettingKey.Pref(PrefKey.OPTIMIZE_PICTURE),
        SettingDescription(
            title = res(R.string.optimize_image_file_size),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.OPTIMIZE_PICTURE_MAX_SIZE),
        SettingDescription(
            title = res(R.string.maximum_size),
            defaultValue = literal("1000"),
            dependency = PrefKey.OPTIMIZE_PICTURE,
            dependencyDefault = true
        )
    )
    put(
        SettingKey.Pref(PrefKey.OPTIMIZE_PICTURE_FORMAT),
        SettingDescription(
            title = res(R.string.file_format),
            options = options(
                R.array.pref_attach_picture_format_entries,
                R.array.pref_attach_picture_format_entries
            ),
            defaultValue = literal("WEBP"),
            dependency = PrefKey.OPTIMIZE_PICTURE,
            dependencyDefault = true
        )
    )
    put(
        SettingKey.Pref(PrefKey.OPTIMIZE_PICTURE_QUALITY),
        SettingDescription(
            title = res(R.string.quality),
            summary = res(R.string.image_optimize_quality_summary),
            defaultValue = literal("80"),
            dependency = PrefKey.OPTIMIZE_PICTURE,
            dependencyDefault = true,
            max = 100
        )
    )
    put(
        SettingKey.Pref(PrefKey.COPY_ATTACHMENT),
        SettingDescription(
            title = res(R.string.pref_copy_attachments_title),
            summaryOn = res(R.string.pref_copy_attachments_summary_on),
            summaryOff = res(R.string.pref_copy_attachments_summary_off),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.OCR_ENGINE),
        SettingDescription(
            title = res(R.string.pref_ocr_engine_title),
            options = options(R.array.ocr_engine_values, R.array.ocr_engine_entries)
        )
    )
    put(
        SettingKey.Pref(PrefKey.TESSERACT_LANGUAGE),
        SettingDescription(
            title = res(R.string.pref_tesseract_language_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.MLKIT_SCRIPT),
        SettingDescription(
            title = res(R.string.pref_mlkit_script_title)
        )
    )
    put(
        SettingKey.Plain("manage_categories"),
        SettingDescription(
            title = res(R.string.pref_manage_categories_title),
            summary = res(R.string.pref_manage_categories_summary),
            intent = intent(
                action = "MANAGE",
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.ManageCategories"
            )
        )
    )
    put(
        SettingKey.Plain("manage_tags"),
        SettingDescription(
            title = res(R.string.tags),
            summary = res(R.string.pref_manage_tags_summary),
            intent = intent(
                action = "MANAGE",
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.ManageTags"
            )
        )
    )
    put(
        SettingKey.Plain("manage_methods"),
        SettingDescription(
            title = res(R.string.pref_manage_methods_title),
            summary = res(R.string.pref_manage_methods_summary),
            intent = intent(
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.ManageMethods"
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.MANAGE_STALE_IMAGES),
        SettingDescription(
            title = res(R.string.pref_manage_stale_images_title),
            summary = res(R.string.pref_manage_stale_images_summary),
            intent = intent(
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.ManageStaleImages"
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.UNMAPPED_TRANSACTION_AS_TRANSFER),
        SettingDescription(
            title = res(R.string.pref_unmapped_transaction_as_transfer_title),
            summaryOn = res(R.string.pref_unmapped_transaction_as_transfer_summary_on),
            summaryOff = res(R.string.pref_unmapped_transaction_as_transfer_summary_off),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.MANAGE_CURRENCIES),
        SettingDescription(
            intent = intent(
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.ManageCurrencies"
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.HOME_CURRENCY),
        SettingDescription(
            title = res(R.string.pref_home_currency_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.EXCHANGE_RATE_PROVIDER),
        SettingDescription(
            title = res(R.string.pref_exchange_rate_provider_title),
            summary = res(R.string.pref_exchange_rate_provider_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.OPEN_EXCHANGE_RATES_APP_ID),
        SettingDescription(
            title = literal("OpenExchangeRates App ID")
        )
    )
    put(
        SettingKey.Pref(PrefKey.COIN_API_API_KEY),
        SettingDescription(
            title = literal("CoinApi API Key")
        )
    )
    put(
        SettingKey.Pref(PrefKey.EQUIVALENT_AMOUNTS_AUTOMATIC_UPDATE),
        SettingDescription(
            title = res(R.string.pref_equivalent_amounts_automatic_update_title),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Plain("dynamic_exchange_rates_default"),
        SettingDescription(
            title = res(R.string.dynamic_exchange_rate),
            options = options(
                R.array.pref_dynamic_exchange_rates_default_values,
                R.array.pref_dynamic_exchange_rates_default_entries
            ),
            defaultValue = literal("PER_ACCOUNT")
        )
    )
    put(
        SettingKey.Pref(PrefKey.MANAGE_SYNC_BACKENDS),
        SettingDescription(
            title = res(R.string.pref_manage_sync_backends_title),
            intent = intent(
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.ManageSyncBackends"
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.SYNC_FREQUCENCY),
        SettingDescription(
            title = res(R.string.frequency),
            defaultValue = literal("12"),
            max = 99
        )
    )
    put(
        SettingKey.Pref(PrefKey.SYNC_WIFI_ONLY),
        SettingDescription(
            title = res(R.string.pref_sync_wifi_only_summary),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.SYNC_CHANGES_IMMEDIATELY),
        SettingDescription(
            title = res(R.string.pref_sync_changes_immediately_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.SYNC_NOTIFICATION),
        SettingDescription(
            title = res(R.string.pref_sync_notification_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.SYNC_NOW_ALL),
        SettingDescription(
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.BANKING_FINTS),
        SettingDescription(
            title = literal("Multibanking")
        )
    )
    put(
        SettingKey.Pref(PrefKey.BACKUP),
        SettingDescription(
            title = res(R.string.menu_backup),
            summary = res(R.string.pref_backup_summary),
            intent = intent(
                action = "BACKUP",
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.BackupRestoreActivity"
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.RESTORE),
        SettingDescription(
            title = res(R.string.pref_restore_title),
            summary = res(R.string.pref_restore_summary),
            intent = intent(
                action = "RESTORE",
                targetPackage = res(R.string.application_id),
                targetClass = "org.totschnig.myexpenses.activity.BackupRestoreActivity"
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.BACKUP_FILE_PREFIX),
        SettingDescription(
            title = res(R.string.pref_backup_file_prefix_title),
            defaultValue = literal("myexpenses-backup")
        )
    )
    put(
        SettingKey.Pref(PrefKey.EXPORT_PASSWORD),
        SettingDescription(
            title = res(R.string.pref_security_export_passphrase_title),
            summary = res(R.string.pref_security_export_passphrase_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.AUTO_BACKUP),
        SettingDescription(
            title = res(R.string.pref_auto_backup_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.AUTO_BACKUP_TIME),
        SettingDescription(
            title = res(R.string.pref_auto_backup_time_title),
            dependency = PrefKey.AUTO_BACKUP,
            dependencyDefault = false
        )
    )
    put(
        SettingKey.Pref(PrefKey.AUTO_BACKUP_CLOUD),
        SettingDescription(
            title = res(R.string.cloud_storage)
        )
    )
    put(
        SettingKey.Pref(PrefKey.AUTO_BACKUP_CLOUD_SETUP),
        SettingDescription(
            title = res(R.string.cloud_storage),
            summary = res(R.string.pref_backup_cloud_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.AUTO_BACKUP_UNENCRYPTED_INFO),
        SettingDescription(
            title = res(R.string.warning_unencrypted_backup)
        )
    )
    put(
        SettingKey.Pref(PrefKey.PURGE_BACKUP),
        SettingDescription(
            title = res(R.string.dialog_title_purge_backups)
        )
    )
    put(
        SettingKey.Pref(PrefKey.PURGE_BACKUP_KEEP),
        SettingDescription(
            title = res(R.string.pref_purge_backup_keep_title),
            defaultValue = literal("5"),
            max = 100
        )
    )
    put(
        SettingKey.Pref(PrefKey.PURGE_BACKUP_REQUIRE_CONFIRMATION),
        SettingDescription(
            title = res(R.string.pref_purge_backup_require_confirmation_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.PERFORM_SHARE),
        SettingDescription(
            title = res(R.string.pref_perform_share_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.SHARE_TARGET),
        SettingDescription(
            title = res(R.string.pref_share_target_title),
            dependency = PrefKey.PERFORM_SHARE,
            dependencyDefault = false
        )
    )
    put(
        SettingKey.Pref(PrefKey.IMPORT_CSV),
        SettingDescription()
    )
    put(
        SettingKey.Pref(PrefKey.CSV_EXPORT_SPLIT_CATEGORIES),
        SettingDescription(
            title = res(R.string.pref_csv_export_split_categories_summary),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR),
        SettingDescription(
            title = res(R.string.pref_csv_export_category_separator_summary),
            defaultValue = literal(" > "),
            dependency = PrefKey.CSV_EXPORT_SPLIT_CATEGORIES,
            dependencyDefault = false
        )
    )
    put(
        SettingKey.Pref(PrefKey.CSV_EXPORT_SPLIT_AMOUNT),
        SettingDescription(
            title = res(R.string.pref_csv_export_split_amount_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CSV_EXPORT_SPLIT_DATE_TIME),
        SettingDescription(
            title = res(R.string.pref_csv_export_split_date_time_summary),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CSV_EXPORT_ORIGINAL_EQUIVALENT_AMOUNTS),
        SettingDescription(
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.APP_DIR),
        SettingDescription(
            title = res(R.string.pref_app_dir_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.MANAGE_APP_DIR_FILES),
        SettingDescription(
            title = res(R.string.files_label)
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_DEVICE_LOCK_SCREEN),
        SettingDescription(
            title = res(R.string.pref_protection_device_lock_screen_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_LEGACY),
        SettingDescription(
            title = res(R.string.pref_protection_password_title)
        )
    )
    put(
        SettingKey.Pref(PrefKey.SECURITY_QUESTION),
        SettingDescription(
            title = res(R.string.pref_security_question_title),
            summary = res(R.string.pref_security_question_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_DELAY_SECONDS),
        SettingDescription(
            title = res(R.string.pref_protection_delay_seconds_title),
            summary = res(R.string.pref_protection_delay_seconds_summary),
            defaultValue = literal("15"),
            max = 300
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_ALLOW_SCREENSHOT),
        SettingDescription(
            title = res(R.string.screenshot),
            summaryOn = res(R.string.enabled),
            summaryOff = res(R.string.disabled),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_ENABLE_ACCOUNT_WIDGET),
        SettingDescription(
            title = res(R.string.widget_title_accounts),
            summaryOn = res(R.string.enabled),
            summaryOff = res(R.string.disabled),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_ENABLE_TEMPLATE_WIDGET),
        SettingDescription(
            title = res(R.string.widget_title_templates),
            summaryOn = res(R.string.enabled),
            summaryOff = res(R.string.disabled),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_ENABLE_BUDGET_WIDGET),
        SettingDescription(
            title = res(R.string.widget_title_budget),
            summaryOn = res(R.string.enabled),
            summaryOff = res(R.string.disabled),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.PROTECTION_ENABLE_DATA_ENTRY_FROM_WIDGET),
        SettingDescription(
            title = res(R.string.pref_protection_enable_data_entry_from_widget_title),
            summaryOn = res(R.string.pref_protection_enable_data_entry_from_widget_summary_on),
            summaryOff = res(
                R.string.pref_protection_enable_data_entry_from_widget_summary_off
            ),
            defaultValue = literal("false")
        )
    )
    put(
        SettingKey.Pref(PrefKey.UI_HOME_SCREEN_SHORTCUTS_SHOW_NEW_BALANCE),
        SettingDescription(
            title = res(R.string.pref_ui_home_screen_shortcuts_show_new_balance_title),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.ENCRYPT_DATABASE_INFO),
        SettingDescription()
    )
    put(
        SettingKey.Pref(PrefKey.TRACKING),
        SettingDescription(
            title = res(R.string.pref_tracking_title),
            summary = res(R.string.pref_tracking_summary),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CRASHREPORT_ENABLED),
        SettingDescription(
            title = res(R.string.pref_enable_acra),
            defaultValue = literal("true")
        )
    )
    put(
        SettingKey.Pref(PrefKey.CRASHREPORT_USEREMAIL),
        SettingDescription(
            title = res(R.string.pref_acra_user_email),
            summary = res(R.string.pref_acra_user_email_summary),
            dependency = PrefKey.CRASHREPORT_ENABLED,
            dependencyDefault = true
        )
    )
    put(
        SettingKey.Pref(PrefKey.WEBDAV_TIMEOUT),
        SettingDescription(
            title = res(R.string.pref_webdav_timeout_title),
            defaultValue = literal("10"),
            max = 60
        )
    )
    put(
        SettingKey.Pref(PrefKey.WEBDAV_ALLOW_UNVERIFIED_HOST),
        SettingDescription(
            title = literal(
                "Allow communication with https even when certificate is issued to different " +
                    "host. WARNING: this is insecure, only use on private network and at your " +
                    "own risk. This setting is taken into account when you setup a WebDAV " +
                    "backend. Changing it does not affect existing backends."
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.FEATURE_UNINSTALL_FEATURES),
        SettingDescription(
            title = res(R.string.pref_category_title_features)
        )
    )
    put(
        SettingKey.Pref(PrefKey.FEATURE_UNINSTALL_LANGUAGES),
        SettingDescription(
            title = res(R.string.languages)
        )
    )
    put(
        SettingKey.Pref(PrefKey.DEBUG_LOGGING),
        SettingDescription(
            title = res(R.string.pref_debug_logging_summary)
        )
    )
    put(
        SettingKey.Pref(PrefKey.DEBUG_LOG_SHARE),
        SettingDescription(
            title = res(R.string.pref_debug_logging_share_summary),
            dependency = PrefKey.DEBUG_LOGGING,
            dependencyDefault = false
        )
    )
    put(
        SettingKey.Pref(PrefKey.DEBUG_ADS),
        SettingDescription(
            title = literal("Ads")
        )
    )
    put(
        SettingKey.Pref(PrefKey.DB_SAFE_MODE),
        SettingDescription(
            title = literal("Database Safe Mode (prevents integer overflow)")
        )
    )
    put(
        SettingKey.Pref(PrefKey.DEBUG_REPAIR_987),
        SettingDescription(
            title = literal("https://github.com/mtotschnig/MyExpenses/issues/987")
        )
    )
    put(
        SettingKey.Plain("visit_website"),
        SettingDescription(
            title = res(R.string.pref_visit_website_title),
            summary = res(R.string.pref_visit_website_summary),
            intent = intent(action = "android.intent.action.VIEW", data = res(R.string.website))
        )
    )
    put(
        SettingKey.Pref(PrefKey.NEWS),
        SettingDescription(
            intent = intent(
                action = "android.intent.action.VIEW",
                data = literal("https://mastodon.social/@myexpenses")
            )
        )
    )
    put(
        SettingKey.Pref(PrefKey.SEND_FEEDBACK),
        SettingDescription(
            title = res(R.string.contact_us),
            summary = res(R.string.support_email)
        )
    )
    put(
        SettingKey.Pref(PrefKey.RATE),
        SettingDescription(
            title = res(R.string.help_button_rate)
        )
    )
    put(
        SettingKey.Pref(PrefKey.TELL_A_FRIEND),
        SettingDescription(
            title = res(R.string.menu_share)
        )
    )
    put(
        SettingKey.Pref(PrefKey.MORE_INFO_DIALOG),
        SettingDescription(
            title = res(R.string.pref_more_info_dialog_title)
        )
    )
}
