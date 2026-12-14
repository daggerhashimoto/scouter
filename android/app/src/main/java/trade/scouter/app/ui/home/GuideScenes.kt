package trade.scouter.app.ui.home

import trade.scouter.app.R

/*
 * The walkthrough's guides. Every frame is a capture from a Seeker (Android 16, 1200 x 2670, dark),
 * cut by scripts/guide_frames.py: the status bar is cropped, so y here is the screen's y minus 110
 * unless a screen says otherwise. Tap points and outlines come from the UI hierarchy of each capture.
 * Re-capture when Android's settings layout changes; the copy below names the real labels.
 */

/**
 * Welcome: Scouter's own post open in the X app, with the real pill over it. The pill announces the
 * tickers it found, draws its label back and settles at the edge with their count, then opens the
 * token list, then one token. Taps land in the empty part of a control, never on its label.
 */
internal val WelcomeGuide = GuideScene(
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

/**
 * Welcome (Standard / non-scanner build): real clipboard flow on the same post with the quiet edge
 * pill. Select text and tap Copy, tap the quiet pill, pick from "3 tokens in your clipboard", then
 * inspect and trade.
 */
internal val WelcomeGuideClipboard = GuideScene(
    screens = listOf(
        GuideScreen(R.drawable.guide_wl_cb_select, height = 1130),
        GuideScreen(R.drawable.guide_wl_cb_pill, height = 1130),
        GuideScreen(R.drawable.guide_wl_cb_pick, height = 1130),
        GuideScreen(R.drawable.guide_wl_cb_card, height = 1130),
    ),
    beats = listOf(
        GuideBeat(screen = 0, top = 0, step = 0, focus = GuideRect(48, 228, 232, 371, corner = 70), hold = 1000),
        GuideBeat(
            screen = 0,
            top = 0,
            action = GuideAction.Tap(208, 305, fromX = 240, fromY = 580),
            step = 0,
            focus = GuideRect(48, 228, 232, 371, corner = 70),
            hold = 40,
        ),
        GuideBeat(
            screen = 1,
            top = 0,
            step = 1,
            enter = GuideEnter.Fade,
            focus = GuideRect(1130, 402, 1196, 566, corner = 32),
            hold = 900,
        ),
        GuideBeat(
            screen = 1,
            top = 0,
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
            action = GuideAction.Tap(765, 316, fromX = 790, fromY = 660),
            step = 2,
            focus = GuideRect(124, 226, 1076, 406, corner = 28),
            hold = 0,
        ),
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
        "Copy a ticker from any app",
        "Tap the Scouter pill at the edge",
        "Pick a token",
        "See price and checks, then trade",
    ),
    viewHeight = 1074,
)

/**
 * Display over other apps. The settings intent opens the full app list on Android 11 and later,
 * with Scouter below the fold, so the guide scrolls to it before the switch. Coming back takes two
 * swipes: the first returns to that list, where Scouter now reads "Allowed".
 */
internal val OverlayGuide = GuideScene(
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

/**
 * First try on an install Android 16 locks (Unlock.kt), Display over other apps: Scouter reads
 * "Disabled" in the list, its page has the switch greyed out, and trying the switch raises "App was
 * denied access". That refusal is what makes App info offer the unlock, so the guide ends back in
 * Scouter with the unlock next. Captures of the same screens as [OverlayGuide], taken while the lock
 * was on, so the coordinates are the same; the locked switch row is taller, its "Disabled" line
 * under the label. Closing the dialog leaves the page as it was, and the list is unchanged after it.
 */
internal val OverlayTryGuide = GuideScene(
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
        GuideScreen(R.drawable.guide_rs_denied, height = 1140),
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
            focus = GuideRect(890, 910, 1090, 1024, corner = 57),
            hold = 1300,
        ),
        GuideBeat(
            screen = 2,
            top = 0,
            // Low on the button's right end, clear of most of its label.
            action = GuideAction.Tap(1062, 1004),
            step = 3,
            focus = GuideRect(890, 910, 1090, 1024, corner = 57),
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

/**
 * Accessibility: the list, the service switch, and the full-control dialog Android raises. The dialog
 * is a full screen tall, so the window shows its top, then travels down it to Allow. Camera tops are
 * chosen so the window's lower edge falls between rows of text. Coming back takes two swipes: the
 * first returns to the list, where the scanner now reads "On".
 */
internal val ScannerGuide = GuideScene(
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

/**
 * First try on an install Android locks (Unlock.kt), Accessibility: the scanner row is greyed out,
 * "Controlled by Restricted Setting", and tapping it raises "App was denied access". That refusal
 * is what makes App info offer the unlock, so the guide ends back in Scouter with the unlock next.
 * The list is the same capture as [ScannerGuide]'s, taken while the lock was on.
 */
internal val ScannerTryGuide = GuideScene(
    screens = listOf(
        GuideScreen(R.drawable.guide_ax_locked, height = 1590),
        GuideScreen(R.drawable.guide_rs_denied, height = 1140),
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
            top = 0,
            step = 1,
            enter = GuideEnter.Replace,
            focus = GuideRect(890, 910, 1090, 1024, corner = 57),
            hold = 1300,
        ),
        GuideBeat(
            screen = 1,
            top = 0,
            action = GuideAction.Tap(1062, 1004),
            step = 1,
            focus = GuideRect(890, 910, 1090, 1024, corner = 57),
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

/** Step of [RestrictedGuide] whose press is a button of Scouter's own page, under the guide. */
internal const val RestrictedAppInfoStep = 1

/**
 * The unlock (Unlock.kt), for whichever switch Android blocked: after "App was denied access", Allow
 * restricted settings in App info unlocks every locked setting of the app. One step is a button of
 * Scouter's own page, right under the guide, so the guide does not picture it: it rests on its
 * plate, points down, and the page marks the real button ([pageSteps]). Android's identity check is
 * secure and cannot be captured, so a plate says what it asks; after it Android is still in App
 * info, and one back gesture returns to Scouter. The guide stops there: back in Scouter the page
 * returns to its normal steps, which show the switch. The dialog sits alone on its scrim colour
 * (y is the screen's y minus 784); the App info screens carry a 60 px blank strip for the status
 * bar (y is the screen's y minus 50).
 */
internal val RestrictedGuide = GuideScene(
    screens = listOf(
        GuideScreen(R.drawable.guide_rs_denied, height = 1140),
        GuideScreen(R.drawable.guide_rs_appinfo, height = 1270),
        GuideScreen(R.drawable.guide_rs_menu, height = 1270),
    ),
    beats = listOf(
        // The dialog the user is stuck on: long enough to recognise it.
        GuideBeat(screen = 0, top = 0, step = 0, focus = GuideRect(890, 910, 1090, 1024, corner = 57), hold = 1500),
        GuideBeat(
            screen = 0,
            top = 0,
            // Low on the button's right end, clear of most of its label.
            action = GuideAction.Tap(1062, 1004),
            step = 0,
            focus = GuideRect(890, 910, 1090, 1024, corner = 57),
            hold = 0,
            dismiss = true,
            landing = true,
        ),
        // Back in Scouter: the page marks its Open App info button and presses it.
        GuideBeat(screen = 0, top = 0, step = RestrictedAppInfoStep, hold = 1900),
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

/**
 * Notifications: Android's one-tap prompt, which lands back in Scouter, then the shade notification
 * that carries the Stop button.
 */
internal val NotificationsGuide = GuideScene(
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
