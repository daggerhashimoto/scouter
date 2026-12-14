package trade.scouter.app.ui.home

import trade.scouter.app.R

/**
 * Standard (`store`) flavor guide scenes. Keeps Accessibility and scanner-welcome WebPs completely
 * out of the Standard APK.
 */

/**
 * Welcome (Standard / non-scanner build): real clipboard flow on Scouter's X post. Select text and
 * tap Copy, see the pill pop out with "$TSLAX +2" and retract to the edge, tap the edge pill to
 * open "3 tokens in your clipboard", then inspect and trade.
 */
internal val WelcomeGuideScene: GuideScene by lazy {
    GuideScene(
        screens = listOf(
            GuideScreen(R.drawable.guide_wl_cb_select, height = 1130),
            GuideScreen(R.drawable.guide_wl_cb_popup, height = 1130),
            GuideScreen(R.drawable.guide_wl_cb_pill, height = 1130),
            GuideScreen(R.drawable.guide_wl_cb_pick, height = 1130),
            GuideScreen(R.drawable.guide_wl_cb_card, height = 1130),
        ),
        beats = listOf(
            GuideBeat(screen = 0, top = 0, step = 0, focus = GuideRect(48, 228, 232, 371, corner = 70), hold = 900),
            GuideBeat(
                screen = 0,
                top = 0,
                action = GuideAction.Tap(208, 305, fromX = 240, fromY = 580),
                step = 0,
                focus = GuideRect(48, 228, 232, 371, corner = 70),
                hold = 40,
            ),
            // Selection & Copy bar clear cleanly before the pill pops out.
            GuideBeat(
                screen = 2,
                top = 0,
                step = 0,
                enter = GuideEnter.Fade,
                hold = 80,
            ),
            // Pill expands out from the right edge announcing "$TSLAX +2".
            GuideBeat(
                screen = 1,
                top = 0,
                step = 0,
                enter = GuideEnter.Expand,
                from = GuideRect(700, 396, 1136, 572, corner = 62),
                hold = 1500,
            ),
            // Label retracts smoothly back into the edge pill, then focuses it for the tap.
            GuideBeat(
                screen = 2,
                top = 0,
                step = 1,
                enter = GuideEnter.Retract,
                from = GuideRect(700, 396, 1136, 572, corner = 62),
                focus = GuideRect(1130, 402, 1196, 566, corner = 32),
                hold = 1000,
            ),
            GuideBeat(
                screen = 2,
                top = 0,
                action = GuideAction.Tap(1150, 484, fromX = 960, fromY = 780),
                step = 1,
                focus = GuideRect(1130, 402, 1196, 566, corner = 32),
                hold = 0,
            ),
            GuideBeat(
                screen = 3,
                top = 0,
                step = 2,
                enter = GuideEnter.Reveal,
                focus = GuideRect(124, 226, 1076, 406, corner = 28),
                hold = 1200,
            ),
            GuideBeat(
                screen = 3,
                top = 0,
                action = GuideAction.Tap(765, 316, fromX = 790, fromY = 660),
                step = 2,
                focus = GuideRect(124, 226, 1076, 406, corner = 28),
                hold = 0,
            ),
            GuideBeat(
                screen = 4,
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
}

internal val ScannerGuideScene: GuideScene? = null
internal val ScannerTryGuideScene: GuideScene? = null
