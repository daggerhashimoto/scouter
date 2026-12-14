package trade.scouter.app.ui.home

import trade.scouter.app.R

/*
 * Shared walkthrough guides (flavor-specific Welcome and Accessibility scenes live in FlavorGuides.kt).
 * Every frame is a capture from a Seeker (Android 16, 1200 x 2670, dark), cut by
 * scripts/guide_frames.py: the status bar is cropped, so y here is the screen's y minus 110 unless
 * a screen says otherwise. Tap points and outlines come from the UI hierarchy of each capture.
 * Re-capture when Android's settings layout changes; the copy below names the real labels.
 */

/**
 * Display over other apps. The settings intent opens the full app list on Android 11 and later,
 * with Scouter below the fold, so the guide scrolls to it before the switch. Coming back takes two
 * swipes: the first returns to that list, where Scouter now reads "Allowed".
 */
internal val OverlayGuide: GuideScene by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(
                image = R.drawable.guide_ov_list,
                height = 2988,
                pinnedBar = R.drawable.guide_ov_bar,
                pinnedBarHeight = 168,
                pinnedBarFrom = 330,
                pinnedBarFull = 420,
            ),
            GuideScreen(R.drawable.guide_ov_off, height = 1900),
            GuideScreen(R.drawable.guide_ov_on, height = 1900),
            // The list as the guide left it (camera top 1588), collapsed bar included.
            GuideScreen(R.drawable.guide_ov_listed, height = 1400),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 0, step = 0, hold = 800),
            GuideBeat(screen = 0, top = 0, action = GuideAction.Scroll(to = 1588), step = 0, hold = 120),
            GuideBeat(
                screen = 0,
                top = 1588,
                action = GuideAction.Tap(820, 2574),
                step = 1,
                focus = GuideRect(30, 2470, 1170, 2678),
                hold = 80,
            ),
            GuideBeat(
                screen = 1,
                top = 0,
                // On the knob where it rests, off: the flip to the right end shows beside the fingertip.
                action = GuideAction.Tap(1043, 1118),
                step = 2,
                enter = GuideEnter.Push,
                focus = GuideRect(36, 1078, 1164, 1237),
                hold = 40,
            ),
            GuideBeat(screen = 2, top = 0, step = 2, focus = GuideRect(36, 1078, 1164, 1237), hold = 800),
            // The list, with Scouter now "Allowed", is held before the second swipe. No outline: here
            // an outline would say "tap this row".
            GuideBeat(screen = 3, top = 0, step = 3, enter = GuideEnter.Pop, hold = 250, landing = true),
            // The swipe starts between two rows, a row away from Scouter: on or beside Scouter's icon it
            // would read as a tap on that row.
            GuideBeat(screen = 3, top = 0, action = GuideAction.Back, step = 4, hold = 1400, landing = true, edgeY = 643),
        ),
        steps = listOf(
            "Scroll down to Scouter",
            "Tap Scouter",
            "Turn the switch on",
            "Go back to the list",
            "Go back again to Scouter",
        ),
        viewHeight = 1400,
        doneScreen = 2,
        doneTop = 0,
        doneLabel = "Display over other apps is on",
    )
}

/**
 * First try on an install Android 16 locks (Unlock.kt), Display over other apps: Scouter reads
 * "Disabled" in the list, its page has the switch greyed out, and trying the switch raises "App was
 * denied access". That refusal is what makes App info offer the unlock, so the guide ends back in
 * Scouter with the unlock next. Captures of the same screens as [OverlayGuide], taken while the lock
 * was on, so the coordinates are the same; the locked switch row is taller, its "Disabled" line
 * under the label. Closing the dialog leaves the page as it was, and the list is unchanged after it.
 */
internal val OverlayTryGuide: GuideScene by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(
                image = R.drawable.guide_ov_list_locked,
                height = 2988,
                pinnedBar = R.drawable.guide_ov_bar,
                pinnedBarHeight = 168,
                pinnedBarFrom = 330,
                pinnedBarFull = 420,
            ),
            GuideScreen(R.drawable.guide_ov_locked, height = 1900),
            GuideScreen(R.drawable.guide_rs_denied, height = 1400),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 0, step = 0, hold = 800),
            GuideBeat(screen = 0, top = 0, action = GuideAction.Scroll(to = 1588), step = 0, hold = 120),
            GuideBeat(
                screen = 0,
                top = 1588,
                action = GuideAction.Tap(820, 2574),
                step = 1,
                focus = GuideRect(30, 2470, 1170, 2678),
                hold = 80,
            ),
            GuideBeat(
                screen = 1,
                top = 0,
                // On the greyed knob, where a working switch would be pressed.
                action = GuideAction.Tap(1043, 1181),
                step = 2,
                enter = GuideEnter.Push,
                focus = GuideRect(36, 1076, 1164, 1288),
                hold = 40,
            ),
            GuideBeat(
                screen = 2,
                top = 0,
                step = 3,
                enter = GuideEnter.Replace,
                focus = GuideRect(890, 1040, 1090, 1154, corner = 57),
                hold = 1300,
            ),
            GuideBeat(
                screen = 2,
                top = 0,
                // Low on the button's right end, clear of most of its label.
                action = GuideAction.Tap(1062, 1134),
                step = 3,
                focus = GuideRect(890, 1040, 1090, 1154, corner = 57),
                hold = 40,
            ),
            // The page as it was, then two back gestures: to the list, and from it to Scouter.
            GuideBeat(screen = 1, top = 0, step = 4, enter = GuideEnter.Replace, hold = 250),
            GuideBeat(screen = 0, top = 1588, step = 4, enter = GuideEnter.Pop, hold = 250, landing = true),
            // A row away from Scouter, as in [OverlayGuide].
            GuideBeat(screen = 0, top = 1588, action = GuideAction.Back, step = 5, hold = 0, landing = true, edgeY = 643),
            GuideBeat(screen = 0, top = 1588, step = 6, hold = 2200),
        ),
        steps = listOf(
            "Scroll down to Scouter",
            "Tap Scouter",
            "Tap the switch",
            "Android blocks it. Tap Close",
            "Go back to the list",
            "Go back again to Scouter",
            "Next, unlock it in App info",
        ),
        viewHeight = 1400,
        plates = mapOf(5 to GuidePlate("Back in Scouter")),
    )
}

/** Step of [RestrictedGuide] whose press is a button of Scouter's own page, under the guide. */
internal const val RestrictedAppInfoStep = 1

/**
 * The unlock (Unlock.kt), for whichever switch Android blocked: after "App was denied access", Allow
 * restricted settings in App info unlocks every locked setting of the app. One step is a button of
 * Scouter's own page, right under the guide, so the guide does not picture it: it rests on its
 * plate, points down, and the page marks the real button ([pageSteps]). Android's identity check is
 * secure and cannot be captured, so a plate says what it asks; after it Android is still in App
 * info, and one back gesture returns to Scouter. The guide stops there: back in Scouter the page
 * returns to its normal steps, which show the switch. The dialog sits centered on its 1400 px scrim
 * (framed at top = 130 so its visible window matches 1140 px, y is screen y minus 654); the App info
 * screens carry a 60 px blank strip for the status bar (y is the screen's y minus 50).
 */
internal val RestrictedGuide: GuideScene by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(R.drawable.guide_rs_denied, height = 1400),
            GuideScreen(R.drawable.guide_rs_appinfo, height = 1270),
            GuideScreen(R.drawable.guide_rs_menu, height = 1270),
        ),
        beats = listOf(
            // The dialog the user is stuck on: long enough to recognise it.
            GuideBeat(screen = 0, top = 130, step = 0, focus = GuideRect(890, 1040, 1090, 1154, corner = 57), hold = 1500),
            GuideBeat(
                screen = 0,
                top = 130,
                // Low on the button's right end, clear of most of its label.
                action = GuideAction.Tap(1062, 1134),
                step = 0,
                focus = GuideRect(890, 1040, 1090, 1154, corner = 57),
                hold = 0,
                dismiss = true,
                landing = true,
            ),
            // Back in Scouter: the page marks its Open App info button and presses it.
            GuideBeat(screen = 0, top = 130, step = RestrictedAppInfoStep, hold = 1900),
            GuideBeat(
                screen = 1,
                top = 0,
                action = GuideAction.Tap(1116, 144),
                step = 2,
                enter = GuideEnter.Push,
                focus = GuideRect(1048, 76, 1184, 212, corner = 68),
                hold = 60,
            ),
            GuideBeat(
                screen = 2,
                top = 0,
                // Under the label, which fills the row.
                action = GuideAction.Tap(1100, 384),
                step = 3,
                focus = GuideRect(580, 236, 1180, 398, corner = 12),
                hold = 60,
                dismiss = true,
                landing = true,
            ),
            // Android's identity check, which cannot be captured.
            GuideBeat(screen = 2, top = 0, step = 4, hold = 2000),
            // After it Android is still in App info: one back gesture returns to Scouter.
            GuideBeat(screen = 1, top = 0, step = 5, enter = GuideEnter.Replace, hold = 200),
            GuideBeat(screen = 1, top = 0, action = GuideAction.Back, step = 5, hold = 0, landing = true),
            // Back in Scouter, where this page returns to its normal steps: the switch is the next thing.
            GuideBeat(screen = 1, top = 0, step = 6, hold = 2200),
        ),
        steps = listOf(
            "If you see this, tap Close",
            "In Scouter, tap Open App info",
            "Tap the three dots, top right",
            "Tap Allow restricted settings",
            "Confirm PIN or fingerprint",
            "Go back to Scouter",
            "Next, turn the switch on",
        ),
        // Ends between the icons and the labels of App info's button row, so no label is cut.
        viewHeight = 1140,
        pageSteps = setOf(RestrictedAppInfoStep),
        plates = mapOf(
            RestrictedAppInfoStep to GuidePlate("Back in Scouter", pointer = "Open App info"),
            4 to GuidePlate(
                "Android asks for your PIN or fingerprint",
                mark = GuidePlateMark.Lock,
                logo = false,
                note = "Android hides this screen from screenshots",
            ),
            5 to GuidePlate("Restricted settings are allowed", mark = GuidePlateMark.Check),
        ),
    )
}

/**
 * Notifications: Android's one-tap prompt, which lands back in Scouter, then the shade notification
 * that carries the Stop button.
 */
internal val NotificationsGuide: GuideScene by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(R.drawable.guide_nt_prompt, height = 1014),
            GuideScreen(R.drawable.guide_nt_shade, height = 1153),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 7, step = 0, focus = GuideRect(142, 496, 1058, 680, corner = 40), hold = 900),
            GuideBeat(
                screen = 0,
                top = 7,
                // In from the right, so the finger never crosses Don't allow.
                action = GuideAction.Tap(820, 588, fromX = 1150, fromY = 430),
                step = 0,
                focus = GuideRect(142, 496, 1058, 680, corner = 40),
                // Back in Scouter the result shows under the next instruction (the caption names what to do next).
                hold = 300,
                dismiss = true,
                landing = true,
            ),
            GuideBeat(
                screen = 1,
                top = 0,
                step = 1,
                enter = GuideEnter.Drop,
                focus = GuideRect(150, 765, 345, 880, corner = 30),
                hold = 2000,
            ),
        ),
        steps = listOf(
            "Tap Allow on Android's prompt",
            "Pull down to find the Stop button",
        ),
        viewHeight = 1000,
        doneScreen = 1,
        doneTop = 0,
        doneLabel = "Notifications are on",
    )
}
