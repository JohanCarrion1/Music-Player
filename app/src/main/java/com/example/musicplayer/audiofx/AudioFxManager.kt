package com.example.musicplayer.audiofx

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import kotlin.math.roundToInt

enum class EqMode { OFF, PRESET, MANUAL }

data class Preset(
    val name: String,
    val bandDbs: IntArray,
)

data class AudioFxSettings(
    val eqMode: EqMode = EqMode.OFF,
    val presetName: String? = null,
    val bandGains: Map<Int, Int> = emptyMap(),
    val bassStrength: Float = 0f,
    val virtualizerStrength: Float = 0f,
    val volumeBoost: Int = 100,
)

object AudioFxManager {

    private const val PREFS = "audiofx"
    private const val KEY_BOOST = "volume_boost"

    val PRESETS = listOf(
        Preset("Rock", intArrayOf(4, 3, -2, -3, 4)),
        Preset("Pop", intArrayOf(-1, 2, 4, 2, -1)),
        Preset("Jazz", intArrayOf(3, 2, -1, 2, 3)),
        Preset("Clásica", intArrayOf(4, 1, -2, 1, 4)),
        Preset("Dance", intArrayOf(6, 2, 0, 3, 4)),
        Preset("Hip-Hop", intArrayOf(5, 3, 0, -1, 2)),
        Preset("Electrónica", intArrayOf(7, 3, -1, 1, 3)),
        Preset("Acústica", intArrayOf(3, 2, 0, 1, 3)),
        Preset("Vocal", intArrayOf(-2, 1, 4, 1, -1)),
        Preset("Treble", intArrayOf(-2, 0, 2, 4, 6)),
    )

    private const val DEFAULT_BANDS = 5

    var initialized: Boolean = false
        private set

    private lateinit var appContext: Context

    private val _settings = MutableStateFlow(AudioFxSettings())
    val settings: StateFlow<AudioFxSettings> = _settings.asStateFlow()
    private val _bandCount = MutableStateFlow(DEFAULT_BANDS)
    val bandCount: StateFlow<Int> = _bandCount.asStateFlow()
    private val _bandFrequencies = MutableStateFlow<List<Int>>(defaultFrequencies())
    val bandFrequencies: StateFlow<List<Int>> = _bandFrequencies.asStateFlow()
    private val _bandRange = MutableStateFlow(1500)
    val bandRange: StateFlow<Int> = _bandRange.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    @Volatile
    private var sessionId: Int = 0

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        val boost = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_BOOST, 100).coerceIn(100, 200)
        val mode = EqMode.valueOf(
            json().optString("mode", EqMode.OFF.name),
        ).let { if (it == EqMode.PRESET && json().optString("preset").isBlank()) EqMode.OFF else it }
        val gains = HashMap<Int, Int>()
        val gainsJson = json().optJSONObject("gains")
        if (gainsJson != null) {
            gainsJson.keys().forEach { key -> gains[key.toInt()] = gainsJson.getInt(key) }
        }
        _settings.value = AudioFxSettings(
            eqMode = mode,
            presetName = json().optString("preset").takeIf { it.isNotBlank() },
            bandGains = gains,
            bassStrength = json().optDouble("bass", 0.0).toFloat().coerceIn(0f, 1f),
            virtualizerStrength = json().optDouble("virtual", 0.0).toFloat().coerceIn(0f, 1f),
            volumeBoost = boost,
        )
        probeEqualizer()
    }

    private fun json(): JSONObject =
        try {
            JSONObject(
                appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString("settings", "{}"),
            )
        } catch (_: Exception) {
            JSONObject()
        }

    private fun persist() {
        val s = _settings.value
        val gains = JSONObject()
        s.bandGains.forEach { (band, gain) -> gains.put(band.toString(), gain) }
        val obj = JSONObject()
            .put("mode", s.eqMode.name)
            .put("preset", s.presetName ?: "")
            .put("gains", gains)
            .put("bass", s.bassStrength.toDouble())
            .put("virtual", s.virtualizerStrength.toDouble())
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("settings", obj.toString())
            .putInt(KEY_BOOST, s.volumeBoost)
            .apply()
    }

    private fun probeEqualizer() {
        runCatching {
            Equalizer(0, 0).use { probe ->
                val count = probe.numberOfBands.toInt().coerceIn(1, 12)
                _bandCount.value = count
                _bandRange.value = probe.bandLevelRange[1].toInt().coerceAtLeast(1)
                _bandFrequencies.value = (0 until count).map { probe.getCenterFreq(it.toShort()) }
            }
        }
    }

    private fun defaultFrequencies(): List<Int> =
        intArrayOf(60, 230, 910, 3600, 14000).toList()

    fun attach(newSessionId: Int) {
        if (newSessionId == sessionId || newSessionId == 0) return
        releaseEffects()
        sessionId = newSessionId
        runCatching { equalizer = Equalizer(0, newSessionId) }
        runCatching { bassBoost = BassBoost(0, newSessionId) }
        runCatching { virtualizer = Virtualizer(0, newSessionId) }
        runCatching { loudness = LoudnessEnhancer(newSessionId) }
        applyAll()
    }

    fun release() {
        releaseEffects()
        sessionId = 0
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudness?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudness = null
    }

    fun setEqMode(mode: EqMode) {
        _settings.update { it.copy(eqMode = mode) }
        applyAll()
        persist()
    }

    fun setPreset(name: String) {
        _settings.update { it.copy(presetName = name, eqMode = EqMode.PRESET) }
        applyAll()
        persist()
    }

    fun setBandGain(band: Int, gainMb: Int) {
        _settings.update { it.copy(bandGains = it.bandGains + (band to gainMb)) }
        applyAll()
        persist()
    }

    fun setBassStrength(value: Float) {
        _settings.update { it.copy(bassStrength = value.coerceIn(0f, 1f)) }
        applyAll()
        persist()
    }

    fun setVirtualizerStrength(value: Float) {
        _settings.update { it.copy(virtualizerStrength = value.coerceIn(0f, 1f)) }
        applyAll()
        persist()
    }

    fun setVolumeBoost(percent: Int) {
        _settings.update { it.copy(volumeBoost = percent.coerceIn(100, 200)) }
        applyAll()
        persist()
    }

    fun applyAll() {
        val s = _settings.value
        val eq = equalizer
        if (eq != null) {
            try {
                when (s.eqMode) {
                    EqMode.OFF -> eq.enabled = false
                    EqMode.PRESET -> {
                        val preset = PRESETS.find { it.name == s.presetName } ?: PRESETS.first()
                        applyGains(eq, interpolate(preset.bandDbs, eq.numberOfBands.toInt()))
                        eq.enabled = true
                    }

                    EqMode.MANUAL -> {
                        val gains = IntArray(eq.numberOfBands.toInt()) { band ->
                            s.bandGains[band] ?: 0
                        }
                        applyGains(eq, gains)
                        eq.enabled = true
                    }
                }
            } catch (_: Exception) {
                runCatching { eq.enabled = false }
            }
        }
        bassBoost?.let { bb ->
            runCatching {
                bb.setStrength((s.bassStrength.coerceIn(0f, 1f) * 1000).roundToInt().toShort())
                bb.enabled = s.bassStrength > 0f
            }
        }
        virtualizer?.let { virt ->
            runCatching {
                virt.setStrength((s.virtualizerStrength.coerceIn(0f, 1f) * 1000).roundToInt().toShort())
                virt.enabled = s.virtualizerStrength > 0f
            }
        }
        loudness?.let { loud ->
            runCatching {
                val gainMb = (s.volumeBoost - 100) * 100
                loud.setTargetGain(gainMb)
                loud.enabled = s.volumeBoost > 100
            }
        }
    }

    private fun applyGains(eq: Equalizer, gains: IntArray) {
        gains.forEachIndexed { band, gain ->
            val min = eq.bandLevelRange[0].toInt()
            val max = eq.bandLevelRange[1].toInt()
            eq.setBandLevel(band.toShort(), gain.coerceIn(min, max).toShort())
        }
    }

    fun interpolate(values: IntArray, bandCount: Int): IntArray {
        if (values.size == bandCount) return values
        val out = IntArray(bandCount)
        var combined = values
        if (values.size > bandCount) {
            combined = downsample(values, bandCount)
        }
        val template = combined
        for (i in 0 until bandCount) {
            val pos = (i * (template.size - 1).toDouble() / (bandCount - 1).toDouble())
            val loIndex = pos.toInt()
            val hiIndex = (Math.ceil(pos)).toInt().coerceAtMost(template.size - 1)
            val frac = pos - loIndex
            out[i] = (template[loIndex] * (1 - frac) + template[hiIndex] * frac).roundToInt()
        }
        return out
    }

    private fun downsample(values: IntArray, target: Int): IntArray {
        val out = IntArray(target)
        for (i in 0 until target) {
            val start = i * values.size / target
            val end = ((i + 1) * values.size / target).coerceAtLeast(start + 1)
            var sum = 0
            for (j in start until end) sum += values[j]
            out[i] = sum / (end - start)
        }
        return out
    }

    fun currentEqualizer(): Equalizer? = equalizer
}

private inline fun <T : android.media.audiofx.AudioEffect, R> T.use(block: (T) -> R): R {
    try {
        return block(this)
    } finally {
        runCatching { release() }
    }
}