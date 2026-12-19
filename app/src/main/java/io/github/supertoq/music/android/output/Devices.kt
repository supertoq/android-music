package io.github.supertoq.music.android.output

import kotlinx.serialization.Serializable
import io.github.supertoq.music.android.playback.AudioOutput
import io.github.supertoq.music.android.playback.Crossfeed
import io.github.supertoq.music.android.playback.OutputKind

/**
 * An output Music has played on, with what it keeps for it (SPEC-output §2.1): when it last played
 * there, for a USB device whether audio goes to it bit-perfect, and its crossfeed (off for one that has none).
 */
@Serializable
data class Device(
    val kind: OutputKind,
    val name: String,
    val lastPlayedAt: Long = 0,
    val bitPerfect: Boolean = false,
    val crossfeed: Crossfeed = Crossfeed.OFF,
) {
    val output: AudioOutput get() = AudioOutput(kind, name)
    val key: String get() = output.key
}

/** The remembered devices. Changes are plain functions returning the new state, unit-tested. */
@Serializable
data class DevicesState(val devices: List<Device> = emptyList()) {
    fun byKey(key: String): Device? = devices.firstOrNull { it.key == key }

    /** The remembered device for [output], or what a new one starts as: bit-perfect off. */
    fun deviceFor(output: AudioOutput): Device = byKey(output.key) ?: Device(output.kind, output.name)

    private fun changed(output: AudioOutput, change: (Device) -> Device): DevicesState {
        val key = output.key
        return if (byKey(key) == null) copy(devices = devices + change(Device(output.kind, output.name)))
        else copy(devices = devices.map { if (it.key == key) change(it) else it })
    }

    /** Music plays on [output]: remembered from now on. */
    fun played(output: AudioOutput, now: Long) = changed(output) { it.copy(lastPlayedAt = now) }

    /** Only USB devices have the setting; setting it remembers the device. */
    fun withBitPerfect(output: AudioOutput, on: Boolean) = if (output.kind != OutputKind.USB) this else changed(output) { it.copy(bitPerfect = on) }

    /** Only where crossfeed is offered (headphones); setting it remembers the device. */
    fun withCrossfeed(output: AudioOutput, level: Crossfeed) = if (Crossfeed.offeredOn(output.kind)) changed(output) { it.copy(crossfeed = level) } else this

    /**
     * The crossfeed heard on [output]: its device's, where crossfeed is offered; off anywhere else, whatever was
     * stored for it. What the audio path uses and what the output page shows.
     */
    fun crossfeedFor(output: AudioOutput?): Crossfeed =
        output?.takeIf { Crossfeed.offeredOn(it.kind) }?.let { deviceFor(it).crossfeed } ?: Crossfeed.OFF

    /** Restore defaults: the crossfeed is off on every device. */
    fun withoutCrossfeed() = copy(devices = devices.map { it.copy(crossfeed = Crossfeed.OFF) })

    /** Restore defaults (§11): the devices stay remembered, bit-perfect is off on every one. */
    fun withoutBitPerfect() = copy(devices = devices.map { it.copy(bitPerfect = false) })

    /** A backup from when bit-perfect was one switch: that switch for every USB device remembered. */
    fun withBitPerfectEverywhere(on: Boolean) = copy(devices = devices.map { if (it.kind == OutputKind.USB) it.copy(bitPerfect = on) else it })

    /** Forgotten (§7): next time it is a new device. */
    fun without(key: String) = copy(devices = devices.filterNot { it.key == key })

    /** Undo of forgetting: [device] as it was, unless it came back by itself meanwhile. */
    fun with(device: Device) = if (byKey(device.key) != null) this else copy(devices = devices + device)

    /** The USB devices audio goes to bit-perfect, by key. */
    val bitPerfectKeys: Set<String> get() = devices.filter { it.bitPerfect && it.kind == OutputKind.USB }.mapTo(HashSet()) { it.key }

    /** Connected devices first, then by the last time played, newest first (§2.1). */
    fun ordered(connected: Set<String>): List<Device> =
        devices.sortedWith(compareByDescending<Device> { it.key in connected }.thenByDescending { it.lastPlayedAt })
}
