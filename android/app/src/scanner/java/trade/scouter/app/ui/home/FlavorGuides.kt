package trade.scouter.app.ui.home

import trade.scouter.app.R

/**
 * Scanner-flavor guide scenes. Isolated to the `scanner` source set so the `store` (Standard) APK
 * never bundles Accessibility or scanner-welcome WebP captures.
 */

/**
 * Welcome: Scouter's own post open in the X app, with the real pill over it. The pill announces the
 * tickers it found, draws its label back and settles at the edge with their count, then opens the
 * token list, then one token. Taps land in the empty part of a control, never on its label.
 */
internal val WelcomeGuideScene: GuideScene by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(R.drawable.guide_wl_post, height = 1130),
            GuideScreen(R.drawable.guide_wl_pill, height = 1130),
            GuideScreen(R.drawable.guide_wl_pick, height = 1130),
            GuideScreen(R.drawable.guide_wl_card, height = 1130),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 0, step = 0, focus = GuideRect(12, 516, 664, 590, corner = 18), hold = 1700),
            GuideBeat(
                screen = 1,
                top = 0,
                step = 1,
                enter = GuideEnter.Retract,
                // The label, from its round left end to the pill it belongs to.
                from = GuideRect(700, 396, 1136, 572, corner = 62),
                focus = GuideRect(1130, 402, 1196, 566, corner = 32),
                hold = 1500,
            ),
            GuideBeat(
                screen = 1,
                top = 0,
                // A little left of the handle's middle, so the whole fingertip is inside the window.
                action = GuideAction.Tap(1150, 484),
                step = 1,
                focus = GuideRect(1130, 402, 1196, 566, corner = 32),
                hold = 0,
            ),
            GuideBeat(
                screen = 2,
                top = 0,
                step = 2,
                enter = GuideEnter.Reveal,
                focus = GuideRect(124, 226, 1076, 406, corner = 28),
                hold = 1200,
            ),
            GuideBeat(
                screen = 2,
                top = 0,
                // Up the empty column between the names and the prices.
                action = GuideAction.Tap(765, 316, fromX = 790, fromY = 660),
                step = 2,
                focus = GuideRect(124, 226, 1076, 406, corner = 28),
                hold = 0,
            ),
            // Only the panel differs between the two captures: the list leaves it, then the card fills it,
            // and the post behind stays still. The part is the taller of the two panels.
            GuideBeat(
                screen = 3,
                top = 0,
                step = 3,
                enter = GuideEnter.Replace,
                from = GuideRect(86, 20, 1114, 1046, corner = 74),
                hold = 2000,
            ),
        ),
        steps = listOf(
            "The pill spots tickers in a post",
            "Tap the Scouter pill at the edge",
            "Pick a token",
            "See price and checks, then trade",
        ),
        // Ends just below the token card.
        viewHeight = 1074,
    )
}

/**
 * Accessibility: the list, the service switch, and the full-control dialog Android raises. The dialog
 * is a full screen tall, so the window shows its top, then travels down it to Allow. Camera tops are
 * chosen so the window's lower edge falls between rows of text. Coming back takes two swipes: the
 * first returns to the list, where the scanner now reads "On".
 */
internal val ScannerGuideScene: GuideScene? by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(R.drawable.guide_ax_list, height = 1590),
            GuideScreen(R.drawable.guide_ax_off, height = 1160),
            GuideScreen(R.drawable.guide_ax_dialog, height = 2180),
            GuideScreen(R.drawable.guide_ax_on, height = 1160),
            // The list as the guide left it (camera top 330).
            GuideScreen(R.drawable.guide_ax_listed, height = 900),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 330, step = 0, focus = GuideRect(30, 991, 1170, 1189), hold = 900),
            GuideBeat(
                screen = 0,
                top = 330,
                // Mid-row: the far right would read as a switch.
                action = GuideAction.Tap(880, 1090),
                step = 0,
                focus = GuideRect(30, 991, 1170, 1189),
                hold = 80,
            ),
            GuideBeat(
                screen = 1,
                top = 150,
                // On the knob where it rests, off. The right end would read as a switch that is already on.
                action = GuideAction.Tap(983, 824),
                step = 1,
                enter = GuideEnter.Push,
                focus = GuideRect(60, 700, 1162, 949, corner = 124),
                hold = 40,
            ),
            GuideBeat(screen = 2, top = 345, step = 2, enter = GuideEnter.Replace, hold = 1000),
            GuideBeat(
                screen = 2,
                top = 1250,
                // In from the right, so the fingertip does not pass over Deny.
                action = GuideAction.Tap(800, 1681, fromX = 1130, fromY = 1500),
                step = 2,
                focus = GuideRect(78, 1599, 1122, 1764, corner = 6),
                hold = 40,
            ),
            // The dialog closes and the service page is back, its switch now on.
            GuideBeat(screen = 3, top = 150, step = 3, enter = GuideEnter.Replace, hold = 700),
            // The list, with the scanner now "On", is held before the second swipe. No outline: here
            // an outline would say "tap this row".
            // The swipe starts in the gap under the title: at thumb height it would sit on the switch row.
            GuideBeat(screen = 4, top = 0, step = 3, enter = GuideEnter.Pop, hold = 250, landing = true, edgeY = 490),
            GuideBeat(screen = 4, top = 0, action = GuideAction.Back, step = 4, hold = 1400, landing = true),
        ),
        steps = listOf(
            "Tap Scouter token scanner",
            "Turn the switch on",
            "Tap Allow to confirm",
            "Go back to the list",
            "Go back again to Scouter",
        ),
        viewHeight = 900,
        doneScreen = 3,
        doneTop = 150,
        doneLabel = "Scouter token scanner is on",
    )
}

/**
 * First try on an install Android locks (Unlock.kt), Accessibility: the scanner row is greyed out,
 * "Controlled by Restricted Setting", and tapping it raises "App was denied access". That refusal
 * is what makes App info offer the unlock, so the guide ends back in Scouter with the unlock next.
 * The list is the same capture as [ScannerGuideScene]'s, taken while the lock was on.
 */
internal val ScannerTryGuideScene: GuideScene? by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(R.drawable.guide_ax_locked, height = 1590),
            GuideScreen(R.drawable.guide_rs_denied, height = 1400),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 330, step = 0, focus = GuideRect(30, 991, 1170, 1189), hold = 900),
            GuideBeat(
                screen = 0,
                top = 330,
                action = GuideAction.Tap(880, 1090),
                step = 0,
                focus = GuideRect(30, 991, 1170, 1189),
                hold = 80,
            ),
            GuideBeat(
                screen = 1,
                top = 130,
                step = 1,
                enter = GuideEnter.Replace,
                focus = GuideRect(890, 1040, 1090, 1154, corner = 57),
                hold = 1300,
            ),
            GuideBeat(
                screen = 1,
                top = 130,
                action = GuideAction.Tap(1062, 1134),
                step = 1,
                focus = GuideRect(890, 1040, 1090, 1154, corner = 57),
                hold = 40,
            ),
            // Closing it leaves the list as it was; one back gesture returns to Scouter.
            GuideBeat(screen = 0, top = 330, step = 2, enter = GuideEnter.Replace, hold = 250),
            GuideBeat(screen = 0, top = 330, action = GuideAction.Back, step = 2, hold = 0, landing = true, edgeY = 600),
            GuideBeat(screen = 0, top = 330, step = 3, hold = 2200),
        ),
        steps = listOf(
            "Tap Scouter token scanner",
            "Android blocks it. Tap Close",
            "Go back to Scouter",
            "Next, unlock it in App info",
        ),
        viewHeight = 1140,
        plates = mapOf(2 to GuidePlate("Back in Scouter")),
    )
}
