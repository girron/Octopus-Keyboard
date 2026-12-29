// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.internal.keyboard_parser

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyData
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyLabel
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.TextKeyData
import org.junit.Assert.assertEquals
import org.junit.Test

class OctopusShortcutsTest {
    private fun row(width: Float = 0f) = mutableListOf<KeyData>(
        TextKeyData(label = "/"), TextKeyData(label = KeyLabel.SPACE, width = width),
        TextKeyData(label = KeyLabel.PERIOD), TextKeyData(label = KeyLabel.ACTION)
    )

    @Test fun independentOptionsPreserveBrowserKeysAndSpace() {
        for (globe in listOf(false, true)) for (clip in listOf(false, true)) {
            val keys = row()
            val original = keys.toList()
            repeat(2) { addOctopusShortcuts(keys, globe, clip, false) }
            val expected = listOfNotNull(
                KeyCode.SYSTEM_INPUT_METHOD_PICKER.takeIf { globe },
                KeyCode.CLIPBOARD.takeIf { clip }
            )
            assertEquals(expected, keys.subList(1, keys.size - 3).map { it.code })
            assertEquals(original, listOf(keys.first()) + keys.takeLast(3))
        }
    }

    @Test fun passwordKeepsOnlyPickerAndReusesLanguageSlot() {
        val keys = row()
        keys.add(1, TextKeyData(label = KeyLabel.LANGUAGE_SWITCH, width = 0.09f))
        addOctopusShortcuts(keys, true, true, true)
        assertEquals(5, keys.size)
        assertEquals(KeyCode.SYSTEM_INPUT_METHOD_PICKER, keys[1].code)
        assertEquals(0.09f, keys[1].width, 0f)
    }

    @Test fun defaultGlobeWorksWithoutSystemNavigationOrLanguageKey() {
        val keys = row()
        addOctopusShortcuts(keys, helium314.keyboard.latin.settings.Settings.DEFAULT_OCTOPUS_GLOBE,
            clipboard = false, password = false)
        assertEquals(KeyCode.SYSTEM_INPUT_METHOD_PICKER, keys[1].code)
        assertEquals(KeyLabel.SPACE, keys[2].label)
    }

    @Test fun globeOptOutKeepsOriginalLanguageAction() {
        val keys = row()
        val language = TextKeyData(label = KeyLabel.LANGUAGE_SWITCH, width = 0.09f)
        keys.add(1, language)
        addOctopusShortcuts(keys, globe = false, clipboard = true, password = false)
        assertEquals(language, keys[1])
        assertEquals(KeyCode.CLIPBOARD, keys[2].code)
    }

    @Test fun customLayoutsWithoutFlexibleSpaceStayIntact() {
        for (keys in listOf(row(0.4f), row().apply { removeAt(1) })) {
            val original = keys.toList()
            addOctopusShortcuts(keys, true, true, false)
            assertEquals(original, keys)
        }
    }
}
