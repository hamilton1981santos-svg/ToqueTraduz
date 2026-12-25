package com.toquetraduz.app.translate

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.toquetraduz.app.data.Languages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

data class SpeechItem(
    val text: String,
    val langCode: String,
    val pauseAfterMs: Long = 260L,
    val tag: String? = null
)

class AudioManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeTag = MutableStateFlow<String?>(null)
    val activeTag: StateFlow<String?> = _activeTag.asStateFlow()

    private val _ttsWarning = MutableStateFlow<String?>(null)
    val ttsWarning: StateFlow<String?> = _ttsWarning.asStateFlow()

    var speechRate: Float = 0.95f
    var speechPitch: Float = 1.0f
    var autoFallbackOnlineAudio: Boolean = true

    private var queue: ArrayDeque<SpeechItem> = ArrayDeque()
    private var currentSessionId: Int = 0
    private var onQueueComplete: (() -> Unit)? = null
    private var onItemStart: ((SpeechItem) -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            isTtsReady = status == TextToSpeech.SUCCESS
            if (isTtsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        val expected = utteranceId?.substringBefore(':')?.toIntOrNull()
                        mainHandler.post {
                            if (expected == currentSessionId) {
                                val pause = utteranceId?.substringAfter(':', "220")?.toLongOrNull() ?: 220L
                                scheduleNext(currentSessionId, pause)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (utteranceId?.startsWith("$currentSessionId:") == true) {
                                scheduleNext(currentSessionId, 100L)
                            }
                        }
                    }
                })
            }
        }
    }

    fun speak(text: String, langCode: String, tag: String? = null) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        speakSequence(listOf(SpeechItem(clean, langCode, pauseAfterMs = 0L, tag = tag)))
    }

    fun speakSequence(
        items: List<SpeechItem>,
        onItemStart: ((SpeechItem) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ) {
        stop()
        val valid = items.filter { it.text.isNotBlank() }
        if (valid.isEmpty()) {
            onComplete?.invoke()
            return
        }
        currentSessionId++
        val sessionId = currentSessionId
        this.onItemStart = onItemStart
        this.onQueueComplete = onComplete
        queue = ArrayDeque()
        for (item in valid) {
            // Split very long passages into ~180 char chunks for Google TTS fallback compatibility
            if (item.text.length > 350) {
                val chunks = splitForSpeech(item.text, 280)
                chunks.forEachIndexed { idx, chunk ->
                    queue.add(
                        item.copy(
                            text = chunk,
                            pauseAfterMs = if (idx == chunks.lastIndex) item.pauseAfterMs else 80L
                        )
                    )
                }
            } else {
                queue.add(item)
            }
        }
        _isSpeaking.value = true
        _ttsWarning.value = null
        playNext(sessionId)
    }

    fun stop() {
        currentSessionId++
        queue.clear()
        onQueueComplete = null
        onItemStart = null
        _isSpeaking.value = false
        _activeTag.value = null
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { tts?.stop() }
        stopMediaPlayer()
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        ioExecutor.shutdownNow()
    }

    private fun stopMediaPlayer() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    private fun scheduleNext(sessionId: Int, delayMs: Long) {
        if (sessionId != currentSessionId) return
        if (queue.isEmpty()) {
            val doneCb = onQueueComplete
            _isSpeaking.value = false
            _activeTag.value = null
            onQueueComplete = null
            onItemStart = null
            doneCb?.invoke()
            return
        }
        mainHandler.postDelayed({ playNext(sessionId) }, delayMs.coerceAtLeast(0L))
    }

    private fun playNext(sessionId: Int) {
        if (sessionId != currentSessionId) return
        val item = queue.removeFirstOrNull() ?: run {
            scheduleNext(sessionId, 0L)
            return
        }
        _activeTag.value = item.tag
        onItemStart?.invoke(item)

        val locale = resolveLocale(item.langCode)
        val localResult = if (isTtsReady && tts != null) {
            tts?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            TextToSpeech.LANG_NOT_SUPPORTED
        }

        val hasLocalVoice = localResult >= TextToSpeech.LANG_AVAILABLE &&
            localResult != TextToSpeech.LANG_MISSING_DATA &&
            localResult != TextToSpeech.LANG_NOT_SUPPORTED

        if (hasLocalVoice && tts != null) {
            tts?.setSpeechRate(speechRate.coerceIn(0.4f, 2.0f))
            tts?.setPitch(speechPitch.coerceIn(0.5f, 1.8f))
            val uttId = "$sessionId:${item.pauseAfterMs}:${UUID.randomUUID()}"
            val params = Bundle()
            val res = tts?.speak(item.text, TextToSpeech.QUEUE_FLUSH, params, uttId)
            if (res == TextToSpeech.SUCCESS) return
        }

        // Local voice missing or unavailable -> fallback to online TTS audio stream
        if (autoFallbackOnlineAudio) {
            playOnlineTts(sessionId, item)
        } else {
            _ttsWarning.value = "Voz offline para ${Languages.findByCode(item.langCode).namePt} não instalada no celular."
            scheduleNext(sessionId, 100L)
        }
    }

    private fun playOnlineTts(sessionId: Int, item: SpeechItem) {
        val langParam = mapForGoogleTts(item.langCode)
        val textShort = item.text.take(190)
        ioExecutor.execute {
            val cacheFile = downloadTtsAudio(textShort, langParam)
            mainHandler.post {
                if (sessionId != currentSessionId) return@post
                if (cacheFile == null) {
                    _ttsWarning.value = "Sem voz local nem internet para ler em ${Languages.findByCode(item.langCode).namePt}."
                    scheduleNext(sessionId, 120L)
                    return@post
                }
                stopMediaPlayer()
                try {
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .build()
                        )
                        setDataSource(cacheFile.absolutePath)
                        setOnPreparedListener { player ->
                            if (sessionId != currentSessionId) {
                                stopMediaPlayer()
                                return@setOnPreparedListener
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                runCatching {
                                    player.playbackParams = PlaybackParams().apply {
                                        speed = speechRate.coerceIn(0.5f, 1.9f)
                                        pitch = speechPitch.coerceIn(0.6f, 1.5f)
                                    }
                                }
                            }
                            player.start()
                        }
                        setOnCompletionListener {
                            if (sessionId == currentSessionId) {
                                scheduleNext(sessionId, item.pauseAfterMs)
                            }
                        }
                        setOnErrorListener { _, _, _ ->
                            if (sessionId == currentSessionId) {
                                scheduleNext(sessionId, 100L)
                            }
                            true
                        }
                        prepareAsync()
                    }
                    mediaPlayer = mp
                } catch (_: Exception) {
                    scheduleNext(sessionId, 100L)
                }
            }
        }
    }

    private fun downloadTtsAudio(text: String, langTag: String): File? {
        return runCatching {
            val dir = File(context.cacheDir, "tts").apply { mkdirs() }
            val key = "${langTag}_${text}".hashCode().toUInt().toString(16)
            val file = File(dir, "tts_$key.mp3")
            if (file.exists() && file.length() > 500) return@runCatching file

            val q = URLEncoder.encode(text, "UTF-8")
            val urlStr = "https://translate.googleapis.com/translate_tts?ie=UTF-8&client=tw-ob&tl=$langTag&q=$q"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android) ToqueTraduz/1.0")
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (file.length() > 200) file else null
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun isLanguageAvailableLocally(langCode: String): Boolean {
        if (!isTtsReady || tts == null) return false
        val status = tts?.isLanguageAvailable(resolveLocale(langCode)) ?: return false
        return status >= TextToSpeech.LANG_AVAILABLE
    }

    private fun resolveLocale(langCode: String): Locale {
        val opt = Languages.findByCode(langCode)
        return Locale.forLanguageTag(opt.ttsTag)
    }

    private fun mapForGoogleTts(langCode: String): String {
        val lower = langCode.lowercase()
        return when {
            lower == "pt" || lower == "pt-br" -> "pt-BR"
            lower == "zh" || lower == "zh-cn" -> "zh-CN"
            lower == "zh-tw" -> "zh-TW"
            lower == "he" || lower == "iw" -> "iw"
            else -> lower.substringBefore('-')
        }
    }

    private fun splitForSpeech(text: String, maxChunk: Int): List<String> {
        val parts = text.split(Regex("(?<=[.!?;,。！？])\\s+"))
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        for (part in parts) {
            if (cur.isNotEmpty() && cur.length + part.length + 1 > maxChunk) {
                result.add(cur.toString().trim())
                cur.clear()
            }
            if (part.length > maxChunk) {
                if (cur.isNotEmpty()) {
                    result.add(cur.toString().trim())
                    cur.clear()
                }
                var i = 0
                while (i < part.length) {
                    result.add(part.substring(i, (i + maxChunk).coerceAtMost(part.length)))
                    i += maxChunk
                }
            } else {
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(part)
            }
        }
        if (cur.isNotEmpty()) result.add(cur.toString().trim())
        return result
    }
}
