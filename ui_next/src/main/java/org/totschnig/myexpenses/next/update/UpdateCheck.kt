package org.totschnig.myexpenses.next.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

/*
 * Update check of the builds published on GitHub: on the start of the app it asks GitHub for the
 * releases and offers a newer one with a snackbar, see MainActivity.
 *
 * Only builds with the distribution GITHUB check, a build for Google Play (DISTRIBUTION "PLAY")
 * does not. To remove it for good, delete this package and its lines in MainActivity and the strings
 * next_update_*.
 *
 * Exception to data-consent: the request sends nothing of the user, it only reads the public list
 * of releases, which GitHub sees with the address of the device.
 */

/** The releases of the app, newest first; prereleases count too, since all 0.x versions are ones */
private const val RELEASES_URL =
    "https://api.github.com/repos/castn/MyExpenses/releases?per_page=10"

/** A release newer than the installed version, [url] is its page with the APK */
data class Release(val version: String, val url: String)

/** Checks once for a newer release, failures (offline, rate limit of GitHub) are ignored */
class UpdateCheckViewModel(
    private val fetchReleases: () -> List<Release> = ::fetchGithubReleases,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _newRelease = MutableStateFlow<Release?>(null)
    val newRelease: StateFlow<Release?> = _newRelease.asStateFlow()

    private var checked = false

    fun check(installedVersionCode: Int) {
        if (checked) return
        checked = true
        viewModelScope.launch {
            val releases = withContext(io) { runCatching(fetchReleases).getOrDefault(emptyList()) }
            _newRelease.value = newerRelease(releases, installedVersionCode)
        }
    }

    /** The hint was shown or dismissed */
    fun consumed() {
        _newRelease.value = null
    }
}

/** The newest of [releases] if it is newer than [installedVersionCode], tags that are no version are skipped */
internal fun newerRelease(releases: List<Release>, installedVersionCode: Int): Release? = releases
    .mapNotNull { release -> versionCodeOf(release.version)?.let { it to release } }
    .maxByOrNull { it.first }
    ?.takeIf { it.first > installedVersionCode }
    ?.second

/**
 * The versionCode of a versionName major.minor.patch[-alpha|beta|rc.n], computed like
 * versionCodeOf in the root build.gradle, so that it compares with BuildConfig.VERSION_CODE.
 */
internal fun versionCodeOf(name: String): Int? {
    val match = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta|rc)\.(\d+))?$""").matchEntire(name)
        ?: return null
    val (major, minor, patch, label, number) = match.destructured
    val prerelease = when (label) {
        "" -> 99
        "alpha" -> 0
        "beta" -> 30
        else -> 60
    } + (number.toIntOrNull() ?: 0)
    // two digits each for major, minor, patch and the prerelease
    return listOf(major.toInt(), minor.toInt(), patch.toInt(), prerelease)
        .fold(0) { code, part -> code * VERSION_PART_RANGE + part }
}

private const val VERSION_PART_RANGE = 100

private const val TIMEOUT_MILLIS = 10_000

private fun fetchGithubReleases(): List<Release> {
    val connection = URL(RELEASES_URL).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        val json = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        (0 until json.length()).map { json.getJSONObject(it) }
            .filterNot { it.optBoolean("draft") }
            .map { Release(it.getString("tag_name").removePrefix("v"), it.getString("html_url")) }
    } finally {
        connection.disconnect()
    }
}
