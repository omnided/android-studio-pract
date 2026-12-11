package ua.edu.mobile.smartlife.ui.components

import java.util.Locale

/** Відстань для інтерфейсу: до 1 км — у метрах («350 м»), далі — у кілометрах («1.25 км», «12.4 км»). */
fun formatDistance(meters: Double): String = when {
    meters < 1_000 -> "${meters.toInt()} м"
    meters < 10_000 -> String.format(Locale.US, "%.2f км", meters / 1_000)
    else -> String.format(Locale.US, "%.1f км", meters / 1_000)
}
