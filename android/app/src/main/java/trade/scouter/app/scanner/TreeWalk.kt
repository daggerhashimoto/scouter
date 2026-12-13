package trade.scouter.app.scanner

/**
 * Fetch children only when visiting them. Returning `false` from [visit] prunes that node's
 * subtree (used to skip editable, password, and off-screen containers without wasting lookups).
 */
internal fun <T : Any> walkTree(
    root: T,
    childCount: (T) -> Int,
    childAt: (T, Int) -> T?,
    release: (T) -> Unit,
    visit: (T, Int) -> Boolean,
): Int {
    var remaining = MAX_NODES - 1 // root has already been fetched
    var visited = 0
    fun walk(node: T, depth: Int) {
        try {
            visited++
            if (!visit(node, depth)) return
            if (depth >= MAX_DEPTH || remaining == 0) return
            for (index in 0 until childCount(node)) {
                if (remaining == 0) break
                remaining--
                val child = childAt(node, index) ?: continue
                walk(child, depth + 1)
            }
        } finally {
            release(node)
        }
    }
    walk(root, 0)
    return visited
}

private const val MAX_NODES = 1_500
private const val MAX_DEPTH = 64
