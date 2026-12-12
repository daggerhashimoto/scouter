package trade.scouter.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeWalkTest {
    @Test
    fun `a very wide root respects the lookup budget even with disappearing nodes`() {
        var lookups = 0
        var releases = 0
        val visited = walkTree(0, { if (it == 0) 100_000 else 0 }, { _, index ->
            lookups++
            if (index % 2 == 0) null else index
        }, { releases++ }) { _, _ -> }
        assertEquals(1499, lookups)
        assertEquals(750, visited)
        assertEquals(visited, releases)
    }

    @Test
    fun `depth limit stops even a cyclic tree`() {
        assertEquals(65, walkTree(0, { 1 }, { node, _ -> node }, {}) { _, _ -> })
    }

    @Test
    fun `depth first walk releases all active nodes when a visitor fails`() {
        val seen = mutableListOf<Int>()
        val released = mutableListOf<Int>()
        val failure = runCatching {
            walkTree(0, { 2 }, { node, i -> node * 2 + i + 1 }, { released += it }) { node, depth ->
                seen += node
                if (depth == 2) error("window closed")
            }
        }
        assertTrue(failure.isFailure)
        assertEquals(listOf(0, 1, 3), seen)
        assertEquals(seen.reversed(), released)
    }
}
