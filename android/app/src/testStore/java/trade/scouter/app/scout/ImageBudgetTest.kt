package trade.scouter.app.scout

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ImageBudgetTest {
    @Test fun preservesSeekerScreensAndBoundsPanoramas() {
        assertEquals(1, imageSample(1200, 2670))
        assertEquals(1, imageSample(2670, 1200))
        assertEquals(2, imageSample(4096, 2048))
        assertEquals(4, imageSample(8192, 8192))
        assertEquals(8, imageSample(1440, 17500))
        assertThrows(IllegalArgumentException::class.java) { imageSample(Int.MAX_VALUE, Int.MAX_VALUE) }
        assertThrows(IllegalArgumentException::class.java) { imageSample(0, 2048) }
    }

    @Test fun limitsEvenStreamsThatUnderreportSize() {
        fun input(size: Int) = object : ByteArrayInputStream(ByteArray(size) { 20 }) {
            override fun available() = 0
        }
        assertArrayEquals(ByteArray(256) { 20 }, input(256).readImageBytes(limit = 256))
        assertThrows(IOException::class.java) { input(257).readImageBytes(limit = 256) }
        assertThrows(IOException::class.java) { input(0).readImageBytes(limit = 256) }
    }
}
