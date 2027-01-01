// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class ConsentPolicyTest {

    @Test
    fun absentOrOutdatedConsentIsInvalid() {
        assertFalse(ConsentPolicy.isValid(null))
        assertFalse(ConsentPolicy.isValid(Consent.defaults()))
        val old = Consent(Consent.POLICY_VERSION - 1, 100L, true, true, true, true)
        assertFalse(ConsentPolicy.isValid(old))
        assertFalse(ConsentPolicy.effectiveSaveHistory(old))
    }

    @Test
    fun necessaryOnlyKeepsAllOptionalProcessingOff() {
        val consent = ConsentPolicy.necessaryOnly(1000L)
        assertTrue(ConsentPolicy.isValid(consent))
        assertFalse(ConsentPolicy.effectiveWebsiteStorage(consent))
        assertFalse(ConsentPolicy.effectiveSaveHistory(consent))
        assertFalse(ConsentPolicy.effectiveAutoCheckUpdates(consent))
        assertFalse(ConsentPolicy.effectiveNotifications(consent))
        assertFalse(ConsentPolicy.canAllowThirdPartyCookies(consent))
    }

    @Test
    fun acceptAllEnablesEveryCategory() {
        val consent = ConsentPolicy.acceptAll(2000L)
        assertTrue(ConsentPolicy.effectiveWebsiteStorage(consent))
        assertTrue(ConsentPolicy.effectiveSaveHistory(consent))
        assertTrue(ConsentPolicy.effectiveAutoCheckUpdates(consent))
        assertTrue(ConsentPolicy.effectiveNotifications(consent))
        assertTrue(ConsentPolicy.canAllowThirdPartyCookies(consent))
    }

    @Test
    fun withdrawalTakesEffectImmediatelyWithoutAffectingOtherCategories() {
        val granted = ConsentPolicy.acceptAll(1000L)
        val withdrawn = ConsentPolicy.withCategory(
            granted, ConsentPolicy.Category.UPDATE_CHECKS, false, 2000L
        )
        assertTrue(withdrawn.decidedAtMillis > granted.decidedAtMillis)
        assertFalse(ConsentPolicy.effectiveAutoCheckUpdates(withdrawn))
        assertTrue(ConsentPolicy.effectiveSaveHistory(withdrawn))
        assertTrue(ConsentPolicy.effectiveWebsiteStorage(withdrawn))
    }

    @Test
    fun thirdPartyCookiesRequireWebsiteStorageConsent() {
        val historyOnly = ConsentPolicy.withCategory(
            ConsentPolicy.necessaryOnly(1000L), ConsentPolicy.Category.BROWSING_HISTORY, true, 1100L
        )
        assertFalse(ConsentPolicy.canAllowThirdPartyCookies(historyOnly))
        val storage = ConsentPolicy.withCategory(
            historyOnly, ConsentPolicy.Category.WEBSITE_STORAGE, true, 1200L
        )
        assertTrue(ConsentPolicy.canAllowThirdPartyCookies(storage))
    }

    @Test
    fun exportContainsAllCategories() {
        val json = PersonalDataExport.build(
            emptyList(), emptyList(), emptyList(), emptyList(),
            JSONObject().put("valid", true), "1.5.1"
        )
        assertEquals("qingzhou-personal-data", json.getString("format"))
        assertEquals("1.5.1", json.getString("app_version"))
        assertTrue(json.getJSONObject("consent").getBoolean("valid"))
    }
}
