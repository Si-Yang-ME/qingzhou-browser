// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.privacy

/**
 * Explicit, granular consent record under GDPR Art. 7 and ePrivacy Art. 5(3).
 * Anything not explicitly opted in is off by default; strictly necessary local
 * preferences are not consent categories and are always enabled.
 */
data class Consent(
    val policyVersion: Int,
    val decidedAtMillis: Long,
    val websiteStorage: Boolean = false,
    val browsingHistory: Boolean = false,
    val updateChecks: Boolean = false,
    val notifications: Boolean = false
) {
    companion object {
        const val POLICY_VERSION = 1

        fun defaults(version: Int = POLICY_VERSION): Consent =
            Consent(policyVersion = version, decidedAtMillis = 0L)
    }
}
