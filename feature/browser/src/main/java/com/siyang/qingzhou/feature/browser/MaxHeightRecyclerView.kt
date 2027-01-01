// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.content.Context
import android.util.AttributeSet
import androidx.recyclerview.widget.RecyclerView
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.UiUtils

/** Caps the tab list height so the self-drawn sheet never covers the whole screen. */
class MaxHeightRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : RecyclerView(context, attrs) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val maxHeight = UiUtils.dp(context, (AdaptiveWindow.metricsOf(context).heightDp * 0.46f)
            .coerceAtLeast(180f))
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST))
    }
}
