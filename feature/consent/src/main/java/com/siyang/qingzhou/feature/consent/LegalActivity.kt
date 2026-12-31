// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.consent

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassToolbar
import com.siyang.qingzhou.core.privacy.PrivacyNotice

/** Displays the full GDPR notice or the bundled GPL-3.0 license text inside the app. */
class LegalActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_legal)
        AdaptiveWindow.apply(this, findViewById(R.id.root))
        AdaptiveWindow.constrainContentWidth(findViewById(R.id.legal_container), AdaptiveWindow.profileOf(this))

        val doc = intent.getStringExtra(EXTRA_DOC) ?: DOC_NOTICE
        findViewById<GlassToolbar>(R.id.toolbar)?.apply {
            setTitle(getString(if (doc == DOC_LICENSE) R.string.legal_license_title else R.string.legal_notice_title))
            setNavigationOnClickListener { finish() }
        }
        findViewById<TextView>(R.id.legal_heading)?.text =
            getString(if (doc == DOC_LICENSE) R.string.legal_license_heading else R.string.legal_notice_heading)
        findViewById<TextView>(R.id.legal_link)?.text =
            if (doc == DOC_LICENSE) PrivacyNotice.SOURCE_REPOSITORY else PrivacyNotice.CONTACT_URL
        findViewById<TextView>(R.id.legal_text)?.text =
            if (doc == DOC_LICENSE) readLicense() else PrivacyNotice.NOTICE_TEXT
        findViewById<GlassButton>(R.id.btn_legal_back)?.setOnClickListener { finish() }
    }

    private fun readLicense(): String = try {
        assets.open("LICENSE-GPL-3.0.txt").bufferedReader().use { it.readText() }
    } catch (_: Exception) {
        getString(R.string.legal_license_missing, PrivacyNotice.SOURCE_REPOSITORY)
    }

    companion object {
        const val EXTRA_DOC = "extra_legal_doc"
        const val DOC_NOTICE = "notice"
        const val DOC_LICENSE = "license"

        fun intent(context: Context, doc: String): Intent =
            Intent(context, LegalActivity::class.java).putExtra(EXTRA_DOC, doc)
    }
}
