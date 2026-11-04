package dev.kkucharski.mikrusmanager.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.AppSettings
import dev.kkucharski.mikrusmanager.ui.components.PrimaryButton
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange

/**
 * Ustawienia recyklingu przeniesione z ekranu Ustawień na ekran Recyklingu:
 * monitorowanie nowych serwerów (stałe 1 h od 23:50) i przypomnienia o sprzedaży.
 */
@Composable
internal fun RecyclingSettingsCard(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    var leadInput by remember { mutableStateOf("") }

    SectionCard(title = stringResource(R.string.settings_recycling_title)) {
        SettingToggleRow(
            label = stringResource(R.string.settings_recycling_toggle),
            checked = settings.recyclingNotificationsEnabled,
            onCheckedChange = viewModel::setRecyclingNotifications,
        )
        Text(
            text = stringResource(R.string.settings_recycling_info),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Justify,
        )

        Spacer(Modifier.height(14.dp))
        SettingToggleRow(
            label = stringResource(R.string.settings_reminder_toggle),
            checked = settings.recyclingReminderEnabled,
            onCheckedChange = viewModel::setRecyclingReminder,
        )
        Text(
            text = stringResource(R.string.settings_reminder_info),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Justify,
        )

        if (settings.recyclingReminderEnabled) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.settings_reminder_leads),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            if (settings.recyclingReminderLeads.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_reminder_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                settings.recyclingReminderLeads.forEach { lead ->
                    ReminderChip(
                        label = if (lead == 0) {
                            stringResource(R.string.settings_reminder_midnight)
                        } else {
                            stringResource(R.string.settings_reminder_delta, lead)
                        },
                        onRemove = { viewModel.removeReminderLead(lead) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(4.dp))
            if (settings.recyclingReminderLeads.size < AppSettings.MAX_REMINDERS) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = leadInput,
                        onValueChange = { value -> leadInput = value.filter { it.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.settings_reminder_input)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(
                        onClick = {
                            leadInput.toIntOrNull()?.let { viewModel.addReminderLead(it) }
                            leadInput = ""
                        },
                        enabled = leadInput.isNotBlank(),
                        height = 56.dp,
                    ) { Text(stringResource(R.string.settings_reminder_add)) }
                }
            } else {
                Text(
                    text = pluralStringResource(
                        R.plurals.settings_reminder_max,
                        AppSettings.MAX_REMINDERS,
                        AppSettings.MAX_REMINDERS,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_reminder_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Justify,
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReminderChip(label: String, onRemove: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MikrusOrange.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MikrusOrange.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = MikrusOrange,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRemove) { Text("\u2715", color = MikrusOrange) }
        }
    }
}
