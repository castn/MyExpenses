package org.totschnig.myexpenses.next.data.setup

import java.time.LocalDate

/** How the overview offers the setup */
enum class SetupOffer {
    /** Not at all: closed, nothing to decide, or put away for now */
    HIDDEN,

    /** A small card above the rest of the overview, after the setup was opened once */
    COMPACT,

    /** The card that takes the overview over, until the setup was opened once */
    FULL
}

/**
 * How the overview offers the setup with [decisions] open in steps not done yet
 *
 * @param dismissedThisStart the card was put away since the app started
 */
fun SetupProgress.offer(decisions: Int, today: LocalDate, dismissedThisStart: Boolean): SetupOffer {
    val hasNews = decisions > reminder.decisionsWhenDismissed
    val isPaused = dismissedThisStart || reminder.hiddenUntil?.let { today.isBefore(it) } == true
    return when {
        closed || decisions == 0 -> SetupOffer.HIDDEN
        !reminder.opened -> SetupOffer.FULL
        isPaused && !hasNews -> SetupOffer.HIDDEN
        else -> SetupOffer.COMPACT
    }
}
