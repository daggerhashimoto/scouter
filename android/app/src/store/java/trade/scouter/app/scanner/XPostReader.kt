package trade.scouter.app.scanner

import android.accessibilityservice.AccessibilityService

/** This flavor has no accessibility service or text recognition dependency. */
@Suppress("UNUSED_PARAMETER")
internal fun readXPost(
    service: AccessibilityService,
    region: PostRegion,
    cancelled: () -> Boolean,
    stillCurrent: () -> Boolean,
    done: (List<Detected.Cashtag>) -> Unit,
) = done(emptyList())

internal fun closeXPostReader() = Unit
