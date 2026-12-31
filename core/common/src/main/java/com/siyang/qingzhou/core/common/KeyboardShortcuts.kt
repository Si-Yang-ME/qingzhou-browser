// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

/**
 * 1.3.0: desktop/tablet keyboard shortcuts, isolated from the Activity so the mapping
 * can be verified by unit tests. Constants mirror android.view.KeyEvent values.
 */
object KeyboardShortcuts {

    const val KEYCODE_DPAD_LEFT = 21
    const val KEYCODE_DPAD_RIGHT = 22
    const val KEYCODE_L = 27
    const val KEYCODE_T = 29
    const val KEYCODE_R = 30
    const val KEYCODE_F = 31
    const val KEYCODE_W = 51
    const val KEYCODE_ESCAPE = 111

    enum class Action {
        NONE,
        NEW_TAB,
        CLOSE_TAB,
        FOCUS_ADDRESS,
        FIND,
        RELOAD,
        BACK,
        FORWARD,
        ESCAPE
    }

    @JvmStatic
    fun resolve(
        keyCode: Int,
        ctrlPressed: Boolean,
        altPressed: Boolean,
        shiftPressed: Boolean,
        metaPressed: Boolean = false
    ): Action {
        val modifier = ctrlPressed || metaPressed
        if (keyCode == KEYCODE_ESCAPE && !modifier && !altPressed) return Action.ESCAPE
        if (altPressed && !modifier) {
            return when (keyCode) {
                KEYCODE_DPAD_LEFT -> Action.BACK
                KEYCODE_DPAD_RIGHT -> Action.FORWARD
                else -> Action.NONE
            }
        }
        if (!modifier || altPressed) return Action.NONE
        return when (keyCode) {
            KEYCODE_T -> if (!shiftPressed) Action.NEW_TAB else Action.NONE
            KEYCODE_W -> Action.CLOSE_TAB
            KEYCODE_L -> Action.FOCUS_ADDRESS
            KEYCODE_F -> Action.FIND
            KEYCODE_R -> Action.RELOAD
            KEYCODE_DPAD_LEFT -> Action.BACK
            KEYCODE_DPAD_RIGHT -> Action.FORWARD
            else -> Action.NONE
        }
    }
}
