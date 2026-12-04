package com.example.zenith.domain.onboarding

/** The controls the guided tour points at. Each is tagged on screen with `Modifier.tourTarget`. */
enum class TourTarget { START, SUBJECTS, FIRST_SUBJECT, NAV_ANALYTICS, NAV_LEADERBOARD, HISTORY, SHARE_CARD }

/** The tab a step has to be on. */
enum class TourScreen { HOME, PROFILE }

data class TourStep(val target: TourTarget, val screen: TourScreen)

/**
 * The first-run guided tour: which controls it shows, in which order, and when it may start
 * by itself. The tour never changes data; it only highlights real controls.
 */
object TourFlow {

    val steps: List<TourStep> = listOf(
        TourStep(TourTarget.START, TourScreen.HOME),
        TourStep(TourTarget.SUBJECTS, TourScreen.HOME),
        TourStep(TourTarget.FIRST_SUBJECT, TourScreen.HOME),
        TourStep(TourTarget.NAV_ANALYTICS, TourScreen.HOME),
        TourStep(TourTarget.NAV_LEADERBOARD, TourScreen.HOME),
        TourStep(TourTarget.HISTORY, TourScreen.PROFILE),
        TourStep(TourTarget.SHARE_CARD, TourScreen.PROFILE)
    )

    /** The step after [index], or null when the tour is over. */
    fun next(index: Int): Int? = (index + 1).takeIf { it <= steps.lastIndex }

    /**
     * The tour starts by itself only on a new install (pending), once signed in, after the goal
     * sheet and any cloud restore are out of the way, and never over a dialog or Focus mode.
     */
    fun shouldAutoStart(
        pending: Boolean?,
        signedIn: Boolean,
        goalChosen: Boolean?,
        restoreSettled: Boolean,
        unlockOpen: Boolean,
        focusOpen: Boolean,
        onHome: Boolean
    ): Boolean = pending == true && signedIn && goalChosen == true && restoreSettled &&
        !unlockOpen && !focusOpen && onHome
}
