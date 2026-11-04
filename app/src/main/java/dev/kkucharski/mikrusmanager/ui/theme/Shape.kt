package dev.kkucharski.mikrusmanager.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Kształty marki: CTA i pola 12 dp, karty 16 dp, duże arkusze 24 dp.
 * Dzięki temu Material 3 nie używa domyślnych, bardziej „okrągłych” kształtów.
 */
val MikrusShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)
