// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.privacy

/** Pure, deterministic GDPR consent rules; JVM-testable without Android dependencies. */
object ConsentPolicy {

    enum class Category {
        WEBSITE_STORAGE, BROWSING_HISTORY, UPDATE_CHECKS, NOTIFICATIONS
    }

    /** A consent record only takes effect when decided and matching the current policy version. */
    fun isValid(consent: Consent?, version: Int = Consent.POLICY_VERSION): Boolean =
        consent != null && consent.decidedAtMillis > 0L && consent.policyVersion == version

    fun isGranted(consent: Consent?, category: Category): Boolean {
        if (!isValid(consent)) return false
        return when (category) {
            Category.WEBSITE_STORAGE -> consent!!.websiteStorage
            Category.BROWSING_HISTORY -> consent!!.browsingHistory
            Category.UPDATE_CHECKS -> consent!!.updateChecks
            Category.NOTIFICATIONS -> consent!!.notifications
        }
    }

    /** Privacy-by-default effective settings (GDPR Art. 25). */
    fun effectiveSaveHistory(consent: Consent?): Boolean =
        isGranted(consent, Category.BROWSING_HISTORY)

    fun effectiveAutoCheckUpdates(consent: Consent?): Boolean =
        isGranted(consent, Category.UPDATE_CHECKS)

    fun effectiveWebsiteStorage(consent: Consent?): Boolean =
        isGranted(consent, Category.WEBSITE_STORAGE)

    fun effectiveNotifications(consent: Consent?): Boolean =
        isGranted(consent, Category.NOTIFICATIONS)

    /** Third-party cookies may only be accepted when website storage was explicitly allowed. */
    fun canAllowThirdPartyCookies(consent: Consent?): Boolean =
        effectiveWebsiteStorage(consent)

    /** Updates a single category; withdrawal is as immediate and simple as granting. */
    fun withCategory(
        current: Consent?,
        category: Category,
        enabled: Boolean,
        nowMillis: Long,
        version: Int = Consent.POLICY_VERSION
    ): Consent {
        val base = if (isValid(current, version)) current!! else Consent.defaults(version)
        return base.copy(
            policyVersion = version,
            decidedAtMillis = if (nowMillis > 0L) nowMillis else 1L,
            websiteStorage = if (category == Category.WEBSITE_STORAGE) enabled else base.websiteStorage,
            browsingHistory = if (category == Category.BROWSING_HISTORY) enabled else base.browsingHistory,
            updateChecks = if (category == Category.UPDATE_CHECKS) enabled else base.updateChecks,
            notifications = if (category == Category.NOTIFICATIONS) enabled else base.notifications
        )
    }

    /** "Accept all" / "Necessary only" convenience constructors. */
    fun acceptAll(nowMillis: Long, version: Int = Consent.POLICY_VERSION): Consent =
        Consent(version, nowMillis, true, true, true, true)

    fun necessaryOnly(nowMillis: Long, version: Int = Consent.POLICY_VERSION): Consent =
        Consent(version, nowMillis, false, false, false, false)
}
