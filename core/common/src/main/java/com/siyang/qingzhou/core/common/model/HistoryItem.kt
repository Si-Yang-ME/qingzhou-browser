// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common.model

/** A history entry. Pure data object. */
data class HistoryItem(
    val id: Long = 0L,
    val title: String = "",
    val url: String = "",
    val visitedAt: Long = 0L,
    val visitCount: Int = 0
)
