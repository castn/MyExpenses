package org.totschnig.myexpenses.next.settings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.next.NextFeatures
import org.totschnig.myexpenses.preference.PrefKey
import org.w3c.dom.Element

/** Checks the catalog against the preference screens of the main module */
class SettingsCatalogTest {

    private class XmlSetting(
        val file: String,
        val key: String,
        val widget: String,
        // What the descriptions in code have to match, see descriptionsMatchTheOldScreens
        val described: String
    )

    private val catalog = SettingsCatalog(NextFeatures.insightSettings)

    private val xmlDir = File("../myExpenses/src/main/res/xml")

    private val settings: List<XmlSetting> = xmlDir.listFiles { file ->
        file.name.startsWith("preference")
    }!!
        .flatMap { file ->
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val elements = document.getElementsByTagName("*")
            (0 until elements.length).map { elements.item(it) as Element }
                .filter { element ->
                    element.hasAttribute(KEY) && !element.hasAttribute(FRAGMENT) &&
                        element.widget !in STRUCTURE
                }
                .map {
                    XmlSetting(
                        file.nameWithoutExtension,
                        it.getAttribute(KEY),
                        it.widget,
                        it.described
                    )
                }
        }

    private val Element.widget get() = tagName.substringAfterLast('.')

    private val Element.described: String
        get() {
            val intent = (0 until childNodes.length).map { childNodes.item(it) }
                .any { (it as? Element)?.tagName == "intent" }
            val options = hasAttribute("android:entries") && hasAttribute("android:entryValues")
            val default = getAttribute("android:defaultValue")
                .takeUnless { it.startsWith("@array/") }
            return listOf(
                options,
                !default.isNullOrEmpty(),
                getAttribute("android:dependency"),
                getAttribute("android:max"),
                intent
            ).joinToString()
        }

    private val stringNames = R.string::class.java.fields.associate { it.getInt(null) to it.name }
    private val xmlNames = R.xml::class.java.fields.associate { it.getInt(null) to it.name }

    /** The key as written in the preference screens, e.g. `@string/pref_ui_theme_key` */
    private val PrefKey.token: String
        get() {
            val resId = PrefKey::class.java.getDeclaredField("resId").apply {
                isAccessible = true
            }.getInt(this)
            return if (resId == 0) {
                PrefKey::class.java.getDeclaredField("keyName").apply { isAccessible = true }
                    .get(this) as String
            } else {
                "@string/" + stringNames.getValue(resId)
            }
        }

    private val SettingKey.token: String?
        get() = when (this) {
            is SettingKey.Pref -> prefKey.token
            is SettingKey.Plain -> key
            is SettingKey.Next -> null
        }

    private val LegacyScreen.files: Set<String>
        get() = if (xml == 0) {
            emptySet()
        } else {
            setOfNotNull(
                xmlNames.getValue(xml),
                // included by both screens
                "preferences_include_share".takeIf {
                    this == LegacyScreen.IO ||
                        this == LegacyScreen.BACKUP_RESTORE
                }
            )
        }

    @Test
    fun everySettingOfTheOldScreensIsInTheCatalogOrOmitted() {
        assertTrue("found ${settings.size} settings", settings.size > 100)
        val known = catalog.entries.mapNotNull { it.key.token } +
            SettingsCatalog.omitted.keys.map { it.token }
        val missing = settings.map { "${it.file}: ${it.key}" }.filter {
            it.substringAfter(": ") !in
                known
        }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun everySettingIsInTheCatalogOnce() {
        val twice = catalog.entries.groupBy { it.key }.filterValues { it.size > 1 }.keys
        assertEquals(emptySet<SettingKey>(), twice)
        val omittedButListed = catalog.entries.map { it.key }
            .filter { it is SettingKey.Pref && it.prefKey in SettingsCatalog.omitted }
        assertEquals(emptyList<SettingKey>(), omittedButListed)
    }

    @Test
    fun entriesOpenTheOldScreenThatHoldsThem() {
        val wrong = catalog.entries.filter { it.legacy != null }.filterNot { entry ->
            val legacy = entry.legacy!!
            entry.key == legacy.header ||
                settings.any { it.key == entry.key.token && it.file in legacy.files }
        }
        assertEquals(emptyList<SettingEntry>(), wrong)
    }

    @Test
    fun kindsMatchTheWidgetsOfTheOldScreens() {
        val widgets = settings.groupBy({ it.key }, { it.widget })
        val wrong = catalog.entries.filter { entry ->
            val token = entry.key.token ?: return@filter false
            widgets[token]?.any { entry.kind !in (KINDS[it] ?: error("unknown widget $it")) }
                ?: false
        }
        assertEquals(emptyList<SettingEntry>(), wrong)
    }

    @Test
    fun headersOfTheOldScreensExist() {
        val headers = Regex("""android:key="([^"]+)"""")
            .findAll(xmlDir.resolve("preference_headers.xml").readText()).map {
                it.groupValues[1]
            }.toSet()
        LegacyScreen.entries.forEach { screen ->
            screen.header?.token?.let { assertTrue("${screen.name}: $it", it in headers) }
        }
    }

    @Test
    fun everyEntryOfAnOldScreenIsDescribed() {
        val described = catalog.entries.filter { it.legacy != null }.map { it.key }.toSet()
        assertEquals(described, settingDescriptions.keys)
    }

    /** As long as the old screens exist, they store the same settings with the same defaults */
    @Test
    fun descriptionsMatchTheOldScreens() {
        val wrong = catalog.entries.filter { it.legacy != null }.mapNotNull { entry ->
            val xml = settings.firstOrNull {
                it.key == entry.key.token && it.file in entry.legacy!!.files
            } ?: return@mapNotNull null
            val description = settingDescriptions.getValue(entry.key)
            val inCode = listOf(
                description.options != null,
                description.defaultValue != null,
                description.dependency?.token ?: "",
                description.max?.toString() ?: "",
                description.intent != null
            ).joinToString()
            "${entry.key}: $inCode, xml: ${xml.described}".takeIf { inCode != xml.described }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun everyEntryHasATitle() {
        val untitled = catalog.entries.filter { entry ->
            entry.key !is SettingKey.Next &&
                (entry.key as? SettingKey.Pref)?.prefKey.let {
                    it !in SettingSpecs.titleOverrides && it !in SettingTexts.titles
                } &&
                settingDescriptions[entry.key]?.title == null &&
                // a header of the list of all screens, e.g. premium
                entry.key != entry.legacy?.header
        }
        assertEquals(emptyList<SettingEntry>(), untitled)
    }

    @Test
    fun nativeSettingsCanBeShownNatively() {
        val byKey = catalog.entries.associateBy { (it.key as? SettingKey.Pref)?.prefKey }
        val wrong = NativeSettings.all.filter { (prefKey, native) ->
            val entry = byKey[prefKey] ?: return@filter true
            when (entry.kind) {
                SettingKind.CHOICE, SettingKind.MULTI_CHOICE ->
                    native.options == null &&
                        settingDescriptions[entry.key]?.options == null

                SettingKind.SWITCH, SettingKind.TEXT, SettingKind.NUMBER, SettingKind.SLIDER,
                SettingKind.TIME, SettingKind.INFO, SettingKind.PASSWORD -> false

                else -> true
            } ||
                (
                    native.storage == Storage.DATA_STORE &&
                        entry.kind !in setOf(SettingKind.SWITCH, SettingKind.CHOICE)
                    )
        }.keys
        assertEquals(emptySet<PrefKey>(), wrong)
    }

    @Test
    fun everyGroupHasEntries() {
        SettingsGroup.entries.forEach { assertTrue(it.name, catalog.of(it).isNotEmpty()) }
    }

    @Test
    fun textsInEverydayWordsAreForEntriesOfTheCatalog() {
        val keys = catalog.entries.mapNotNull {
            (it.key as? SettingKey.Pref)?.prefKey
        }.toSet()
        val explained = SettingTexts.titles.keys + SettingTexts.explanations.keys
        assertEquals(emptySet<PrefKey>(), explained - keys)
    }

    @Test
    fun groupsWithSectionsHaveOneForEveryEntry() {
        val withSections = SettingsSection.entries.map { it.group }.toSet()
        val wrong = catalog.entries.filter { entry ->
            if (entry.group in withSections) {
                entry.section?.group != entry.group
            } else {
                entry.section != null
            }
        }.map { it.key }
        assertEquals(emptyList<SettingKey>(), wrong)
    }

    @Test
    fun everySectionHasEntriesInOneBlock() {
        SettingsSection.entries.forEach { assertTrue(it.name, catalog.of(it).isNotEmpty()) }
        SettingsGroup.entries.forEach { group ->
            // in the order of the enum and each in one block, as the page shows them
            val blocks = catalog.of(group).mapNotNull { it.section }
                .fold(
                    emptyList<SettingsSection>()
                ) { blocks, section ->
                    if (blocks.lastOrNull() == section) {
                        blocks
                    } else {
                        blocks + section
                    }
                }
            assertEquals(group.name, blocks.sorted(), blocks)
            assertEquals(group.name, blocks.distinct(), blocks)
        }
    }

    companion object {
        private const val KEY = "android:key"
        private const val FRAGMENT = "android:fragment"

        /** Widgets that group or describe settings instead of holding one */
        private val STRUCTURE = setOf("PreferenceCategory", "PreferenceScreen", "HeaderPreference")

        private val KINDS: Map<String, Set<SettingKind>> = mapOf(
            "SwitchPreferenceCompat" to setOf(SettingKind.SWITCH),
            "ListPreference" to setOf(SettingKind.CHOICE),
            "MultiSelectListPreference" to setOf(SettingKind.MULTI_CHOICE),
            // Some are picked from options instead, e.g. kinds of files instead of MIME types
            "EditTextPreference" to
                setOf(SettingKind.TEXT, SettingKind.CHOICE, SettingKind.MULTI_CHOICE),
            "LongSummaryEditTextPreference" to setOf(SettingKind.TEXT),
            "EditNumberPreference" to setOf(SettingKind.NUMBER, SettingKind.CHOICE),
            "SeekBarPreference" to setOf(SettingKind.SLIDER, SettingKind.CHOICE),
            "FloatSeekBarPreference" to setOf(SettingKind.SLIDER),
            "TimePreference" to setOf(SettingKind.TIME),
            "SimplePasswordPreference" to setOf(SettingKind.PASSWORD),
            "LegacyPasswordPreference" to setOf(SettingKind.PASSWORD),
            "Preference" to setOf(SettingKind.ACTION, SettingKind.INFO),
            "SafePreference" to setOf(SettingKind.ACTION),
            "PopupMenuPreference" to setOf(SettingKind.ACTION),
            "AccountPreference" to setOf(SettingKind.ACTION),
            "FontSizeDialogPreference" to setOf(SettingKind.SLIDER),
            "NumberFormatPreference" to setOf(SettingKind.CHOICE),
            "DateFormatPreference" to setOf(SettingKind.CHOICE)
        )
    }
}
