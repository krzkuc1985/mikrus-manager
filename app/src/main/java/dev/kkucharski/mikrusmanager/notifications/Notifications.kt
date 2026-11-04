package dev.kkucharski.mikrusmanager.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.kkucharski.mikrusmanager.MainActivity
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.RecyclingServer
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.StatusNotificationKind
import dev.kkucharski.mikrusmanager.domain.model.StatusNotificationPlan
import dev.kkucharski.mikrusmanager.util.TimeFormats

@SuppressLint("MissingPermission") // każdy `notify` jest poprzedzony `canPostNotifications`
object Notifications {

    const val CHANNEL_RECYCLING = "recycling"
    const val CHANNEL_AMFETAMINA = "amfetamina"
    const val CHANNEL_STATUS = "status"
    private const val RECYCLING_NOTIFICATION_ID = 1001
    private const val RECYCLING_REMINDER_ID = 1002
    private const val AMFETAMINA_EXPIRED_ID = 1003
    private const val AMFETAMINA_AVAILABLE_ID = 1004

    /** `4096M`, `40 GB`, `2048MB` → liczba + jednostka. */
    private val SIZE_REGEX = Regex("""^(\d+)\s*([KMGT])B?$""", RegexOption.IGNORE_CASE)

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val recycling = NotificationChannel(
            CHANNEL_RECYCLING,
            context.getString(R.string.notif_channel_recycling),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_recycling_desc)
        }
        manager.createNotificationChannel(recycling)

        val amfetamina = NotificationChannel(
            CHANNEL_AMFETAMINA,
            context.getString(R.string.notif_channel_amfetamina),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_amfetamina_desc)
        }
        manager.createNotificationChannel(amfetamina)

        val status = NotificationChannel(
            CHANNEL_STATUS,
            context.getString(R.string.notif_channel_status),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_status_desc)
        }
        manager.createNotificationChannel(status)
    }

    fun showRecycling(context: Context, items: List<RecyclingServer>) {
        if (items.isEmpty()) return
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val lines = items.map { recyclingLine(context, it) }
        val bigText = items.joinToString("\n\n") { server ->
            listOfNotNull(recyclingLine(context, server), recyclingResources(context, server))
                .joinToString("\n")
        }.take(1000)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_RECYCLING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_recycling_title, items.size))
            .setContentText(lines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(RECYCLING_NOTIFICATION_ID, notification)
    }

    /** Czytelny wiersz: `nazwa · model · ile dni`. */
    private fun recyclingLine(context: Context, server: RecyclingServer): String {
        val parts = mutableListOf(server.id)
        server.version?.let { parts += it }
        server.daysLeft?.toIntOrNull()?.let { days ->
            parts += context.resources.getQuantityString(
                R.plurals.recycling_days_count,
                days,
                days,
            )
        }
        return parts.joinToString(" \u00B7 ")
    }

    /** Druga linia rozwinięcia: RAM i dysk, np. `RAM: 2 GB · Dysk: 25 GB`. */
    private fun recyclingResources(context: Context, server: RecyclingServer): String? {
        val parts = listOfNotNull(
            formatSize(server.ram)?.let { context.getString(R.string.notif_recycling_ram, it) },
            formatSize(server.disk)?.let { context.getString(R.string.notif_recycling_disk, it) },
        )
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" \u00B7 ")
    }

    internal fun formatSize(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = SIZE_REGEX.find(value) ?: return value
        return "${match.groupValues[1]} ${match.groupValues[2].uppercase()}B"
    }

    /** Przypomnienie o starcie sprzedaży w recyklingu (o północy). */
    fun showRecyclingReminder(context: Context, minutesBefore: Int) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val lead = if (minutesBefore <= 0) {
            context.getString(R.string.notif_reminder_lead_midnight)
        } else {
            context.getString(R.string.notif_reminder_lead_minutes, minutesBefore)
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_RECYCLING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_reminder_title))
            .setContentText(context.getString(R.string.notif_reminder_text, lead))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    context.getString(R.string.notif_reminder_big, lead),
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(RECYCLING_REMINDER_ID, notification)
    }

    /** Amfetamina wygasła (po ~30 min) na konkretnym serwerze. */
    fun showAmfetaminaExpired(context: Context, serverName: String?) {
        val srv = serverName?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notif_server_fallback)
        showSimple(
            context,
            CHANNEL_AMFETAMINA,
            amfetaminaId(AMFETAMINA_EXPIRED_ID, serverName),
            context.getString(R.string.notif_amf_expired_title, srv),
            context.getString(R.string.notif_amf_expired_text, srv),
            context.getString(R.string.notif_amf_expired_big, srv),
        )
    }

    /** Cooldown amfetaminy minął na konkretnym serwerze — można uruchomić ponownie. */
    fun showAmfetaminaAvailable(context: Context, serverName: String?) {
        val srv = serverName?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notif_server_fallback)
        showSimple(
            context,
            CHANNEL_AMFETAMINA,
            amfetaminaId(AMFETAMINA_AVAILABLE_ID, serverName),
            context.getString(R.string.notif_amf_available_title, srv),
            context.getString(R.string.notif_amf_available_text, srv),
            context.getString(R.string.notif_amf_available_big, srv),
        )
    }

    /**
     * Zmiana statusu hosta VPS. Jedno powiadomienie na host; jeśli kilka VPS dzieli host,
     * wypisujemy pierwsze trzy nazwy w kolejności menu serwerów, a resztę jako `+N więcej`.
     */
    fun showStatusChange(
        context: Context,
        host: String,
        serverNames: List<String>,
        from: ServerStatus,
        to: ServerStatus,
        observedAtMs: Long,
    ) {
        val plan = StatusNotificationPlan.of(host, serverNames, from, to)
        if (plan.servers.isEmpty()) return

        val title = context.getString(titleRes(plan.kind), plan.host)
        val state = stateText(context, plan)
        val text = when (plan.servers.size) {
            1 -> context.getString(R.string.notif_status_collapsed, plan.servers.first(), state)
            2 -> context.getString(
                R.string.notif_status_collapsed,
                plan.servers.joinToString(", "),
                state,
            )
            else -> {
                val count = context.resources.getQuantityString(
                    R.plurals.notif_status_server_count,
                    plan.servers.size,
                    plan.servers.size,
                )
                context.getString(R.string.notif_status_collapsed_count, count, plan.host, state)
            }
        }

        val observedAt = observedAtMs.takeIf { it > 0 } ?: System.currentTimeMillis()
        showSimple(
            context,
            CHANNEL_STATUS,
            statusNotificationId(plan.host),
            title,
            text,
            bigText(context, plan, observedAt),
        )
    }

    private fun titleRes(kind: StatusNotificationKind): Int = when (kind) {
        StatusNotificationKind.OK -> R.string.notif_status_title_ok
        StatusNotificationKind.MAINTENANCE -> R.string.notif_status_title_maintenance
        StatusNotificationKind.ALERT -> R.string.notif_status_title_alert
        StatusNotificationKind.CRITICAL -> R.string.notif_status_title_critical
        StatusNotificationKind.UNKNOWN -> R.string.notif_status_title_unknown
        StatusNotificationKind.WORSENED -> R.string.notif_status_title_worsened
        StatusNotificationKind.IMPROVED -> R.string.notif_status_title_improved
        StatusNotificationKind.AFTER_MAINTENANCE -> R.string.notif_status_title_after_maintenance
    }

    private fun stateText(context: Context, plan: StatusNotificationPlan): String =
        when (plan.kind) {
            StatusNotificationKind.WORSENED,
            StatusNotificationKind.IMPROVED,
            -> context.getString(
                R.string.notif_status_state_transition,
                statusStateText(context, plan.from),
                statusStateText(context, plan.to),
            )
            StatusNotificationKind.AFTER_MAINTENANCE ->
                context.getString(R.string.notif_status_state_after_maintenance)
            else -> statusStateText(context, plan.to)
        }

    private fun statusStateText(context: Context, status: ServerStatus): String =
        context.getString(
            when (status) {
                ServerStatus.OK -> R.string.notif_status_state_ok
                ServerStatus.MAINTENANCE -> R.string.notif_status_state_maintenance
                ServerStatus.ALERT -> R.string.notif_status_state_alert
                ServerStatus.CRITICAL -> R.string.notif_status_state_critical
                ServerStatus.UNKNOWN -> R.string.notif_status_state_unknown
            },
        )

    private fun bigText(
        context: Context,
        plan: StatusNotificationPlan,
        observedAtMs: Long,
    ): String {
        val description = when (plan.kind) {
            StatusNotificationKind.WORSENED -> context.getString(
                R.string.notif_status_desc_worsened,
                plan.host,
                statusStateText(context, plan.from),
                statusStateText(context, plan.to),
            )
            StatusNotificationKind.IMPROVED -> context.getString(
                R.string.notif_status_desc_improved,
                plan.host,
                statusStateText(context, plan.from),
                statusStateText(context, plan.to),
            )
            StatusNotificationKind.AFTER_MAINTENANCE ->
                context.getString(R.string.notif_status_desc_after_maintenance, plan.host)
            else -> context.getString(descriptionRes(plan.to), plan.host)
        }
        return listOfNotNull(
            description,
            serverLine(context, plan),
            adviceText(context, plan),
            context.getString(
                R.string.notif_status_observed_at,
                TimeFormats.hourMinute(observedAtMs),
            ),
        ).joinToString("\n")
    }

    private fun descriptionRes(status: ServerStatus): Int = when (status) {
        ServerStatus.OK -> R.string.notif_status_desc_ok
        ServerStatus.MAINTENANCE -> R.string.notif_status_desc_maintenance
        ServerStatus.ALERT -> R.string.notif_status_desc_alert
        ServerStatus.CRITICAL -> R.string.notif_status_desc_critical
        ServerStatus.UNKNOWN -> R.string.notif_status_desc_unknown
    }

    private fun serverLine(context: Context, plan: StatusNotificationPlan): String {
        val shown = plan.shownServers.joinToString(", ")
        val more = if (plan.hiddenCount > 0) {
            context.resources.getQuantityString(
                R.plurals.notif_status_more,
                plan.hiddenCount,
                plan.hiddenCount,
            )
        } else {
            ""
        }
        val names = shown + more
        return if (plan.servers.size == 1) {
            context.getString(R.string.notif_status_servers_one, names)
        } else {
            context.getString(R.string.notif_status_servers_many, plan.servers.size, names)
        }
    }

    private fun adviceText(context: Context, plan: StatusNotificationPlan): String? {
        val status = when (plan.kind) {
            StatusNotificationKind.WORSENED -> ServerStatus.CRITICAL
            StatusNotificationKind.AFTER_MAINTENANCE -> ServerStatus.ALERT
            else -> plan.to
        }
        return when (status) {
            ServerStatus.OK -> null
            ServerStatus.MAINTENANCE -> context.getString(R.string.notif_status_advice_maintenance)
            ServerStatus.ALERT -> context.getString(R.string.notif_status_advice_alert)
            ServerStatus.CRITICAL -> context.getString(R.string.notif_status_advice_critical)
            ServerStatus.UNKNOWN -> context.getString(R.string.notif_status_advice_unknown)
        }
    }

    private fun statusNotificationId(host: String): Int =
        (4000 shl 16) or (host.hashCode() and 0xffff)

    /** Jedna bramka dla uprawnienia runtime (API 33+) i wyłączonych powiadomień systemowych. */
    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Osobne ID dla (typ, serwer). Dzięki temu powiadomienia z różnych serwerów nie zastępują
     * się nawzajem, a tytuł zawsze mówi, którego serwera dotyczą.
     */
    private fun amfetaminaId(base: Int, serverName: String?): Int {
        val suffix = serverName?.hashCode()?.and(0xffff) ?: 0
        return (base shl 16) or suffix
    }

    private fun showSimple(
        context: Context,
        channel: String,
        id: Int,
        title: String,
        text: String,
        bigText: String,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
