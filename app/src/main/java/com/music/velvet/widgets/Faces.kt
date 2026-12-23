package com.music.velvet.widgets

import android.graphics.Bitmap
import com.music.velvet.widgets.Pen.Companion.fade
import com.music.velvet.widgets.Pen.Companion.lit
import com.music.velvet.widgets.Pen.Companion.mix

// What each widget looks like. Everything here only draws: what there is to show is found in Widgets.

private const val WHITE = -1
private val PAPER = 0xFFFFF3C9.toInt()
private val INK = 0xFF33260A.toInt()

/** The words these use, which come from the app's strings. */
internal class Says(
    val play: String, val pause: String, val next: String, val previous: String, val open: String, val nothing: String,
    val noWords: String, val moment: String, val momentAsk: String, val focus: String, val focusIdle: String,
    val playAll: String, val pick: String, val today: String, val todayNone: String, val week: String, val mostly: (String) -> String, val weekNone: String,
)

/** What is playing, or was last. */
internal class Now(val title: String, val artist: String, val art: Bitmap?, val dye: Dye, val playing: Boolean, val before: Boolean, val after: Boolean, val any: Boolean)

private fun Pen.play(now: Now, says: Says, x: Float, y: Float, size: Float, corner: Float, fill: Int, ink: Int, glyph: Float) {
    block(x - size / 2, y - size / 2, size, size, corner, fill)
    glyph(if (now.playing) Pen.PAUSE else Pen.PLAY, x, y, glyph, ink)
    val reach = size.coerceAtLeast(48f)
    press(x - reach / 2, y - reach / 2, reach, reach, Tap.Toggle, if (now.playing) says.pause else says.play)
}

private fun Pen.skips(now: Now, says: Says, x: Float, y: Float, away: Float, size: Float, ink: Int) {
    glyph(Pen.PREVIOUS, x - away, y, size, if (now.before) ink else fade(ink, .35f))
    glyph(Pen.NEXT, x + away, y, size, if (now.after) ink else fade(ink, .35f))
    press(x - away - 23f, y - 24f, 46f, 48f, Tap.Previous, says.previous)
    press(x + away - 23f, y - 24f, 46f, 48f, Tap.Next, says.next)
}

private fun Now.name(says: Says) = title.ifEmpty { says.nothing }

/** A record coming out of the edge, its name and its buttons beside it. */
internal fun Pen.vinyl(now: Now, says: Says) {
    val d = now.dye
    cut(0f, 0f, w, h, 36f) {
        block(0f, 0f, w, h, 0f, mix(d.deep, d.mid, .42f))
        val r = (h * .64f).coerceAtMost(w * .36f)
        val cx = minOf(h * .37f, w * .5f - r - 14f)
        record(now.art, cx, h / 2, r, r * .44f, d, hole = true)
        val x = cx + r + (w * .05f).coerceIn(12f, 22f)
        val room = w - x - 18f
        var y = (h - 118f) / 2
        y = line(now.name(says), x, y, 22f, letters.bold, WHITE, room)
        y = line(now.artist, x, y, 16f, letters.regular, d.accent, room) + 14f
        val away = (room / 2 - 15f).coerceIn(38f, 58f)
        val mid = x + away + 15f
        play(now, says, mid, y + 27f, 54f, 20f, d.accent, d.deep, 33f)
        skips(now, says, mid, y + 27f, away, 32f, WHITE)
    }
}

/** A tape, in the cover's colours, with the name written on its label. */
internal fun Pen.cassette(now: Now, says: Says) {
    val k = (h / 204f).coerceIn(.62f, 1.15f)
    val shell = mix(0xFFF0E6D2.toInt(), now.dye.accent, .42f)
    val label = lit(now.dye.mid, .43f, .5f)
    val ink = mix(now.dye.deep, 0xFF000000.toInt(), .1f)
    block(0f, 0f, w, h, 28f, mix(shell, ink, .12f))
    block(2.5f, 2.5f, w - 5f, h - 5f, 26f, shell)
    val tall = 58f * k
    var y = (h - (58f + 11f + 60f + 5f + 44f) * k) / 2
    block(20f, y, w - 40f, tall, 13f, label)
    line(now.name(says), 36f, y + 7f * k, 25f * k, letters.hand, WHITE, w - 72f)
    line(now.artist, 36f, y + 34f * k, 14f * k, letters.semi, fade(WHITE, .86f), w - 72f)
    y += tall + 11f * k
    val high = 60f * k
    val wide = (w - 124f).coerceIn(150f, 260f)
    val left = (w - wide) / 2
    block(left, y, wide, high, high / 2, ink)
    block(w / 2 - 34f * k, y + 14f * k, 68f * k, 32f * k, 6f, mix(ink, 0xFF000000.toInt(), .6f))
    for (x in listOf(left + high / 2, left + wide - high / 2)) {
        val r = 22f * k
        circle(x, y + high / 2, r, shell)
        circle(x, y + high / 2, r * .68f, ink)
        for (i in 0 until 6) { val a = i * Math.PI / 3; circle(x + (r * .5f * Math.cos(a)).toFloat(), y + high / 2 + (r * .5f * Math.sin(a)).toFloat(), r * .12f, shell) }
    }
    y += high + 5f * k + 22f * k
    glyph(if (now.playing) Pen.PAUSE else Pen.PLAY, w / 2, y, 33f * k, ink)
    press(w / 2 - 28f, y - 24f, 56f, 48f, Tap.Toggle, if (now.playing) says.pause else says.play)
    skips(now, says, w / 2, y, 62f * k, 31f * k, ink)
}

/** The cover and nothing round it. */
internal fun Pen.cover(now: Now, says: Says) = cut(0f, 0f, w, h, 34f) {
    picture(now.art, 0f, 0f, w, h, 0f, now.dye.mid)
    shade(0f, h * .4f, w, h * .6f, 0, fade(now.dye.deep, .94f))
    line(now.name(says), 16f, h - 53f, 18f, letters.bold, WHITE, w - 32f)
    line(now.artist, 16f, h - 31f, 14f, letters.regular, fade(WHITE, .84f), w - 32f)
    play(now, says, w - 37f, 37f, 48f, 18f, mix(now.dye.accent, WHITE, .35f), now.dye.deep, 29f)
}

/** A whole record, with Play for its middle. */
internal fun Pen.record(now: Now, says: Says) {
    val r = minOf(w, h) / 2 - 7f
    record(now.art, w / 2, h / 2 - 2f, r, r * .54f, now.dye, hole = false)
    play(now, says, w / 2, h / 2 - 2f, r * .62f, r, now.dye.accent, now.dye.deep, r * .37f)
}

/** One row: the cover, the name, the buttons. */
internal fun Pen.strip(now: Now, says: Says) {
    val tall = h.coerceAtMost(92f)
    val top = (h - tall) / 2
    val mid = h / 2
    block(0f, top, w, tall, 32f, mix(now.dye.deep, now.dye.mid, .45f))
    val art = tall - 26f
    picture(now.art, 13f, mid - art / 2, art, art, 17f, now.dye.lift)
    val away = if (w < 300f) 40f else 46f
    val at = w - away - 31f
    val x = art + 26f
    val room = at - away - 24f - x
    line(now.name(says), x, mid - 21f, 18f, letters.bold, WHITE, room)
    line(now.artist, x, mid + 2f, 14f, letters.regular, fade(WHITE, .66f), room)
    play(now, says, at, mid, 48f, 24f, now.dye.accent, now.dye.deep, 29f)
    skips(now, says, at, mid, away, 29f, WHITE)
}

/** The line being sung, between the one before and the one after. */
internal class Sung(val before: String, val line: String, val after: String)

internal fun Pen.words(now: Now, sung: Sung?, says: Says) {
    block(0f, 0f, w, h, 34f, now.dye.mid)
    val room = w - 48f
    val line = sung?.line ?: now.name(says)
    val big = if (h < 120f) 21f else 25f
    val twice = h >= 150f && wide(line, big, letters.heavy) > room
    var y = (h - (20f + 8f + big * 1.18f * (if (twice) 2 else 1) + 8f + 20f)) / 2
    val soft = fade(WHITE, .46f)
    line(sung?.before ?: now.artist, 24f, y, 16f, letters.semi, soft, room)
    y = words(line, 24f, y + 28f, big, big * .7f, letters.heavy, WHITE, room, if (twice) 2 else 1, 1.16f) + 7f
    line(sung?.after ?: if (now.any) says.noWords else "", 24f, y, 16f, letters.semi, soft, room - 46f)
    if (h >= 130f) picture(now.art, w - 54f, h - 50f, 34f, 34f, 11f, now.dye.lift)
    if (now.any) press(w - 66f, h - 62f, 66f, 62f, Tap.Toggle, if (now.playing) says.pause else says.play)
}

/** A note and the song it was left with. */
internal class Pinned(val text: String, val title: String, val day: String, val art: Bitmap?, val time: Long)

internal fun Pen.moment(note: Pinned?, says: Says) {
    for (i in 4 downTo 1) block(3f - i * .5f, 14f + i, w - 6f + i, h - 20f + i * .6f, 6f, 0x10000000)
    block(3f, 12f, w - 6f, h - 18f, 5f, PAPER)
    block(w / 2 - 37f, 3f, 74f, 22f, 1f, 0xD9E6D595.toInt())
    val foot = h - 6f - 13f - 34f
    val room = w - 38f
    val lines = ((foot - 44f) / 22f).toInt().coerceIn(1, 7)
    words(note?.text ?: says.momentAsk, 19f, 33f, 23f, 17f, letters.hand, if (note == null) fade(INK, .62f) else INK, room, lines, 1.16f)
    if (note == null) {
        line(says.moment, 19f, foot + 10f, 15f, letters.bold, INK, room)
        return press(0f, 0f, w, h, Tap.Go(Doorway.MOMENT), says.moment)
    }
    picture(note.art, 18f, foot, 34f, 34f, 10f, 0xFFE6D595.toInt())
    line(note.title, 60f, foot + 1f, 13.5f, letters.bold, INK, w - 76f)
    line(note.day, 60f, foot + 17f, 12.5f, letters.regular, fade(INK, .6f), w - 76f)
    press(0f, 0f, w, h, Tap.Do(WidgetTaps.MOMENT, note.time.toString()), "${says.play}, ${note.title}")
}

/** How much of a focus timer is left, from 1 to 0. Null while none is running; the digits are the launcher's own clock, laid over this. */
internal fun Pen.focus(left: Float?, dye: Dye, says: Says) {
    block(0f, 0f, w, h, 34f, mix(dye.deep, dye.mid, .62f))
    val r = ((minOf(w, h - 26f)) / 2 - 17f).coerceAtLeast(20f)
    val y = (h - 24f) / 2 + 2f
    ring(w / 2, y, r, fade(WHITE, .13f), 10f)
    if (left != null) arc(w / 2, y, r, left.coerceIn(.004f, 1f), dye.accent, 10f)
    else { arc(w / 2, y, r, .25f, fade(dye.accent, .5f), 10f); glyph(Pen.PLAY, w / 2 + 1f, y, r * .95f, dye.accent) }
    line(if (left == null) says.focusIdle else says.focus, w / 2, h - 29f, 14f, letters.semi, mix(dye.accent, WHITE, .2f), w - 24f, middle = true)
    press(0f, 0f, w, h, if (left == null) Tap.Do(WidgetTaps.FOCUS) else Tap.Go(Doorway.FOCUS), says.focus)
}

/** A playlist's first covers, each a tap from playing. */
internal class Shelf(val title: String, val songs: List<Pair<String, Bitmap?>>)

internal fun Pen.shelf(shelf: Shelf, widget: Int, dye: Dye, says: Says) {
    block(0f, 0f, w, h, 34f, mix(dye.deep, dye.mid, .3f))
    val all = wide(says.playAll, 14f, letters.semi)
    val rows = if (h >= 190f) 2 else 1
    val across = if (w < 270f) 4 else 5
    val gap = 9f
    val size = minOf((w - 36f - gap * (across - 1)) / across, (h - 58f - gap * (rows - 1)) / rows)
    val spread = if (across == 1) 0f else (w - 36f - size * across) / (across - 1)
    var y = (h - (31f + size * rows + gap * (rows - 1))) / 2
    line(shelf.title, 18f, y, 16.5f, letters.bold, WHITE, w - 54f - all)
    press(0f, 0f, w - 40f - all, y + 30f, Tap.Do(WidgetTaps.PICK, "$widget"), says.pick)
    if (shelf.songs.isEmpty()) { line(says.pick, 18f, y + 38f, 15f, letters.regular, fade(WHITE, .7f), w - 36f); return }
    line(says.playAll, w - 18f - all, y + 1f, 14f, letters.semi, dye.accent, all + 2f)
    press(w - 36f - all, 0f, all + 36f, y + 30f, Tap.Do(WidgetTaps.SHELF, "$widget/0"), says.playAll)
    y += 31f
    shelf.songs.take(rows * across).forEachIndexed { i, (name, art) ->
        val x = 18f + (i % across) * (size + spread)
        val top = y + (i / across) * (size + gap)
        picture(art, x, top, size, size, size * .3f, dye.lift)
        press(x - spread / 2, top, size + spread, size + 4f, Tap.Do(WidgetTaps.SHELF, "$widget/$i"), "${says.play}, $name")
    }
}

/** One song a day that hasn't been played here before. */
internal fun Pen.today(title: String?, artist: String, art: Bitmap?, dye: Dye, says: Says) = cut(0f, 0f, w, h, 34f) {
    block(0f, 0f, w, h, 0f, lit(dye.mid, .25f, .4f))
    val high = (h - 76f).coerceAtLeast(h * .45f)
    picture(art, 0f, 0f, w, high, 0f, dye.lift)
    var y = high + 8f
    y = line(says.today, 16f, y, 13f, letters.semi, dye.accent, w - 32f) + 1f
    if (title == null) { words(says.todayNone, 16f, y, 14f, 12f, letters.regular, fade(WHITE, .8f), w - 32f, 2); return@cut }
    y = line(title, 16f, y, 18f, letters.bold, WHITE, w - 32f)
    line(artist, 16f, y - 1f, 14f, letters.regular, fade(WHITE, .74f), w - 32f)
    press(0f, 0f, w, h, Tap.Do(WidgetTaps.TODAY), "${says.play}, $title")
}

/** The last seven days: how long, which days, and who most of all. */
internal fun Pen.week(days: List<Long>, artist: String?, dye: Dye, says: Says) {
    val ground = mix(dye.accent, WHITE, .3f)
    val ink = lit(dye.mid, .11f, .4f)
    val bar = lit(dye.mid, .33f, .5f)
    block(0f, 0f, w, h, 34f, ground)
    val minutes = days.sum() / 60_000
    var y = ((h - 140f) / 2).coerceAtLeast(12f)
    y = line(says.week, 18f, y, 14f, letters.semi, fade(ink, .66f), w - 36f)
    y = line(if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m", 18f, y - 2f, 33f, letters.heavy, ink, w - 36f) + 5f
    val high = (h - y - 40f).coerceIn(20f, 90f)
    val gap = 6f
    val wide = (w - 36f - gap * 6) / 7
    val most = days.max().coerceAtLeast(1L)
    val best = days.indexOf(days.max())
    days.forEachIndexed { i, ms ->
        val tall = (high * ms / most).coerceAtLeast(5f)
        block(18f + i * (wide + gap), y + high - tall, wide, tall, minOf(5f, wide / 2), if (i == best && minutes > 0) bar else fade(bar, .34f))
    }
    line(if (artist == null) says.weekNone else says.mostly(artist), 18f, y + high + 8f, 14f, letters.bold, ink, w - 36f)
    press(0f, 0f, w, h, Tap.Go(Doorway.REPLAY), says.week)
}

/** One thing, one tap. */
internal fun Pen.button(glyph: android.graphics.Path, name: String, fill: Int, ink: Int, tap: Tap) {
    val two = name.length > 11 && ' ' in name
    val under = if (two) 33f else 18f
    val size = minOf(w - 8f, h - under - 8f, 72f).coerceAtLeast(30f)
    val top = (h - size - 5f - under) / 2
    block((w - size) / 2, top, size, size, size * .37f, fill)
    glyph(glyph, w / 2, top + size / 2, size * .52f, ink)
    // Broken near its middle, as a name under an icon is.
    val at = if (two) name.indices.filter { name[it] == ' ' }.minBy { kotlin.math.abs(it - name.length / 2) } else -1
    val lines = if (at < 0) listOf(name) else listOf(name.take(at), name.drop(at + 1))
    lines.forEachIndexed { i, text ->
        val y = top + size + 5f + i * 14.5f
        line(text, w / 2, y + .8f, 12.5f, letters.semi, 0x66000000, w, middle = true)
        line(text, w / 2, y, 12.5f, letters.semi, WHITE, w, middle = true)
    }
    press(0f, 0f, w, h, tap, name)
}
