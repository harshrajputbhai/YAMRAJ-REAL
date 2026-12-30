package com.yamraj.real.core.design

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundEvent {
    TICK,
    CLICK,
    DOCK,
    VAULT_LOCK,
    VAULT_UNLOCK,
    SUCCESS,
    WARNING,
    SLIDER
}

class SoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sfxDir = File(appContext.filesDir, "yamraj_sfx").apply { mkdirs() }

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedIds = ConcurrentHashMap<String, Int>()
    private val readyIds = ConcurrentHashMap<Int, Boolean>()
    private val initialized = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    @Volatile private var lastSliderSoundMs = 0L
    @Volatile private var customLoadedPath = ""
    @Volatile private var customSoundId = 0

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (!released.get() && status == 0) readyIds[sampleId] = true
        }
    }

    fun ensureGeneratedOnBackground(initialCustomSfxPath: String = "") {
        if (released.get()) return
        if (initialized.compareAndSet(false, true)) {
            runCatching {
                val map = buildBuiltInRecipes()
                for ((key, fileName) in map) {
                    if (released.get()) return
                    val out = File(sfxDir, fileName)
                    if (!out.exists() || out.length() < 128L) {
                        val pcm = synthesizePcm(key)
                        writeWavFile(out, pcm, SAMPLE_RATE)
                    }
                    if (released.get()) return
                    val id = soundPool.load(out.absolutePath, 1)
                    if (id != 0) loadedIds[key] = id
                }
            }
        }
        // Preload user custom SFX so the very first click plays it cleanly!
        if (!released.get() && initialCustomSfxPath.isNotBlank()) {
            ensureCustomLoaded(initialCustomSfxPath)
        }
    }

    fun invalidateCustomCache() {
        if (released.get()) return
        val oldId = customSoundId
        customLoadedPath = ""
        customSoundId = 0
        if (oldId != 0) {
            readyIds.remove(oldId)
            runCatching { soundPool.unload(oldId) }
        }
    }

    fun play(event: SoundEvent, config: SoundConfig) {
        if (released.get() || !config.enabled || config.masterVolume <= 0.01f) return
        if (config.respectRingerMode && audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return
        }
        // Decouple SUCCESS and WARNING from playOnButtons so muting taps never hides warnings!
        when (event) {
            SoundEvent.DOCK -> if (!config.playOnDock) return
            SoundEvent.SLIDER -> {
                if (!config.playOnSliderTick) return
                val now = System.currentTimeMillis()
                if (now - lastSliderSoundMs < 48L) return
                lastSliderSoundMs = now
            }
            SoundEvent.VAULT_LOCK, SoundEvent.VAULT_UNLOCK -> if (!config.playOnVault) return
            SoundEvent.CLICK, SoundEvent.TICK -> if (!config.playOnButtons) return
            SoundEvent.SUCCESS, SoundEvent.WARNING -> Unit
        }

        if ((event == SoundEvent.CLICK || event == SoundEvent.DOCK) && config.customClickPath.isNotBlank()) {
            val cid = ensureCustomLoaded(config.customClickPath)
            if (!released.get() && cid != 0 && readyIds[cid] == true) {
                val v = config.masterVolume.coerceIn(0f, 1f)
                runCatching { soundPool.play(cid, v, v, 1, 0, 1.0f) }
                return
            }
        }

        val key = resolveRecipeKey(event, config.clickStyle)
        val id = loadedIds[key] ?: return
        if (released.get() || readyIds[id] != true) return

        val gain = when (event) {
            SoundEvent.SLIDER -> config.masterVolume * 0.38f
            SoundEvent.TICK -> config.masterVolume * 0.60f
            else -> config.masterVolume
        }.coerceIn(0.02f, 1f)

        val rate = when (event) {
            SoundEvent.DOCK -> 1.04f
            SoundEvent.SLIDER -> 1.18f
            else -> 1.0f
        }
        if (!released.get()) {
            runCatching { soundPool.play(id, gain, gain, 1, 0, rate) }
        }
    }

    @Synchronized
    private fun ensureCustomLoaded(path: String): Int {
        if (released.get()) return 0
        if (path == customLoadedPath && customSoundId != 0) return customSoundId
        val f = File(path)
        if (!f.exists() || f.length() < 64L || f.length() > MAX_SFX_BYTES) return 0
        if (customSoundId != 0) {
            runCatching { soundPool.unload(customSoundId) }
            readyIds.remove(customSoundId)
        }
        if (released.get()) return 0
        val nextId = runCatching { soundPool.load(f.absolutePath, 1) }.getOrDefault(0)
        customLoadedPath = path
        customSoundId = nextId
        return nextId
    }

    fun importCustomSfx(uri: Uri): ImportResult<Pair<String, String>> {
        return runCatching {
            val rawName = queryDisplayName(uri) ?: "custom_click.wav"
            val lower = rawName.lowercase()
            val ext = when {
                lower.endsWith(".ogg") -> ".ogg"
                lower.endsWith(".wav") -> ".wav"
                lower.endsWith(".mp3") -> ".mp3"
                else -> return ImportResult.Error("Select a short .wav, .ogg or .mp3 SFX clip")
            }
            val safeName = rawName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(32)
                .ifBlank { "click_sfx" }
            val dir = File(appContext.filesDir, "yamraj_custom_sfx").apply { mkdirs() }
            val tempOut = File(dir, ".stage_$safeName$ext")
            var total = 0L
            val ins = runCatching { appContext.contentResolver.openInputStream(uri) }.getOrNull()
                ?: return ImportResult.Error("Cannot open selected audio file")
            ins.use { stream ->
                FileOutputStream(tempOut).use { fos ->
                    val buf = ByteArray(4096)
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_SFX_BYTES) {
                            tempOut.delete()
                            return ImportResult.Error("SFX clip must be under 1 MB")
                        }
                        fos.write(buf, 0, n)
                    }
                }
            }
            dir.listFiles()?.filter { it != tempOut }?.forEach { it.delete() }
            val out = File(dir, "$safeName$ext")
            tempOut.copyTo(out, overwrite = true)
            tempOut.delete()
            invalidateCustomCache()
            ensureCustomLoaded(out.absolutePath)
            ImportResult.Ok(out.absolutePath to safeName.replace('_', ' '))
        }.getOrElse {
            ImportResult.Error("SFX import failed: ${it.localizedMessage ?: "error"}")
        }
    }

    fun release() {
        if (released.compareAndSet(false, true)) {
            runCatching { soundPool.release() }
            loadedIds.clear()
            readyIds.clear()
        }
    }

    private fun resolveRecipeKey(event: SoundEvent, style: ClickSoundStyle): String {
        return when (event) {
            SoundEvent.VAULT_LOCK -> "vault_lock"
            SoundEvent.VAULT_UNLOCK -> "vault_unlock"
            SoundEvent.SUCCESS -> "success"
            SoundEvent.WARNING -> "warning"
            SoundEvent.TICK, SoundEvent.SLIDER -> "tick_${style.name.lowercase()}"
            SoundEvent.CLICK, SoundEvent.DOCK -> "click_${style.name.lowercase()}"
        }
    }

    private fun buildBuiltInRecipes(): List<Pair<String, String>> = listOf(
        "click_crisp" to "click_crisp_v5.wav",
        "tick_crisp" to "tick_crisp_v5.wav",
        "click_soft" to "click_soft_v5.wav",
        "tick_soft" to "tick_soft_v5.wav",
        "click_mechanical" to "click_mech_v5.wav",
        "tick_mechanical" to "tick_mech_v5.wav",
        "click_glass" to "click_glass_v5.wav",
        "tick_glass" to "tick_glass_v5.wav",
        "vault_lock" to "vault_lock_v5.wav",
        "vault_unlock" to "vault_unlock_v5.wav",
        "success" to "success_v5.wav",
        "warning" to "warning_v5.wav"
    )

    private fun synthesizePcm(recipe: String): ShortArray {
        return when (recipe) {
            "click_crisp" -> toneBurst(durationMs = 20, startHz = 1850.0, endHz = 720.0, decay = 8.5, gain = 0.72)
            "tick_crisp" -> toneBurst(durationMs = 12, startHz = 2400.0, endHz = 1400.0, decay = 11.0, gain = 0.48)
            "click_soft" -> toneBurst(durationMs = 24, startHz = 680.0, endHz = 360.0, decay = 7.0, gain = 0.56)
            "tick_soft" -> toneBurst(durationMs = 14, startHz = 950.0, endHz = 620.0, decay = 9.0, gain = 0.36)
            "click_mechanical" -> dualTone(
                toneBurst(durationMs = 16, startHz = 1320.0, endHz = 280.0, decay = 12.0, gain = 0.78),
                toneBurst(durationMs = 10, startHz = 3100.0, endHz = 900.0, decay = 16.0, gain = 0.35),
                gapMs = 5
            )
            "tick_mechanical" -> toneBurst(durationMs = 11, startHz = 1650.0, endHz = 480.0, decay = 13.0, gain = 0.50)
            "click_glass" -> toneBurst(durationMs = 34, startHz = 2280.0, endHz = 1820.0, decay = 6.2, gain = 0.52)
            "tick_glass" -> toneBurst(durationMs = 18, startHz = 2900.0, endHz = 2500.0, decay = 8.5, gain = 0.34)
            "vault_lock" -> dualTone(
                toneBurst(durationMs = 26, startHz = 620.0, endHz = 340.0, decay = 6.5, gain = 0.65),
                toneBurst(durationMs = 38, startHz = 420.0, endHz = 210.0, decay = 5.5, gain = 0.72),
                gapMs = 42
            )
            "vault_unlock" -> dualTone(
                toneBurst(durationMs = 28, startHz = 440.0, endHz = 660.0, decay = 6.2, gain = 0.60),
                toneBurst(durationMs = 44, startHz = 880.0, endHz = 1180.0, decay = 5.0, gain = 0.66),
                gapMs = 40
            )
            "success" -> dualTone(
                toneBurst(durationMs = 34, startHz = 784.0, endHz = 880.0, decay = 5.0, gain = 0.55),
                toneBurst(durationMs = 58, startHz = 1175.0, endHz = 1318.0, decay = 4.2, gain = 0.62),
                gapMs = 48
            )
            else -> dualTone(
                toneBurst(durationMs = 42, startHz = 320.0, endHz = 210.0, decay = 4.8, gain = 0.68),
                toneBurst(durationMs = 48, startHz = 260.0, endHz = 165.0, decay = 4.5, gain = 0.62),
                gapMs = 55
            )
        }
    }

    private fun toneBurst(durationMs: Int, startHz: Double, endHz: Double, decay: Double, gain: Double): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(32)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.toDouble()
            val freq = startHz + (endHz - startHz) * t
            phase += (2.0 * PI * freq) / SAMPLE_RATE
            val attack = (i.toDouble() / 24.0).coerceIn(0.0, 1.0)
            val env = attack * exp(-decay * t)
            val sample = sin(phase) * env * gain
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun dualTone(a: ShortArray, b: ShortArray, gapMs: Int): ShortArray {
        val gap = (SAMPLE_RATE * gapMs) / 1000
        val out = ShortArray(a.size + gap + b.size)
        a.copyInto(out, 0)
        b.copyInto(out, a.size + gap)
        return out
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        val payload = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) payload.putShort(s)

        FileOutputStream(file).use { fos ->
            fos.write(header)
            fos.write(payload.array())
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val MAX_SFX_BYTES = 1 * 1024 * 1024L
    }
}
