package com.music.velvet.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the player looks like. Each does the same things. */
enum class Look { VELVET, VINYL, CASSETTE, LYRICS, MINIMAL, CLASSIC, QUIET, PRINT, FILM }

/** What the app is lettered in. Bengali, Hindi and the rest fall back to the phone's own where a face has none. */
enum class Lettering(
    /** Against the first face: some draw the same size much larger or smaller. */
    val size: Float = 1f,
) { VELVET, ROUND, SHARP, BOOK, HAND, CLEAN, WIDE(.82f), POSTER(1.04f), ELEGANT, RETRO, BUBBLE, SCRIPT(1.18f), TYPE(.9f), PIXEL, PHONE }

/** How dark the page is. [COVER] sinks from the cover's own colour, the rest are plain greys down to pixels that are off. */
enum class Shade { BLACK, MIDNIGHT, CHARCOAL, DIM, COVER }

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

    var shade by mutableStateOf(Shade.COVER)
        private set
    /** Whether the cover still colours what can be pressed, under a plain shade. */
    var coverAccent by mutableStateOf(true)
        private set
    var dimCovers by mutableStateOf(false)
        private set
    /** In [Look.FILM], whether a song without a clip shows its music video. Off until asked for: it costs far more than the song. */
    var filmVideo by mutableStateOf(false)
        private set
    /** Black from nine at night until six, whatever is chosen for the day. */
    var blackAtNight by mutableStateOf(false)
        private set
    private var night by mutableStateOf(false)

    /** The shade to draw in now. */
    val worn: Shade get() = if (blackAtNight && night) Shade.BLACK else shade

    /** Told now and then what [hour] it is. */
    fun clock(hour: Int) { night = hour >= 21 || hour < 6 }

    fun open(read: (String) -> String?, save: (String, String?) -> Unit) {
        this.save = save
        look = Look.entries.firstOrNull { it.name == read(LOOK) } ?: Look.VELVET
        lettering = Lettering.entries.firstOrNull { it.name == read(LETTERING) } ?: Lettering.VELVET
        hue = read(HUE)?.toIntOrNull()?.takeIf { it in 0..359 }
        shade = Shade.entries.firstOrNull { it.name == read(SHADE) } ?: Shade.COVER
        coverAccent = read(ACCENT) != "no"
        dimCovers = read(DIM) == "yes"
        filmVideo = read(FILM) == "yes"
        blackAtNight = read(NIGHT) == "yes"
    }

    fun wear(look: Look) { this.look = look; save(LOOK, look.name) }
    fun wear(lettering: Lettering) { this.lettering = lettering; save(LETTERING, lettering.name) }
    fun paint(hue: Int?) { this.hue = hue; save(HUE, hue?.toString()) }

    fun wear(shade: Shade) { this.shade = shade; save(SHADE, shade.name) }
    fun coverAccent(on: Boolean) { coverAccent = on; save(ACCENT, if (on) null else "no") }
    fun dimCovers(on: Boolean) { dimCovers = on; save(DIM, if (on) "yes" else null) }
    fun filmVideo(on: Boolean) { filmVideo = on; save(FILM, if (on) "yes" else null) }
    fun blackAtNight(on: Boolean) { blackAtNight = on; save(NIGHT, if (on) "yes" else null) }

    private const val SHADE = "velvet_shade"
    private const val ACCENT = "velvet_shade_accent"
    private const val DIM = "velvet_shade_covers"
    private const val NIGHT = "velvet_shade_night"
    private const val FILM = "velvet_film_video"
    private const val LOOK = "velvet_look"
    private const val LETTERING = "velvet_lettering"
    private const val HUE = "velvet_hue"
}
