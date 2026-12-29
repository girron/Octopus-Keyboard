// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.internal.keyboard_parser

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyData
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyLabel
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyType
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.TextKeyData

/** Only use space surrendered by an expanding spacebar. Preserve custom fixed rows. */
internal fun addOctopusShortcuts(
    row: MutableList<KeyData>, globe: Boolean, clipboard: Boolean, password: Boolean,
) {
    if (!globe && !clipboard) return
    var space = row.indexOfFirst { it.label == KeyLabel.SPACE && it.width <= 0 }
    if (space < 0) return
    if (globe && row.none { it.code == KeyCode.SYSTEM_INPUT_METHOD_PICKER }) {
        val language = row.indexOfFirst {
            it.label == KeyLabel.LANGUAGE_SWITCH || it.code == KeyCode.LANGUAGE_SWITCH
        }
        val picker = TextKeyData(type = KeyType.FUNCTION, label = "!icon/language_switch_key",
            code = KeyCode.SYSTEM_INPUT_METHOD_PICKER)
        if (language >= 0) row[language] = picker.copy(newWidth = row[language].width)
        else row.add(space++, picker)
    }
    if (clipboard && !password && row.none { it.code == KeyCode.CLIPBOARD || it.label == "clipboard" }) {
        row.add(space, TextKeyData(type = KeyType.FUNCTION, label = "!icon/clipboard",
            code = KeyCode.CLIPBOARD))
    }
}
