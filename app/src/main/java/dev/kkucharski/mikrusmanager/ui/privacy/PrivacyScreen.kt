package dev.kkucharski.mikrusmanager.ui.privacy

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader

/**
 * Polityka prywatności w aplikacji (PL/EN z `res/raw`).
 *
 * Ten sam tekst jest źródłem dla publicznego URL wymaganego przez Google Play
 * (`docs/PRIVACY.md` / `docs/PRIVACY.en.md`).
 */
@SuppressLint("LocalContextResourcesRead")
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // LocalConfiguration (a nie LocalContext.resources.configuration) odświeża kompozycję
    // przy zmianie języka/konfiguracji — lint: LocalContextConfigurationRead.
    val language = LocalConfiguration.current.locales[0].language
    val isPolish = language.isEmpty() || language.startsWith("pl")

    val policy = remember(isPolish) {
        val resId = if (isPolish) R.raw.privacy_pl else R.raw.privacy_en
        context.resources.openRawResource(resId).bufferedReader().use { it.readText() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            title = stringResource(R.string.privacy_title),
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Text(
                text = policy,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Justify,
            )
        }
    }
}
