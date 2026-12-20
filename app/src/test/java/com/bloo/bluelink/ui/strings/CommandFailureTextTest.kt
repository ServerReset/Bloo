package com.bloo.bluelink.ui.strings

import com.bloo.bluelink.data.CommandFailure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The phone's [commandFailureText]: the shared runner's canonical failure sentences mapped by
 * kind to this language's words. English records the canonical sentences themselves; Spanish
 * carries the translations, and anything unrecognized passes through unchanged.
 */
class CommandFailureTextTest {

    @Test fun englishSpeaksTheCanonicalSentences() {
        CommandFailure.entries.forEach { kind ->
            assertEquals(kind.sentence, commandFailureText(kind.sentence, StringsEn), kind.name)
        }
    }

    @Test fun spanishMapsEveryKind() {
        assertEquals("Ya se está enviando eso", commandFailureText(CommandFailure.ALREADY_SENDING.sentence, StringsEs))
        assertEquals(
            "Sin respuesta del vehículo. Puede que lo haya hecho; actualiza para comprobarlo.",
            commandFailureText(CommandFailure.NO_ANSWER.sentence, StringsEs),
        )
        assertEquals("Vehículo no encontrado", commandFailureText(CommandFailure.CAR_NOT_FOUND.sentence, StringsEs))
        assertEquals("Acción desconocida", commandFailureText(CommandFailure.UNKNOWN_ACTION.sentence, StringsEs))
        assertEquals("No se pudo actualizar", commandFailureText(CommandFailure.COULDNT_REFRESH.sentence, StringsEs))
    }

    @Test fun unknownMessagesPassThroughAndNullStaysNull() {
        assertEquals("some other error", commandFailureText("some other error", StringsEs))
        assertEquals("", commandFailureText("", StringsEs))
        assertNull(commandFailureText(null, StringsEs))
    }
}
