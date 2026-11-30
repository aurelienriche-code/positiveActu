package fr.positiveactu.app.data.network

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

object TranslationManager {

    private val options = TranslatorOptions.Builder()
        .setSourceLanguage(TranslateLanguage.ENGLISH)
        .setTargetLanguage(TranslateLanguage.FRENCH)
        .build()

    private val englishFrenchTranslator: Translator = Translation.getClient(options)
    @Volatile
    private var isModelDownloaded = false

    /** Évite de retraduire les mêmes titres/résumés à chaque rafraîchissement. */
    private val translationCache = ConcurrentHashMap<String, String>()
    private const val MAX_CACHE_ENTRIES = 500

    /** Taille maximale envoyée en un appel ML Kit (marge sous la limite de 5 000 caractères). */
    private const val MAX_CHARS_PER_REQUEST = 4_000

    private suspend fun ensureModelDownloaded(): Boolean = suspendCancellableCoroutine { continuation ->
        if (isModelDownloaded) {
            continuation.resume(true)
            return@suspendCancellableCoroutine
        }
        val conditions = DownloadConditions.Builder()
            .build()
        englishFrenchTranslator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                isModelDownloaded = true
                continuation.resume(true)
            }
            .addOnFailureListener {
                continuation.resume(false)
            }
    }

    suspend fun translateText(text: String): String {
        if (text.isBlank()) return text
        translationCache[text]?.let { return it }

        val downloaded = ensureModelDownloaded()
        if (!downloaded) return text

        val translated = suspendCancellableCoroutine { continuation ->
            englishFrenchTranslator.translate(text)
                .addOnSuccessListener { translatedText ->
                    continuation.resume(translatedText)
                }
                .addOnFailureListener {
                    continuation.resume(text)
                }
        }

        if (translated != text && translationCache.size < MAX_CACHE_ENTRIES) {
            translationCache[text] = translated
        }
        return translated
    }

    /**
     * Traduit un texte en conservant ses paragraphes.
     *
     * Un appel ML Kit est fait par paragraphe (et non par phrase) : c'est environ
     * quatre fois moins d'appels, donc un chargement nettement plus rapide.
     */
    suspend fun translateParagraphs(fullText: String): String {
        if (fullText.isBlank()) return fullText

        val paragraphs = fullText.split(Regex("\\n\\s*\\n"))
        val translatedParagraphs = ArrayList<String>(paragraphs.size)
        for (paragraph in paragraphs) {
            val trimmed = paragraph.trim()
            translatedParagraphs.add(
                if (trimmed.isEmpty()) "" else translateChunks(trimmed)
            )
        }
        return translatedParagraphs.joinToString("\n\n")
    }

    private suspend fun translateChunks(text: String): String {
        val chunks = chunkForTranslation(text)
        if (chunks.size == 1) return translateText(chunks[0])

        val translatedChunks = ArrayList<String>(chunks.size)
        for (chunk in chunks) {
            translatedChunks.add(translateText(chunk))
        }
        return translatedChunks.joinToString(" ")
    }

    /** Découpe un paragraphe trop long sur des frontières de mots. */
    private fun chunkForTranslation(text: String): List<String> {
        if (text.length <= MAX_CHARS_PER_REQUEST) return listOf(text)

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + MAX_CHARS_PER_REQUEST, text.length)
            if (end < text.length) {
                val lastSpace = text.lastIndexOf(' ', end)
                if (lastSpace > start) end = lastSpace
            }
            val chunk = text.substring(start, end).trim()
            if (chunk.isNotEmpty()) chunks.add(chunk)
            start = end
        }
        return chunks
    }
}
