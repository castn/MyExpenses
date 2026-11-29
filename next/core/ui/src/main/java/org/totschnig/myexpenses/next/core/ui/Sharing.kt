package org.totschnig.myexpenses.next.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import timber.log.Timber

/** Offers [text] to the apps that take text, e.g. a messenger, with [subject] as title */
fun Context.shareText(subject: String, text: String) {
    try {
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, text)
                },
                subject
            )
        )
    } catch (e: ActivityNotFoundException) {
        Timber.w(e)
    }
}
