// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** 1.3.0: desktop/tablet keyboard shortcut mapping. */
class KeyboardShortcutsTest {

    @Test
    fun resolvesCtrlAndMetaShortcuts() {
        assertEquals(KeyboardShortcuts.Action.NEW_TAB,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_T, true, false, false))
        assertEquals(KeyboardShortcuts.Action.CLOSE_TAB,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_W, true, false, false))
        assertEquals(KeyboardShortcuts.Action.FOCUS_ADDRESS,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_L, false, false, false, true))
        assertEquals(KeyboardShortcuts.Action.FIND,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_F, true, false, false))
        assertEquals(KeyboardShortcuts.Action.RELOAD,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_R, true, false, false))
        assertEquals(KeyboardShortcuts.Action.NONE,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_T, true, false, true))
    }

    @Test
    fun resolvesNavigationAndEscape() {
        assertEquals(KeyboardShortcuts.Action.BACK,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_DPAD_LEFT, false, true, false))
        assertEquals(KeyboardShortcuts.Action.FORWARD,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_DPAD_RIGHT, true, false, false))
        assertEquals(KeyboardShortcuts.Action.ESCAPE,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_ESCAPE, false, false, false))
        assertEquals(KeyboardShortcuts.Action.NONE,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_T, false, false, false))
        assertEquals(KeyboardShortcuts.Action.NONE,
            KeyboardShortcuts.resolve(KeyboardShortcuts.KEYCODE_F, true, true, false))
    }
}
