package io.github.motzarello.lumino.led

/** Zone illuminate. */
enum class LedZone(val code: String) {
    LOGO("01"),
    TRAIL("02"),
    BOTH("01_02"),
}

/**
 * Solo effetti e colori accesi davvero sul tablet, oppure offerti da Light Strip.
 * Un codice senza file di effetto nel firmware lascia i LED spenti.
 */
enum class LedEffect(val code: String) {
    STEADY("002"),
}

enum class LedColor(val code: String) {
    // Assenti da Light Strip, provati sul dispositivo.
    RED("001"),
    PINK("002"),
    ORANGE("003"),

    // Offerti da Light Strip. Nel firmware 004 si chiama YELLOW, ma qui è un azzurro.
    AZURE("004"),
    GREEN("005"),
    CYAN("006"),
    BLUE("007"),
    PURPLE("008"),
}

/**
 * Configurazione dei LED nel formato del sistema: zona + effetto + colore, per esempio "01_02002001".
 *
 * Il servizio di sistema converte la stringa in un numero senza gestire gli errori: un testo malformato
 * può mandare in crash system_server. Per questo il codice nasce solo da enum, mai da testo libero.
 */
data class LedCode(val zone: LedZone, val effect: LedEffect, val color: LedColor) {
    fun toConfig(): String = zone.code + effect.code + color.code
}

/** Stato richiesto da un profilo. */
sealed interface LedState {
    data object Off : LedState
    data class On(val code: LedCode) : LedState
}
