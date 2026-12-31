// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.consent

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassSwitch
import com.siyang.qingzhou.core.design.GlassToolbar
import com.siyang.qingzhou.core.privacy.Consent
import com.siyang.qingzhou.core.privacy.ConsentPolicy
import com.siyang.qingzhou.core.privacy.ConsentStore

/**
 * Explicit, granular consent screen shown before any optional processing starts (GDPR Art. 7,
 * ePrivacy Art. 5(3)) and reusable from Settings for withdrawal (Art. 7(3)).
 */
class ConsentActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var store: ConsentStore
    private var editing = false
    private val choices = mutableMapOf<ConsentPolicy.Category, Boolean>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_consent)
        AdaptiveWindow.apply(this, findViewById(R.id.root))
        AdaptiveWindow.constrainContentWidth(findViewById(R.id.consent_container), AdaptiveWindow.profileOf(this))

        prefs = Prefs(this)
        store = ConsentStore(this)
        val existing = store.get()
        editing = ConsentPolicy.isValid(existing)
        val current = if (editing) existing!! else Consent.defaults()

        choices[ConsentPolicy.Category.WEBSITE_STORAGE] = current.websiteStorage
        choices[ConsentPolicy.Category.BROWSING_HISTORY] = current.browsingHistory
        choices[ConsentPolicy.Category.UPDATE_CHECKS] = current.updateChecks
        choices[ConsentPolicy.Category.NOTIFICATIONS] = current.notifications

        findViewById<GlassToolbar>(R.id.toolbar)?.setNavigationOnClickListener { acceptNecessaryOnly() }
        bindCategory(
            R.id.row_consent_storage, R.id.switch_consent_storage,
            ConsentPolicy.Category.WEBSITE_STORAGE, current.websiteStorage
        )
        bindCategory(
            R.id.row_consent_history, R.id.switch_consent_history,
            ConsentPolicy.Category.BROWSING_HISTORY, current.browsingHistory
        )
        bindCategory(
            R.id.row_consent_updates, R.id.switch_consent_updates,
            ConsentPolicy.Category.UPDATE_CHECKS, current.updateChecks
        )
        bindCategory(
            R.id.row_consent_notifications, R.id.switch_consent_notifications,
            ConsentPolicy.Category.NOTIFICATIONS, current.notifications
        )

        findViewById<GlassButton>(R.id.btn_save_choice)?.setOnClickListener { saveCurrentChoices() }
        findViewById<GlassButton>(R.id.btn_necessary_only)?.setOnClickListener { acceptNecessaryOnly() }
        findViewById<GlassButton>(R.id.btn_accept_all)?.setOnClickListener { acceptAll() }
        findViewById<GlassButton>(R.id.btn_view_notice)?.setOnClickListener {
            startActivity(LegalActivity.intent(this, LegalActivity.DOC_NOTICE))
        }
        findViewById<GlassButton>(R.id.btn_view_license)?.setOnClickListener {
            startActivity(LegalActivity.intent(this, LegalActivity.DOC_LICENSE))
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Never allow silently bypassing the consent gate; "necessary only" is an equally
                // easy refusal path (GDPR Art. 7(4)).
                if (editing) finish() else acceptNecessaryOnly()
            }
        })
    }

    private fun bindCategory(rowId: Int, switchId: Int, category: ConsentPolicy.Category, initial: Boolean) {
        val toggle = findViewById<GlassSwitch>(switchId) ?: return
        toggle.isChecked = initial
        toggle.setOnCheckedChangeListener { _, checked -> choices[category] = checked }
        findViewById<View>(rowId)?.setOnClickListener { toggle.toggle() }
    }

    private fun commit(consent: Consent) {
        store.save(consent)
        prefs.syncConsent()
        setResult(RESULT_OK)
        finish()
    }

    private fun acceptNecessaryOnly() {
        commit(ConsentPolicy.necessaryOnly(System.currentTimeMillis()))
    }

    private fun acceptAll() {
        commit(ConsentPolicy.acceptAll(System.currentTimeMillis()))
    }

    private fun saveCurrentChoices() {
        commit(
            Consent(
                policyVersion = Consent.POLICY_VERSION,
                decidedAtMillis = System.currentTimeMillis(),
                websiteStorage = choices[ConsentPolicy.Category.WEBSITE_STORAGE] == true,
                browsingHistory = choices[ConsentPolicy.Category.BROWSING_HISTORY] == true,
                updateChecks = choices[ConsentPolicy.Category.UPDATE_CHECKS] == true,
                notifications = choices[ConsentPolicy.Category.NOTIFICATIONS] == true
            )
        )
    }

    companion object {
        fun intent(context: android.content.Context): Intent =
            Intent(context, ConsentActivity::class.java)
    }
}
