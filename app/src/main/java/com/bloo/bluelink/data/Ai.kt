package com.bloo.bluelink.data

import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import android.content.Context
import androidx.concurrent.futures.await
import kotlinx.coroutines.tasks.await
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.Summarizer
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Thin wrapper around on-device Gemini Nano via ML Kit GenAI summarization. All ML Kit usage is
 * isolated here; the model is downloaded on demand the first time.
 */
class Ai(context: Context) {
    private val app = context.applicationContext

    private companion object {
        // ML Kit's ARTICLE summarizer requires at least this many input characters.
        const val MIN_ARTICLE_CHARS = 400

        // How long the availability check may take before it is reported as "no answer".
        const val PROBE_TIMEOUT_MS = 10_000L
        /** A model download may be large and slow: generous, but not forever. */
        const val DOWNLOAD_TIMEOUT_MS = 10 * 60_000L
        /** One summary is a few seconds of work; past this it is stuck. */
        const val INFERENCE_TIMEOUT_MS = 90_000L

        // How long a freshly built client settles before it is asked anything.
        const val CLIENT_WARMUP_MS = 400L
    }

    // Not `by lazy`: a lazy value would hold the AICore session open with no way to release it.
    private var summarizerRef: Summarizer? = null

    private fun summarizer(): Summarizer = summarizerRef ?: Summarization.getClient(
        SummarizerOptions.builder(app)
            .setInputType(SummarizerOptions.InputType.ARTICLE)
            .setOutputType(SummarizerOptions.OutputType.THREE_BULLETS)
            .setLanguage(SummarizerOptions.Language.ENGLISH)
            .build(),
    ).also { summarizerRef = it }

    /** Closes and forgets the current client: `close()` is what releases AICore's session, not GC. */
    private fun releaseSummarizer() {
        summarizerRef?.let { runCatching { it.close() } }
        summarizerRef = null
    }

    /** Builds or reuses a client for [block], then always releases it, however it ends. */
    private suspend fun <T> withSummarizer(block: suspend (Summarizer) -> T): T = lock.withLock {
        // One caller at a time: they share one client, which the first to finish would close under the others.
        try {
            block(summarizer())
        } finally {
            releaseSummarizer()
        }
    }

    /** Serialises every use of the shared on-device client. */
    private val lock = Mutex()

    /**
     * What the system says about Gemini Nano summarization here, with the REASON when the check
     * itself fails: an exception comes back as [AiAvailability.Error] carrying its class and message,
     * never as a bare "unsupported". The device's answer ([FeatureStatus]) maps one-to-one.
     */
    suspend fun availability(): AiAvailability = try {
        withTimeout(PROBE_TIMEOUT_MS) { withSummarizer { s ->
            // Some devices (googlesamples/mlkit#1071) throw an NPE if asked while the service is still binding.
            kotlinx.coroutines.delay(CLIENT_WARMUP_MS)
            when (s.checkFeatureStatus().await()) {
                FeatureStatus.AVAILABLE -> AiAvailability.Available
                FeatureStatus.DOWNLOADABLE -> AiAvailability.Downloadable
                FeatureStatus.DOWNLOADING -> AiAvailability.Downloading
                else -> AiAvailability.Unavailable
            }
        } }
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        // Not a cancellation of ours: the system never answered, which is a result worth reporting.
        AiAvailability.Error("no answer from the system AI service within ${PROBE_TIMEOUT_MS / 1000}s")
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (t: Throwable) {
        // The class, the message, and the frame that threw: enough to tell a missing class (R8) from a
        // device that refuses the feature, without needing a stack trace from the user.
        val frame = t.stackTrace.firstOrNull()?.let { " @ ${it.className.substringAfterLast('.')}.${it.methodName}(${it.fileName}:${it.lineNumber})" }.orEmpty()
        val cause = t.cause?.let { " (cause: ${it.javaClass.simpleName}: ${it.message})" }.orEmpty()
        AiAvailability.Error("${t.javaClass.simpleName}: ${t.message ?: "no message"}$frame$cause")
    }

    /**
     * Summarize [text] on-device, downloading the model first if needed. Throws on failure so the
     * caller can surface a real message.
     */
    suspend fun summarize(text: String): String = withSummarizer { summarizer ->
        // Both steps are bounded so a stall can't hold the lock forever. A timeout is reported as a plain failure,
        // not a CancellationException, which callers would rethrow.
        try {
            kotlinx.coroutines.withTimeout(DOWNLOAD_TIMEOUT_MS) { ensureFeatureReady(summarizer) }
            val request = SummarizationRequest.builder(padToMinimum(text)).build()
            val result = kotlinx.coroutines.withTimeout(INFERENCE_TIMEOUT_MS) { summarizer.runInference(request).await() }
            result.summary
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw IllegalStateException("The AI didn't answer. Try again.")
        }
    }

    /**
     * The ARTICLE input type rejects anything under 400 characters. A single car's status can fall
     * short, so we repeat the same facts until the floor is met - the model sees no new
     * information, so the summary stays accurate.
     */
    private fun padToMinimum(text: String): String {
        if (text.length >= MIN_ARTICLE_CHARS) return text
        val sb = StringBuilder(text)
        while (sb.length < MIN_ARTICLE_CHARS) sb.append('\n').append(text)
        return sb.toString()
    }

    /** Blocks (suspending) until the summarization feature is actually usable. */
    private suspend fun ensureFeatureReady(summarizer: Summarizer) {
        val status = summarizer.checkFeatureStatus().await()
        if (status == FeatureStatus.DOWNLOADABLE || status == FeatureStatus.DOWNLOADING) {
            suspendCancellableCoroutine { cont ->
                summarizer.downloadFeature(object : DownloadCallback {
                    override fun onDownloadStarted(bytesToDownload: Long) {}
                    override fun onDownloadProgress(totalBytesDownloaded: Long) {}
                    override fun onDownloadCompleted() {
                        if (cont.isActive) cont.resume(Unit)
                    }
                    override fun onDownloadFailed(e: GenAiException) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }
                })
            }
        }
    }
}
