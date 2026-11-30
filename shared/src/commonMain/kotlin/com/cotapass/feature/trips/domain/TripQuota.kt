package com.cotapass.feature.trips.domain

import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification

internal data class TripQuota(
    val limit: Long,
    val subjectToQuota: Long,
    val personalUse: Long,
) {
    val total: Long get() = addCents(subjectToQuota, personalUse)
    val available: Long get() = (limit - subjectToQuota).coerceAtLeast(0)
    val excess: Long get() = (subjectToQuota - limit).coerceAtLeast(0)
    val estimatedTax: Long get() = excess / 2 + excess % 2
    val reachedAlert: Boolean get() = subjectToQuota >= limit * 4 / 5
}

internal val TravelMode.quotaLimitUsdCents: Long
    get() = if (this == TravelMode.AIR) 100_000L else 50_000L

internal fun calculateTripQuota(mode: TravelMode, receipts: List<Receipt>): TripQuota {
    var subjectToQuota = 0L
    var personalUse = 0L
    for (receipt in receipts) {
        val cents = receipt.convertedAmountUsdCents
        when (receipt.classification) {
            ReceiptClassification.QUOTA -> subjectToQuota = addCents(subjectToQuota, cents)
            ReceiptClassification.PERSONAL_USE_EXEMPT -> personalUse = addCents(personalUse, cents)
        }
    }
    return TripQuota(mode.quotaLimitUsdCents, subjectToQuota, personalUse)
}

internal fun convertUsdCents(cents: Long, ratePerUsdTimesTenThousand: Long): Long {
    val unit = 10_000L
    val whole = cents / unit
    val remainder = cents % unit
    require(cents >= 0 && ratePerUsdTimesTenThousand > 0)
    require(whole <= Long.MAX_VALUE / ratePerUsdTimesTenThousand)
    val fractional = remainder * (ratePerUsdTimesTenThousand % unit)
    return addCents(
        addCents(whole * ratePerUsdTimesTenThousand, remainder * (ratePerUsdTimesTenThousand / unit)),
        (fractional + unit / 2) / unit,
    )
}

private fun addCents(left: Long, right: Long): Long {
    require(left >= 0 && right >= 0 && left <= Long.MAX_VALUE - right)
    return left + right
}
