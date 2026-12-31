// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common.model

/** A saved bookmark or reading-list entry. Pure data object. */
data class Bookmark(
    val id: Long = 0L,
    val title: String = "",
    val url: String = "",
    val createdAt: Long = 0L
)
