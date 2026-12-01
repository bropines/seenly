package io.github.bropines.lens.ondevice

import io.github.bropines.lens.app.ui.camera.CodeHit

/** The google flavor's last try is ML Kit; the foss one has only the open decoders, tried already. */
@Suppress("UNUSED_PARAMETER", "RedundantSuspendModifier")
suspend fun readCodeWithGoogle(image: ByteArray): CodeHit? = null
