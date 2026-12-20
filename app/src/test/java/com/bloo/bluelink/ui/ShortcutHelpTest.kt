package com.bloo.bluelink.ui

import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.strings.StringsEs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [shortcutHelp]: the keys the pop-up lists (canonical, matching what `shortcutFor` handles)
 * beside what they do in the active language, in pop-up order.
 */
class ShortcutHelpTest {

    private val keys = listOf(
        "Ctrl + /   or   F1",
        "Ctrl + K   or   Ctrl + F",
        "Ctrl + R   or   F5",
        "Ctrl + PageDown   or   Ctrl + Tab",
        "Ctrl + PageUp   or   Ctrl + Shift + Tab",
        "Ctrl + 1 to 9",
        "Ctrl + ,",
        "Ctrl + L",
        "Ctrl + Shift + U",
        "Ctrl + Shift + C",
        "Esc",
    )

    @Test fun helpListsEveryShortcutInEnglish() {
        val help = shortcutHelp(StringsEn)
        assertEquals(keys, help.map { it.first })
        assertEquals(
            listOf(
                "Show these shortcuts",
                "Search settings",
                "Refresh the car",
                "Next car",
                "Previous car",
                "Go to that car",
                "Open settings",
                "Lock the car",
                "Unlock the car",
                "Start or stop the climate",
                "Go back or close",
            ),
            help.map { it.second },
        )
    }

    @Test fun helpListsEveryShortcutInSpanish() {
        val help = shortcutHelp(StringsEs)
        assertEquals(keys, help.map { it.first })
        assertEquals(
            listOf(
                "Mostrar estos atajos",
                "Buscar en ajustes",
                "Actualizar el vehículo",
                "Vehículo siguiente",
                "Vehículo anterior",
                "Ir a ese vehículo",
                "Abrir ajustes",
                "Bloquear el vehículo",
                "Desbloquear el vehículo",
                "Iniciar o detener la climatización",
                "Volver o cerrar",
            ),
            help.map { it.second },
        )
    }
}
