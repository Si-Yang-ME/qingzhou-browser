// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.privacy

import android.content.Context
import org.json.JSONObject

/** Persists the user's explicit consent choices on device only. */
class ConsentStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(): Consent? {
        val version = prefs.getInt(KEY_VERSION, -1)
        val decidedAt = prefs.getLong(KEY_DECIDED_AT, 0L)
        if (version < 0 || decidedAt <= 0L) return null
        return Consent(
            policyVersion = version,
            decidedAtMillis = decidedAt,
            websiteStorage = prefs.getBoolean(KEY_WEBSITE_STORAGE, false),
            browsingHistory = prefs.getBoolean(KEY_BROWSING_HISTORY, false),
            updateChecks = prefs.getBoolean(KEY_UPDATE_CHECKS, false),
            notifications = prefs.getBoolean(KEY_NOTIFICATIONS, false)
        )
    }

    fun hasValidConsent(): Boolean = ConsentPolicy.isValid(get())

    fun save(consent: Consent) {
        prefs.edit()
            .putInt(KEY_VERSION, consent.policyVersion)
            .putLong(KEY_DECIDED_AT, consent.decidedAtMillis)
            .putBoolean(KEY_WEBSITE_STORAGE, consent.websiteStorage)
            .putBoolean(KEY_BROWSING_HISTORY, consent.browsingHistory)
            .putBoolean(KEY_UPDATE_CHECKS, consent.updateChecks)
            .putBoolean(KEY_NOTIFICATIONS, consent.notifications)
            .apply()
    }

    fun clear() = prefs.edit().clear().apply()

    /** Machine-readable copy of the consent record for GDPR Art. 15 / Art. 20 export. */
    fun exportJson(): JSONObject {
        val consent = get()
        return JSONObject().apply {
            put("policy_version", consent?.policyVersion ?: 0)
            put("decided_at_millis", consent?.decidedAtMillis ?: 0L)
            put("necessary", true)
            put("website_storage", consent?.websiteStorage ?: false)
            put("browsing_history", consent?.browsingHistory ?: false)
            put("update_checks", consent?.updateChecks ?: false)
            put("notifications", consent?.notifications ?: false)
            put("valid", ConsentPolicy.isValid(consent))
        }
    }

    companion object {
        private const val FILE = "qingzhou_consent"
        private const val KEY_VERSION = "policy_version"
        private const val KEY_DECIDED_AT = "decided_at"
        private const val KEY_WEBSITE_STORAGE = "website_storage"
        private const val KEY_BROWSING_HISTORY = "browsing_history"
        private const val KEY_UPDATE_CHECKS = "update_checks"
        private const val KEY_NOTIFICATIONS = "notifications"
    }
}
