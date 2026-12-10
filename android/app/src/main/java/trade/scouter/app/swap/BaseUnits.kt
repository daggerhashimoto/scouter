package trade.scouter.app.swap

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * UI amount → integer base units (lamports, token atoms). Rounds down, so a
 * conversion never spends more than the user typed.
 */
fun BigDecimal.toBaseUnits(decimals: Int): BigInteger {
    require(decimals >= 0) { "decimals must be >= 0" }
    require(signum() >= 0) { "amount must be >= 0" }
    return movePointRight(decimals).setScale(0, RoundingMode.DOWN).toBigIntegerExact()
}

/** Integer base units → UI amount, without trailing zeros (print with `toPlainString()`). */
fun BigInteger.toUiAmount(decimals: Int): BigDecimal {
    require(decimals >= 0) { "decimals must be >= 0" }
    return BigDecimal(this, decimals).stripTrailingZeros()
}
