package dev.kkucharski.mikrusmanager.ui

/**
 * Stabilne znaczniki testowe Compose (`Modifier.testTag`).
 *
 * Trzymamy je w jednym miejscu, żeby testy UI nie zależały od tekstów tłumaczeń
 * ani od kolejności elementów na liście.
 */
object UiTags {
    fun serverCard(profileId: Long): String = "server_card_$profileId"

    const val DASHBOARD_SCREEN = "dashboard_screen"
    const val DASHBOARD_SERVER_ID = "dashboard_server_id"
    const val DASHBOARD_SERVER_NAME = "dashboard_server_name"
    const val API_KEY_DIALOG = "api_key_dialog"
    const val API_KEY_LATER = "api_key_later"

    fun widgetConfigServer(profileId: Long): String = "widget_config_server_$profileId"
    const val WIDGET_TITLE_SERVER_ID = "widget_config_title_server_id"
    const val WIDGET_TITLE_SERVER_NAME = "widget_config_title_server_name"
}
