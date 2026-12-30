package com.simplegamegen.sudoku.ui.assets

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/**
 * The short cues the toy games play, loaded once for the whole app session.
 *
 * The wav files are packed into the apk uncompressed, so SoundPool can read them straight out of
 * the archive through a file descriptor rather than needing a copy in the cache directory. They are
 * synthesised by tools/sfx/generate_sfx.py, which keeps them free of any licensing question.
 *
 * Overlap is expected: a quick run smashes blocks or answers cards faster than one cue finishes, so
 * the pool holds more streams than there are sounds.
 */
class SoundCues(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    // Loaded ahead of the first tap: a cue fetched on demand would arrive a frame or two late.
    private val ids = CUES.mapValues { (_, file) ->
        runCatching { context.assets.openFd(file).use { pool.load(it, 1) } }.getOrDefault(0)
    }

    /** A block coming apart. Bigger ones play lower, deeper layers ring higher. */
    fun smash(cells: Int, depth: Int = 0) =
        play(SHATTER, (1.10f - 0.07f * (cells - 1) + 0.04f * depth).coerceIn(0.80f, 1.40f))

    /** The hexagon reached the base: the stage is cleared. */
    fun cleared() = play(CLEAR)

    /** A fresh tower has been dealt. */
    fun dealt() = play(STAGE)

    /** A right answer. Quieter than the rest, because a round fires it ten times. */
    fun right() = play(RIGHT)

    /** A miss, or a clock that ran out. Dull rather than harsh. */
    fun wrong() = play(WRONG)

    /** [pitch] stretches the cue, within the range SoundPool accepts. */
    private fun play(name: String, pitch: Float = 1f) {
        val id = ids[name] ?: return
        if (id != 0) pool.play(id, 1f, 1f, 1, 0, pitch.coerceIn(0.5f, 2.0f))
    }

    companion object {
        private const val SHATTER = "shatter"
        private const val CLEAR = "clear"
        private const val STAGE = "stage"
        private const val RIGHT = "right"
        private const val WRONG = "wrong"
        private val CUES = mapOf(
            SHATTER to "sfx/shatter.wav", CLEAR to "sfx/clear.wav", STAGE to "sfx/stage.wav",
            RIGHT to "sfx/right.wav", WRONG to "sfx/wrong.wav",
        )
    }
}
