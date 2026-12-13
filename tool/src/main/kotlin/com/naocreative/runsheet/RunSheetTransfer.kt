package com.naocreative.runsheet

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal const val MAX_IMPORT_BYTES = 1024 * 1024
private const val MAX_CUES = 200

@Serializable
internal data class TransferSheet(val format: String, val version: Int, val name: String, val cues: List<TransferCue>)

@Serializable
internal data class TransferCue(val time: String, val title: String, val note: String = "")

internal sealed interface TransferResult {
    data class Valid(val fingerprint: String, val run: SavedRun) : TransferResult
    data class Invalid(val reason: String) : TransferResult
}

internal fun fingerprint(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()

internal fun validateTransfer(bytes: ByteArray): TransferResult {
    if (bytes.size > MAX_IMPORT_BYTES) return TransferResult.Invalid("File is larger than 1 MB.")
    val text = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    } catch (_: CharacterCodingException) {
        return TransferResult.Invalid("File must be UTF-8.")
    }
    val transfer = try {
        Json.decodeFromString<TransferSheet>(text)
    } catch (_: SerializationException) {
        return TransferResult.Invalid("File does not match the Run Sheet JSON format.")
    }
    if (transfer.format != "run-sheet" || transfer.version != 1) {
        return TransferResult.Invalid("This Run Sheet file version is unsupported.")
    }
    val name = validRunName(transfer.name)
    if (name == null || name.any(Char::isISOControl)) {
        return TransferResult.Invalid("Use a run name of 1 to 48 characters on one line.")
    }
    if (transfer.cues.size !in 1..MAX_CUES) {
        return TransferResult.Invalid("A sheet must contain 1 to 200 cues.")
    }

    val normalizedCues = ArrayList<TransferCue>(transfer.cues.size)
    val cues = ArrayList<Cue>(transfer.cues.size)
    for ((index, cue) in transfer.cues.withIndex()) {
        val minute = parseTime(cue.time)
            ?: return TransferResult.Invalid("Cue ${index + 1} needs a 24-hour time such as 09:30.")
        val title = cue.title.trim()
        if (title.length !in 1..120 || title.any(Char::isISOControl)) {
            return TransferResult.Invalid("Cue ${index + 1} needs a title of 1 to 120 characters on one line.")
        }
        val note = cue.note.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (note.length > 1000 || note.any { it.isISOControl() && it != '\n' && it != '\t' }) {
            return TransferResult.Invalid("Cue ${index + 1} needs a plain-text note of up to 1,000 characters.")
        }
        normalizedCues += TransferCue(formatTime(minute.toLong()), title, note)
        cues += Cue((index + 1).toString(), minute, title, note)
    }
    val normalized = transfer.copy(name = name, cues = normalizedCues)
    val digest = fingerprint(Json.encodeToString(normalized).encodeToByteArray())
    return TransferResult.Valid(digest, SavedRun("import-$digest", name, RunSheet(cues)))
}
