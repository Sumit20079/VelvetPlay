package com.music.velvet.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the player looks like. Each does the same things. */
enum class Look { VELVET, VINYL, CASSETTE, LYRICS, MINIMAL, CLASSIC, QUIET, PRINT }

/** What the app is lettered in. Bengali, Hindi and the rest fall back to the phone's own where a face has none. */
enum class Lettering { VELVET, ROUND, SHARP, BOOK, HAND, PHONE }

/** How the listener has dressed the app. The phone hands over what was chosen last time with [open]. */
object Style {
    private var save: (key: String, value: String?) -> Unit = { _, _ -> }

    var look by mutableStateOf(Look.VELVET)
        private set
    var lettering by mutableStateOf(Lettering.VELVET)
        private set
    /** A place on the colour wheel worn by everything, or null to follow each cover. */
    var hue by mutableStateOf<Int?>(null)
        private set

    fun open(read: (String) -> String?, save: (String, String?) -> Unit) {
        this.save = save
        look = Look.entries.firstOrNull { it.name == read(LOOK) } ?: Look.VELVET
        lettering = Lettering.entries.firstOrNull { it.name == read(LETTERING) } ?: Lettering.VELVET
        hue = read(HUE)?.toIntOrNull()?.takeIf { it in 0..359 }
    }

    fun wear(look: Look) { this.look = look; save(LOOK, look.name) }
    fun wear(lettering: Lettering) { this.lettering = lettering; save(LETTERING, lettering.name) }
    fun paint(hue: Int?) { this.hue = hue; save(HUE, hue?.toString()) }

    private const val LOOK = "velvet_look"
    private const val LETTERING = "velvet_lettering"
    private const val HUE = "velvet_hue"
}
