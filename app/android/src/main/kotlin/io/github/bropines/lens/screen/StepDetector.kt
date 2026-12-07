package io.github.bropines.lens.screen

import kotlin.math.abs

/*
 * The game mode's trigger. A game's screen hardly ever rests: characters breathe, water ripples,
 * particles drift, so waiting for stillness (the live mode) waits forever, and translating on
 * every change would send a request per frame. What matters there is a step: a sizeable part of
 * the screen that changes and then holds, like a dialogue box popping up or its next line.
 *
 * Each sample remembers its value as of the last translation (or as first seen at rest). A sample
 * counts as stepped when it now holds still at another value. Samples that never hold still, the
 * animated ones, never count either way. Plain Kotlin with the clock passed in, for unit tests.
 */
internal class StepDetector(
    /** How long a sample must hold its new value to count: a flash or a passing sprite does not. */
    private val holdMs: Long = HOLD_MS,
    /** How many samples must have stepped: a cursor or a score ticking is not a new box. */
    private val stepCells: Int = STEP_CELLS,
    /** The least time between two triggers, so one change cannot fire twice. */
    private val cooldownMs: Long = COOLDOWN_MS,
) {
    private var previous: Signature? = null
    private var changedAt = LongArray(0)
    private var baseline = ByteArray(0)
    private var known = BooleanArray(0)
    private var lastFire = Long.MIN_VALUE / 2

    /** How many samples have stepped since the last trigger, for logs and tests. */
    var stepped = 0
        private set

    /** Feeds a frame; true when a new thing has appeared and stayed, and a translation is due. */
    fun feed(frame: Frame, now: Long): Boolean {
        val sig = frame.signature
        val last = previous
        if (last == null || !last.comparable(sig)) {
            reset(sig, frame.takenAt)
            return false
        }
        val n = sig.cells.size
        for (i in 0 until n) {
            if (sig.usable(i, last) && sig.differs(i, last)) changedAt[i] = frame.takenAt
        }
        previous = sig
        var count = 0
        for (i in 0 until n) {
            if (sig.skipped?.get(i) == true) continue
            if (now - changedAt[i] < holdMs) continue
            if (!known[i]) {
                // First seen at rest: what it is now is what a step is measured from.
                baseline[i] = sig.cells[i]
                known[i] = true
                continue
            }
            if (differs(sig.cells[i], baseline[i])) count++
        }
        stepped = count
        if (count < stepCells || now - lastFire < cooldownMs) return false
        lastFire = now
        rebase(sig, now)
        return true
    }

    /**
     * What is on screen now is what the next step is measured from: after a translation, or when
     * the user dismissed one, so the box that was just translated does not fire again.
     */
    fun rebase(now: Long) {
        previous?.let { rebase(it, now) }
    }

    /** Forgets everything: another screen size, another area, the mode turned on again. */
    fun clear() {
        previous = null
        stepped = 0
    }

    private fun rebase(sig: Signature, now: Long) {
        for (i in sig.cells.indices) {
            val still = now - changedAt[i] >= holdMs
            known[i] = still
            if (still) baseline[i] = sig.cells[i]
        }
        stepped = 0
    }

    private fun reset(sig: Signature, at: Long) {
        previous = sig
        val n = sig.cells.size
        changedAt = LongArray(n) { at }
        baseline = sig.cells.copyOf()
        known = BooleanArray(n)
        stepped = 0
    }

    private fun differs(a: Byte, b: Byte): Boolean = abs((a.toInt() and 0xFF) - (b.toInt() and 0xFF)) > Signature.TOLERANCE

    companion object {
        const val HOLD_MS = 450L
        /** Of 2880: about 3% of the screen, a strip a sixth of the width across a fifth of the height. */
        const val STEP_CELLS = 90
        const val COOLDOWN_MS = 1500L
    }
}
