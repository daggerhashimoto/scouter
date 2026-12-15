package trade.scouter.app.scout

import org.junit.Assert.*
import org.junit.Test
import trade.scouter.app.scanner.Detected
import trade.scouter.app.scanner.ScreenTokens
import trade.scouter.app.sheet.InputIssue
import trade.scouter.app.sheet.MAX_SCOUT_TEXT
import trade.scouter.app.sheet.inputIssue
import trade.scouter.app.sheet.selectedTokens
import trade.scouter.app.sheet.searchQuery

class ScoutInputTest {
    private val address = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"

    private fun screenshotTokens(lines: List<String>) = scanLines(lines).tokens

    @Test fun selectionUnderstandsWholeBareSymbolsAndMixedMessages() {
        assertEquals(listOf(Detected.Cashtag("TSLAx")), selectedTokens("  TSLAx  "))
        assertEquals(listOf(Detected.Cashtag("bonk")), selectedTokens("bonk"))
        assertEquals(listOf(Detected.Mint(address)), selectedTokens(address))
        assertEquals(listOf(Detected.Cashtag("SKR"), Detected.Mint(address)), selectedTokens("check \$SKR for $address"))
        for (value in listOf(null, "", "secret words", "123456", "\$500", "https://x.com/a/status/1", "someone@example.com")) {
            assertTrue(selectedTokens(value).isEmpty())
        }
    }

    @Test fun searchDoesNotInventTokensFromUrlsOrProse() {
        for (value in listOf("https://x.com/example/status/123", "just an example", "x.com/wif", "send \$5", "https://example.org/\$BONK", "https://example.org/$address")) {
            assertEquals(value, "", searchQuery(value))
            assertTrue(selectedTokens(value).isEmpty())
        }
        assertEquals("\$WIF", searchQuery("Watch \$WIF"))
        assertEquals("\$WIF \$BONK", searchQuery("Watch \$WIF and \$BONK \$wif https://x.com/\$BAD"))
        assertEquals("\$SKR", searchQuery("SKR"))
        assertEquals(address, searchQuery("mint: $address"))
        assertEquals("", searchQuery("…$address"))
        assertEquals("", searchQuery("a".repeat(MAX_SCOUT_TEXT) + " \$BONK"))
    }

    @Test fun urlsStayOutOfTextAndScreenshotMatchesIncludingQueriesAndFragments() {
        for (link in listOf("x.com?q=\$SKR", "x.com#\$WIF", "example.org:8080/$address", "https://example.org/\$SOL")) {
            assertEquals(link, InputIssue.LINK, inputIssue(link))
            assertEquals("", searchQuery(link))
            assertEquals("\$BONK", searchQuery("Look at \$BONK $link"))
            assertEquals(listOf(Detected.Cashtag("BONK")), screenshotTokens(listOf("$link \$ BONK")))
        }
        assertEquals(InputIssue.LINK, inputIssue("example.org"))
        assertEquals(InputIssue.ADDRESS, inputIssue("DezXAZ8z...B263"))
    }

    @Test fun manySubdomainsWithinTheShareLimitDoNotExhaustTheRegexStack() {
        val link = "a.".repeat(4_980) + "co/\$WIF"
        assertEquals("", searchQuery(link))
        assertEquals(InputIssue.LINK, inputIssue(link))
    }

    @Test fun screenshotNeverGuessesAnAddressOrTreatsOrdinaryWordsAsTickers() {
        val matches = screenshotTokens(listOf("Price \$  BONK • \$WIF", "BONK", "\$bonk", "US\$123 \$12.00", address))
        assertEquals(listOf(Detected.Cashtag("BONK"), Detected.Cashtag("WIF"), Detected.Mint(address)), matches)
        assertTrue(screenshotTokens(listOf("send now", address.take(22), address.drop(22), "…$address", address.replace("B", "0"))).isEmpty())
        assertTrue(screenshotTokens(listOf("USD \$ 10", "\$ USD", "12.44 +2.34%")).isEmpty())
    }

    @Test fun tokenLimitAndTextBudgetAreBoundedAndPreserveOrder() {
        val many = (1..100).map { "\$COIN$it" }
        val expected = (1..ScreenTokens.MAX_TOKENS).map { Detected.Cashtag("COIN$it") }
        assertEquals(expected, selectedTokens(many.joinToString(" ")))
        assertEquals(expected, screenshotTokens(many))
        assertTrue(selectedTokens(" ".repeat(MAX_SCOUT_TEXT) + "\$BONK").isEmpty())
        assertTrue(screenshotTokens(listOf("x".repeat(MAX_SCOUT_TEXT), "\$SKR")).isEmpty())
    }

    @Test fun uncertainAddressesAreFlaggedWithoutRepairingOrSendingThem() {
        val broken = address.replace("B", "0")
        val split = address.take(24) + " " + address.drop(24)
        for (line in listOf(broken, split, address.takeLast(28), "…$address")) {
            val result = scanLines(listOf("A screenshot", "Watching \$BONK", line))
            assertTrue(result.unreadableAddress)
            assertEquals(listOf(Detected.Cashtag("BONK")), result.tokens)
            assertEquals(1, result.firstMatch)
        }
        assertFalse(scanLines(listOf(address)).unreadableAddress)
        assertFalse(scanLines(listOf("\$SKR", "No address in this message", "202612151002000000000000")).unreadableAddress)
        assertNull(scanLines(listOf("no tickers")).firstMatch)
    }

    @Test fun reviewReportsTruncationOnlyWhenDistinctMatchesAreActuallyOmitted() {
        val limit = (1..ScreenTokens.MAX_TOKENS).map { "\$COIN$it" }
        assertFalse(scanLines(limit + limit).limited)
        assertTrue(scanLines(limit + "\$NEXT").limited)
        assertTrue(scanLines(listOf("x".repeat(MAX_SCOUT_TEXT), "\$NEXT")).limited)
    }

    @Test fun reviewedImageOnlySendsApprovedTokensAndNeverPreselectsAMint() {
        val items = screenshotTokens(listOf("\$SKR", address))
        val initial = initialSelection(items)
        assertEquals(listOf("\$SKR"), approvedQueries(items, initial))
        assertEquals(listOf("\$SKR", address), approvedQueries(items, initial + address + "injected"))
        assertTrue(approvedQueries(items, emptySet()).isEmpty())
        assertTrue(initialSelection(listOf(Detected.Mint(address))).isEmpty())
    }

    @Test fun aFourTickerScreenshotNeverApprovesAllFourByDefault() {
        val matches = scanLines(listOf("Intro", "\$ TSLAx", "\$WIF \$BONK \$JUP", "\$tslax", address))
        assertEquals(listOf(1, 2, 2, 2, 4), matches.tokens.map { matches.lines[it.key] })
        assertEquals(listOf("\$TSLAx"), approvedQueries(matches.tokens, initialSelection(matches.tokens)))
        assertFalse(address in initialSelection(matches.tokens))
    }

    @Test fun aTickerNeedsTwoMatchingCloseReadsBeforeChangingTheLastLetter() {
        val input = screenshotTokens(listOf("\$NVDAy"))
        val readings = mutableListOf("\$NVDAX", "\$NVDAx")
        val confirmed = rereadXStocks(input) { _, _ -> readings.removeAt(0) }
        assertEquals(mapOf("\$NVDAY" to Detected.Cashtag("NVDAx")), confirmed)
        assertTrue(readings.isEmpty())
        assertEquals(listOf(Detected.Cashtag("NVDAy")), input)
        assertEquals(input, selectedTokens("\$NVDAy"))
        assertEquals("\$NVDAy", searchQuery("\$NVDAy"))
        for (uncertain in listOf(null, "", "\$NVDAy", "\$OTHER", "NVDAx", "\$NVDAx \$JUP", "\$NVDAxx")) {
            var first = true
            assertTrue(rereadXStocks(input) { _, _ ->
                if (first) { first = false; "\$NVDAx" } else uncertain
            }.isEmpty())
        }
    }

    @Test fun rereadsStayBoundedAndNeverMergeTwoTickersOrTouchMints() {
        val untouched = screenshotTokens(listOf("\$NVDAx \$NVDAY \$WIF \$HONEY \$AAPLx $address"))
        assertTrue(rereadXStocks(untouched) { _, _ -> error("No extra read expected") }.isEmpty())
        val candidates = screenshotTokens(listOf("\$tslay \$AAPLy \$SPYY \$COINy \$MSTRY"))
        var reads = 0
        val confirmed = rereadXStocks(candidates) { token, _ ->
            reads++
            token.key.dropLast(1) + "X"
        }
        assertEquals(4, reads)
        assertEquals(listOf("TSLAx", "AAPLx"), confirmed.values.map { it.symbol })
    }
}
