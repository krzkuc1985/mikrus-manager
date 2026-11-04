package dev.kkucharski.mikrusmanager.ui.servers

import androidx.compose.ui.text.style.TextAlign

/**
 * Wyrównanie komunikatu pustej listy serwerów.
 *
 * Wielowierszowa podpowiedź („Nie masz jeszcze zapisanych serwerów…”) ma być **wyjustowana** —
 * wcześniej była wyśrodkowana, przez co łamanie wierszy wyglądało nierówno.
 */
internal val serversEmptyTextAlign: TextAlign = TextAlign.Justify
