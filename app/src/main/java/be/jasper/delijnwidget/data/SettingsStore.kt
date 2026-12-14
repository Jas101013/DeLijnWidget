package be.jasper.delijnwidget.data

import android.content.Context
import be.jasper.delijnwidget.BuildConfig

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("delijn_settings", Context.MODE_PRIVATE)

    fun getPrimaryApiKey(): String {
        val stored: String? = prefs.getString(KEY_PRIMARY_API_KEY, null)
        return if (!stored.isNullOrBlank()) stored else BuildConfig.DELIJN_PRIMARY_KEY
    }

    fun setPrimaryApiKey(key: String) {
        prefs.edit().putString(KEY_PRIMARY_API_KEY, key.trim()).apply()
    }

    fun getSecondaryApiKey(): String {
        val stored: String? = prefs.getString(KEY_SECONDARY_API_KEY, null)
        return if (!stored.isNullOrBlank()) stored else BuildConfig.DELIJN_SECONDARY_KEY
    }

    fun setSecondaryApiKey(key: String) {
        prefs.edit().putString(KEY_SECONDARY_API_KEY, key.trim()).apply()
    }

    fun getWebhookDigitaalOpstappen(): String {
        return prefs.getString(KEY_WEBHOOK_DIGITAAL, "") ?: ""
    }

    fun setWebhookDigitaalOpstappen(url: String) {
        prefs.edit().putString(KEY_WEBHOOK_DIGITAAL, url.trim()).apply()
    }

    fun getWebhookIkZitErOp(): String {
        return prefs.getString(KEY_WEBHOOK_IK_ZIT_ER_OP, "") ?: ""
    }

    fun setWebhookIkZitErOp(url: String) {
        prefs.edit().putString(KEY_WEBHOOK_IK_ZIT_ER_OP, url.trim()).apply()
    }

    fun isShowBtnDigitaal(): Boolean = prefs.getBoolean(KEY_SHOW_BTN_DIGITAAL, true)
    fun isShowBtnIkZitErOp(): Boolean = prefs.getBoolean(KEY_SHOW_BTN_IK_ZIT_ER_OP, true)
    fun isShowBtnRefresh(): Boolean = prefs.getBoolean(KEY_SHOW_BTN_REFRESH, true)
    fun isShowBtnArrow(): Boolean = prefs.getBoolean(KEY_SHOW_BTN_ARROW, true)

    fun isSetupCompleted(): Boolean {
        val completed = prefs.getBoolean(KEY_SETUP_COMPLETED, false)
        return completed && getPrimaryApiKey().isNotBlank()
    }

    fun setSetupCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_SETUP_COMPLETED, completed).apply()
    }

    fun saveAll(
        primaryKey: String,
        secondaryKey: String = "",
        webhookDigitaal: String = "",
        webhookIkZitErOp: String = "",
        showBtnDigitaal: Boolean = true,
        showBtnIkZitErOp: Boolean = true,
        showBtnRefresh: Boolean = true,
        showBtnArrow: Boolean = true
    ) {
        prefs.edit()
            .putString(KEY_PRIMARY_API_KEY, primaryKey.trim())
            .putString(KEY_SECONDARY_API_KEY, secondaryKey.trim())
            .putString(KEY_WEBHOOK_DIGITAAL, webhookDigitaal.trim())
            .putString(KEY_WEBHOOK_IK_ZIT_ER_OP, webhookIkZitErOp.trim())
            .putBoolean(KEY_SHOW_BTN_DIGITAAL, showBtnDigitaal)
            .putBoolean(KEY_SHOW_BTN_IK_ZIT_ER_OP, showBtnIkZitErOp)
            .putBoolean(KEY_SHOW_BTN_REFRESH, showBtnRefresh)
            .putBoolean(KEY_SHOW_BTN_ARROW, showBtnArrow)
            .putBoolean(KEY_SETUP_COMPLETED, primaryKey.trim().isNotBlank())
            .apply()
    }

    companion object {
        private const val KEY_PRIMARY_API_KEY = "primary_api_key"
        private const val KEY_SECONDARY_API_KEY = "secondary_api_key"
        private const val KEY_WEBHOOK_DIGITAAL = "webhook_digitaal"
        private const val KEY_WEBHOOK_IK_ZIT_ER_OP = "webhook_ik_zit_er_op"
        private const val KEY_SHOW_BTN_DIGITAAL = "show_btn_digitaal"
        private const val KEY_SHOW_BTN_IK_ZIT_ER_OP = "show_btn_ik_zit_er_op"
        private const val KEY_SHOW_BTN_REFRESH = "show_btn_refresh"
        private const val KEY_SHOW_BTN_ARROW = "show_btn_arrow"
        private const val KEY_SETUP_COMPLETED = "setup_completed"
    }
}
