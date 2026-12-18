package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.Xml
import com.example.AppConfig
import com.example.data.model.HabitType
import com.example.data.model.ImportedDayDraft
import com.example.data.model.ImportedHabitDraft
import com.example.data.model.ParsedTrackerImport
import com.example.data.model.SprintDateUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.ConnectException
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

private const val TAG = "PdfTrackerImport"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_FILE_BYTES = 18 * 1024 * 1024 // Stay safely under 20MB inline limit
private const val MAX_EXTRACTED_TEXT_CHARS = 120_000

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private sealed interface ExtractedDocument {
    data class BinaryMedia(val bytes: ByteArray, val mimeType: String, val displayName: String) : ExtractedDocument
    data class StructuredText(val text: String, val displayName: String, val kindLabel: String) : ExtractedDocument
}

class PdfTrackerImportService {

    private val trackerResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "isTracker" to Schema.boolean(
                description = "True if the input describes habits, routines, goals, or an accountability tracker; false otherwise."
            ),
            "reason" to Schema.string(
                description = "Short explanation if isTracker is false.",
                nullable = true
            ),
            "ownerName" to Schema.string(
                description = "Tracker owner's name from header, or empty string if absent."
            ),
            "partnerName" to Schema.string(
                description = "Accountability partner's name from header, or empty string if absent."
            ),
            "sprintTitle" to Schema.string(
                description = "Human-readable sprint title such as 'Dec 16 - Dec 31, 2026' or '14-Day Focus Sprint'."
            ),
            "startDate" to Schema.string(
                description = "Sprint start date in strict YYYY-MM-DD format."
            ),
            "endDate" to Schema.string(
                description = "Sprint end date in strict YYYY-MM-DD format."
            ),
            "habits" to Schema.array(
                description = "Ordered list of habits extracted from the tracker or prompt.",
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(
                            description = "Clean readable habit name with duration/distance target moved to target field."
                        ),
                        "type" to Schema.enumeration(
                            values = listOf("TO_PURSUE", "TO_QUIT"),
                            description = "TO_PURSUE for positive habits, TO_QUIT for habits to avoid."
                        ),
                        "identity" to Schema.string(
                            description = "Identity label such as 'Athlete & Energized', or empty string."
                        ),
                        "target" to Schema.string(
                            description = "Extracted target like '3 hrs', '1.5 hrs', '5k', '2L', or empty string."
                        )
                    )
                )
            ),
            "days" to Schema.array(
                description = "Any days that already have check-ins, ratings, or daily wins filled in.",
                items = Schema.obj(
                    properties = mapOf(
                        "date" to Schema.string(description = "ISO date YYYY-MM-DD."),
                        "doneHabitNames" to Schema.array(
                            items = Schema.string(),
                            description = "Exact habit names from the habits array that are ticked/completed on this date."
                        ),
                        "freshness" to Schema.integer(
                            description = "After-Sleep Freshness 1-10 if filled, else null.",
                            nullable = true
                        ),
                        "dayRating" to Schema.integer(
                            description = "Overall Day Rating 1-10 if filled, else null.",
                            nullable = true
                        ),
                        "win" to Schema.string(
                            description = "Small Daily Win text if filled, else empty string."
                        )
                    ),
                    optionalProperties = listOf("freshness", "dayRating")
                )
            )
        ),
        optionalProperties = listOf("reason")
    )

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = trackerResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun parseTrackerPdf(context: Context, pdfUri: Uri): Result<ParsedTrackerImport> {
        return parseTrackerDocument(context, pdfUri, addToActiveSprint = false)
    }

    suspend fun parseTrackerDocument(
        context: Context,
        uri: Uri,
        addToActiveSprint: Boolean = false
    ): Result<ParsedTrackerImport> {
        return try {
            val extracted = withContext(Dispatchers.IO) {
                extractDocumentContent(context, uri)
            }

            val todayIso = SprintDateUtils.todayIso()
            val defaultEnd = SprintDateUtils.formatIso(
                (SprintDateUtils.parseOrNull(todayIso) ?: java.time.LocalDate.now()).plusDays(13)
            )

            val prompt = when (extracted) {
                is ExtractedDocument.BinaryMedia -> content {
                    inlineData(extracted.bytes, extracted.mimeType)
                    text(buildDocumentPrompt(extracted.displayName, extracted.mimeType, todayIso, defaultEnd, null))
                }
                is ExtractedDocument.StructuredText -> content {
                    text(buildDocumentPrompt(extracted.displayName, extracted.kindLabel, todayIso, defaultEnd, extracted.text))
                }
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response. Please try again or add habits manually."))
            }

            val sourceLabel = when (extracted) {
                is ExtractedDocument.BinaryMedia -> extracted.displayName.ifBlank { "tracker file" }
                is ExtractedDocument.StructuredText -> extracted.displayName.ifBlank { extracted.kindLabel }
            }
            val parsed = parseStructuredJson(
                rawJson = jsonString,
                addToActiveSprint = addToActiveSprint,
                sourceLabel = sourceLabel,
                fallbackNotTrackerMsg = "This file doesn't look like a habit tracker or routine list."
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Document parsing timed out after fallback", e)
            Result.failure(Exception("Reading your file took too long. Check your connection and try again, or add habits manually."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Document import failed", e)
            Result.failure(Exception(friendlyAiError(e)))
        }
    }

    suspend fun parseNaturalHabitRequest(
        textPrompt: String,
        audioBytes: ByteArray? = null,
        audioMimeType: String = "audio/mp4",
        activeSprintTitle: String?,
        activeSprintStart: String?,
        activeSprintEnd: String?,
        addToActiveSprint: Boolean
    ): Result<ParsedTrackerImport> {
        val cleanText = textPrompt.trim()
        if (cleanText.isBlank() && (audioBytes == null || audioBytes.isEmpty())) {
            return Result.failure(IllegalArgumentException("Tell or type at least one habit you want to build or quit."))
        }
        if (audioBytes != null && audioBytes.size > MAX_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("That voice recording is too long. Try a shorter clip under a few minutes."))
        }

        return try {
            val todayIso = SprintDateUtils.todayIso()
            val defaultEnd = SprintDateUtils.formatIso(
                (SprintDateUtils.parseOrNull(todayIso) ?: java.time.LocalDate.now()).plusDays(13)
            )
            val sprintContext = if (!activeSprintTitle.isNullOrBlank() && !activeSprintStart.isNullOrBlank() && !activeSprintEnd.isNullOrBlank()) {
                "User's current sprint: \"$activeSprintTitle\" ($activeSprintStart to $activeSprintEnd)."
            } else {
                "Default dates if none specified: startDate=$todayIso, endDate=$defaultEnd."
            }

            val instructions = """
                You are SprintCircle's habit planner. Turn the user's spoken audio and/or text into structured habits for their tracker as strict JSON.
                Context: Today is $todayIso. $sprintContext
                Rules:
                1. If the user's request mentions habits, routines, goals, health, study, work, or behaviors to build or quit, set isTracker = true. Only set isTracker = false if the audio/text has zero actionable habit/routine intent, and explain politely in reason.
                2. ownerName = "", partnerName = "" unless explicitly stated.
                3. If dates or duration are mentioned (e.g. "2 weeks", "30 days", "this month"), compute startDate and endDate (YYYY-MM-DD) starting today ($todayIso) and a crisp sprintTitle; otherwise use startDate = ${activeSprintStart ?: todayIso}, endDate = ${activeSprintEnd ?: defaultEnd}, and a concise sprintTitle.
                4. Extract each habit cleanly:
                   - Keep `name` crisp and action-oriented (e.g., "Morning Run", "No Added Sugar", "Deep Work").
                   - Put numeric targets or durations in `target` (e.g., "30 mins", "2L", "5 km", "8 hrs") or "" if none.
                   - Set `type` to "TO_PURSUE" for positive habits or "TO_QUIT" for habits to avoid / quit / limit (e.g., "stop scrolling", "no caffeine after 2pm", "quit smoking").
                   - Infer a motivating 2-3 word `identity` label when helpful (e.g., "Energized Athlete", "Focused Builder") or "".
                5. Leave `days` as an empty array [] unless the user explicitly mentions already completing items on specific dates.
            """.trimIndent()

            val prompt = content {
                if (audioBytes != null && audioBytes.isNotEmpty()) {
                    inlineData(audioBytes, audioMimeType)
                }
                if (cleanText.isNotBlank()) {
                    text("$instructions\n\nUser note:\n$cleanText")
                } else {
                    text("$instructions\n\nListen carefully to the user's attached voice recording and extract all habits they described.")
                }
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response. Please try again."))
            }

            val sourceLabel = if (audioBytes != null && audioBytes.isNotEmpty()) "Gemini voice" else "Gemini text"
            val parsed = parseStructuredJson(
                rawJson = jsonString,
                addToActiveSprint = addToActiveSprint,
                sourceLabel = sourceLabel,
                fallbackNotTrackerMsg = "Tell me the habits or goals you'd like to track (for example: \"Read 20 pages daily and quit late-night snacking\")."
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Natural habit parsing timed out", e)
            Result.failure(Exception("Gemini took too long to respond. Check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Natural habit generation failed", e)
            Result.failure(Exception(friendlyAiError(e)))
        }
    }

    private fun buildDocumentPrompt(
        displayName: String,
        kindLabel: String,
        todayIso: String,
        defaultEndIso: String,
        extractedBody: String?
    ): String {
        val header = """
            Analyze this accountability / habit tracker or schedule document ("$displayName", format: $kindLabel) and extract its structured habit sprint data as strict JSON.
            Today's date is $todayIso.
            Rules:
            1. If the file contains habits, routines, recurring tasks, wellness trackers, or goals, set isTracker = true. Only set isTracker = false if it is completely unrelated (e.g. a receipt or blank file) and explain briefly in reason.
            2. Extract ownerName and partnerName from the header/title if present (otherwise empty string).
            3. Extract sprint startDate and endDate in YYYY-MM-DD format and a clean sprintTitle. If the file has no explicit dates, use startDate=$todayIso and endDate=$defaultEndIso.
            4. For each habit row/column:
               - Keep `name` clean and human-readable.
               - Move explicit numeric targets or durations (like "3 hrs", "1.5 hrs", "5k", "30 mins", "2L") into `target` while keeping `name` natural and readable.
               - Classify `type` as "TO_PURSUE" (positive habit to do) or "TO_QUIT" (habit to avoid / stay clean from).
               - Extract the `identity` label if present (e.g., "Athlete & Energized", "Mindful & Present"), or empty string.
            5. In the `days` array, include ONLY dates that have at least one checked/completed habit, a freshness rating (1-10), an overall day rating (1-10), or a non-empty Small Daily Win. Match `doneHabitNames` to the exact `name` strings you put in `habits`.
        """.trimIndent()

        return if (extractedBody != null) {
            "$header\n\n--- EXTRACTED DOCUMENT CONTENT ---\n$extractedBody"
        } else {
            header
        }
    }

    private fun extractDocumentContent(context: Context, uri: Uri): ExtractedDocument {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(context, uri).ifBlank { "tracker_file" }
        val mime = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > MAX_FILE_BYTES) {
                    throw IllegalArgumentException("That file is over 18 MB. Please pick a smaller document or spreadsheet.")
                }
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: throw IllegalArgumentException("Couldn't read the selected file.")

        if (bytes.isEmpty()) {
            throw IllegalArgumentException("The selected file appears to be empty.")
        }

        // 1. PDF or Image -> send directly as inlineData to multimodal Gemini
        if (mime == "application/pdf" || ext == "pdf") {
            return ExtractedDocument.BinaryMedia(bytes, "application/pdf", displayName)
        }
        if (mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp", "heic", "heif", "gif", "bmp")) {
            val resolvedMime = if (mime.startsWith("image/")) mime else when (ext) {
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                else -> "image/png"
            }
            return ExtractedDocument.BinaryMedia(bytes, resolvedMime, displayName)
        }

        // 2. Excel OOXML (.xlsx / .xlsm)
        if (ext in setOf("xlsx", "xlsm") || mime.contains("spreadsheetml")) {
            val text = extractXlsxText(bytes)
            if (text.isBlank()) {
                throw IllegalArgumentException("That Excel workbook appears to have no readable cells.")
            }
            return ExtractedDocument.StructuredText(text, displayName, "Excel Spreadsheet (.xlsx)")
        }

        // 3. Word OOXML (.docx)
        if (ext == "docx" || mime.contains("wordprocessingml")) {
            val text = extractDocxText(bytes)
            if (text.isBlank()) {
                throw IllegalArgumentException("That Word document appears to be empty.")
            }
            return ExtractedDocument.StructuredText(text, displayName, "Word Document (.docx)")
        }

        // 4. OpenDocument (.ods / .odt)
        if (ext in setOf("ods", "odt") || mime.contains("oasis.opendocument")) {
            val text = extractOpenDocumentText(bytes)
            if (text.isBlank()) {
                throw IllegalArgumentException("That OpenDocument file appears to be empty.")
            }
            return ExtractedDocument.StructuredText(text, displayName, "OpenDocument (.$ext)")
        }

        // 5. Legacy binary .xls / .doc check (cannot be reliably unzipped as OOXML)
        if (ext in setOf("xls", "doc") && looksBinary(bytes)) {
            throw IllegalArgumentException("Legacy .$ext binary files aren't supported directly — save or export it as .xlsx, .csv, .docx, or PDF.")
        }

        // 6. Plain-text formats (.csv, .tsv, .txt, .md, .json, .xml, .html, .rtf, etc.)
        if (mime.startsWith("text/") ||
            ext in setOf("csv", "tsv", "txt", "md", "markdown", "json", "xml", "html", "htm", "rtf", "yaml", "yml", "log") ||
            !looksBinary(bytes)
        ) {
            val decoded = String(bytes, StandardCharsets.UTF_8)
                .take(MAX_EXTRACTED_TEXT_CHARS)
                .trim()
            if (decoded.isBlank()) {
                throw IllegalArgumentException("The selected file has no readable text.")
            }
            return ExtractedDocument.StructuredText(
                text = decoded,
                displayName = displayName,
                kindLabel = mime.ifBlank { ext.uppercase(Locale.ROOT).ifBlank { "Text" } }
            )
        }

        throw IllegalArgumentException(
            "Unsupported binary format (.$ext). Try Excel (.xlsx / .csv), Word (.docx), PDF, text, or an image."
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx).orEmpty()
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    }

    private fun looksBinary(bytes: ByteArray): Boolean {
        val sampleSize = minOf(bytes.size, 2048)
        var suspicious = 0
        for (i in 0 until sampleSize) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return true
            if (b < 0x09 || (b in 0x0E..0x1F && b != 0x1B)) {
                suspicious++
            }
        }
        return suspicious > sampleSize / 10
    }

    private fun extractXlsxText(bytes: ByteArray): String {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name
                if (!entry.isDirectory && (
                        name == "xl/sharedStrings.xml" ||
                        name == "xl/workbook.xml" ||
                        (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
                    )
                ) {
                    entries[name] = zis.readBytes()
                }
                zis.closeEntry()
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetPaths = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedBy { path ->
                path.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: Int.MAX_VALUE
            }

        val sb = StringBuilder()
        sheetPaths.forEachIndexed { idx, path ->
            val sheetBytes = entries[path] ?: return@forEachIndexed
            sb.append("=== Sheet ${idx + 1} ===\n")
            parseWorksheetRows(sheetBytes, sharedStrings, sb)
            if (sb.length >= MAX_EXTRACTED_TEXT_CHARS) {
                return sb.substring(0, MAX_EXTRACTED_TEXT_CHARS)
            }
            sb.append("\n")
        }
        return sb.toString().take(MAX_EXTRACTED_TEXT_CHARS).trim()
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "si") {
                        inSi = true
                        current.setLength(0)
                    } else if (inSi && local == "t") {
                        inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "t") {
                        inT = false
                    } else if (local == "si") {
                        list.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetRows(
        xmlBytes: ByteArray,
        sharedStrings: List<String>,
        out: StringBuilder
    ) {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val rowCells = mutableListOf<String>()
        var cellType = ""
        var inValue = false
        var inInlineT = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.length < MAX_EXTRACTED_TEXT_CHARS) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    when (local) {
                        "row" -> rowCells.clear()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuf.setLength(0)
                        }
                        "v" -> {
                            inValue = true
                            valueBuf.setLength(0)
                        }
                        "t" -> if (cellType == "inlineStr") {
                            inInlineT = true
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineT) {
                        valueBuf.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    when (local) {
                        "v" -> inValue = false
                        "t" -> inInlineT = false
                        "c" -> {
                            val raw = valueBuf.toString().trim()
                            val resolved = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                "b" -> if (raw == "1") "TRUE" else "FALSE"
                                else -> raw
                            }.replace('\n', ' ').trim()
                            rowCells.add(resolved)
                        }
                        "row" -> {
                            if (rowCells.any { it.isNotBlank() }) {
                                out.append(rowCells.joinToString(" | ")).append('\n')
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun extractDocxText(bytes: ByteArray): String {
        val docBytes = readZipEntry(bytes, "word/document.xml") ?: return ""
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(docBytes), "UTF-8")

        val out = StringBuilder()
        var inText = false
        var inTableCell = false
        val paraBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.length < MAX_EXTRACTED_TEXT_CHARS) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    when (local) {
                        "tc" -> inTableCell = true
                        "p" -> paraBuf.setLength(0)
                        "t" -> inText = true
                        "tab" -> paraBuf.append('\t')
                        "br" -> paraBuf.append(' ')
                    }
                }
                XmlPullParser.TEXT -> if (inText) paraBuf.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    when (local) {
                        "t" -> inText = false
                        "p" -> {
                            val line = paraBuf.toString().trim()
                            if (line.isNotBlank()) {
                                out.append(line)
                                out.append(if (inTableCell) " | " else "\n")
                            }
                        }
                        "tr" -> out.append('\n')
                        "tc" -> inTableCell = false
                    }
                }
            }
            event = parser.next()
        }
        return out.toString().take(MAX_EXTRACTED_TEXT_CHARS).trim()
    }

    private fun extractOpenDocumentText(bytes: ByteArray): String {
        val contentXml = readZipEntry(bytes, "content.xml") ?: return ""
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(contentXml), "UTF-8")

        val out = StringBuilder()
        var inP = false
        val pBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.length < MAX_EXTRACTED_TEXT_CHARS) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    if (local == "p") {
                        inP = true
                        pBuf.setLength(0)
                    }
                }
                XmlPullParser.TEXT -> if (inP) pBuf.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfterLast(':')
                    when (local) {
                        "p" -> {
                            inP = false
                            val line = pBuf.toString().trim()
                            if (line.isNotBlank()) out.append(line).append(" | ")
                        }
                        "table-row" -> out.append('\n')
                    }
                }
            }
            event = parser.next()
        }
        return out.toString().take(MAX_EXTRACTED_TEXT_CHARS).trim()
    }

    private fun readZipEntry(zipBytes: ByteArray, entryName: String): ByteArray? {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.name == entryName) {
                    return zis.readBytes()
                }
                zis.closeEntry()
            }
        }
        return null
    }

    private fun friendlyAiError(e: Exception): String {
        if (e is IllegalArgumentException) {
            return e.message ?: "We couldn't find habits in that input."
        }
        if (e is JSONException) {
            return "Gemini returned an unexpected format. Please try again or rephrase your request slightly."
        }
        if (e is SecurityException) {
            return "SprintCircle couldn't access that file anymore. Please pick it again."
        }
        val msg = e.message.orEmpty().lowercase(Locale.ROOT)
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException ||
                "deadline exceeded" in msg || "timed out" in msg || "timeout" in msg ->
                "Gemini took too long to respond. Check your connection or try a smaller file or shorter prompt."
            "app check" in msg || "attestation" in msg || "401" in msg || "403" in msg ||
                "permission_denied" in msg || "unauthenticated" in msg ->
                "Device verification (App Check) couldn't authorize Gemini on this build. Check your internet connection or use an officially signed build."
            e is QuotaExceededException || "quota" in msg || "resource_exhausted" in msg ||
                "429" in msg || "rate limit" in msg || "too many requests" in msg ->
                "Gemini usage limit reached right now. Wait a few seconds and try again."
            "404" in msg || "not_found" in msg ->
                "Gemini service is temporarily unavailable. Please try again in a moment."
            "400" in msg || "invalid_argument" in msg || "too large" in msg || "payload" in msg ->
                "Gemini couldn't read that file or voice clip size. Keep files under 18 MB and voice clips under 2 minutes."
            e is UnknownHostException || e is ConnectException ||
                "network" in msg || "unable to resolve host" in msg || "connect" in msg ||
                "offline" in msg || "unavailable" in msg || "503" in msg ->
                "You appear to be offline or your connection dropped. Connect to the internet to ask Gemini, or add habits manually."
            else -> e.message?.takeIf { it.isNotBlank() && it.length <= 180 }
                ?: "Gemini couldn't process that request. Try again, pick another file, or add habits manually."
        }
    }

    private fun parseStructuredJson(
        rawJson: String,
        addToActiveSprint: Boolean,
        sourceLabel: String,
        fallbackNotTrackerMsg: String
    ): ParsedTrackerImport {
        val root = JSONObject(rawJson)
        val isTracker = root.optBoolean("isTracker", true)
        if (!isTracker) {
            val reason = root.optString("reason", "").ifBlank { fallbackNotTrackerMsg }
            throw IllegalArgumentException(reason)
        }

        val ownerName = root.optString("ownerName", "").trim()
        val partnerName = root.optString("partnerName", "").trim()
        val rawStart = root.optString("startDate", "").trim()
        val rawEnd = root.optString("endDate", "").trim()
        val startDate = if (SprintDateUtils.parseOrNull(rawStart) != null) rawStart else SprintDateUtils.todayIso()
        val endDate = if (SprintDateUtils.parseOrNull(rawEnd) != null && rawEnd >= startDate) {
            rawEnd
        } else {
            val s = SprintDateUtils.parseOrNull(startDate) ?: java.time.LocalDate.now()
            SprintDateUtils.formatIso(s.plusDays(13))
        }

        val sprintTitle = root.optString("sprintTitle", "").trim().ifBlank {
            val s = SprintDateUtils.parseOrNull(startDate)
            val e = SprintDateUtils.parseOrNull(endDate)
            if (s != null && e != null) SprintDateUtils.formatSprintTitle(s, e)
            else AppConfig.DEFAULT_SPRINT_TITLE
        }

        val habitsArray = root.optJSONArray("habits")
        val habits = mutableListOf<ImportedHabitDraft>()
        if (habitsArray != null) {
            for (i in 0 until habitsArray.length()) {
                val obj = habitsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                val type = HabitType.fromRaw(obj.optString("type", "TO_PURSUE"))
                val identity = obj.optString("identity", "").trim()
                val target = obj.optString("target", "").trim()
                habits.add(
                    ImportedHabitDraft(
                        tempId = UUID.randomUUID().toString(),
                        name = name,
                        type = type,
                        identity = identity,
                        target = target
                    )
                )
            }
        }

        if (habits.isEmpty()) {
            throw IllegalArgumentException("We couldn't find any habits in that input. Try describing them or picking another file.")
        }

        val daysArray = root.optJSONArray("days")
        val days = mutableListOf<ImportedDayDraft>()
        if (daysArray != null) {
            for (i in 0 until daysArray.length()) {
                val obj = daysArray.optJSONObject(i) ?: continue
                val date = obj.optString("date", "").trim()
                if (SprintDateUtils.parseOrNull(date) == null) continue
                val doneArr = obj.optJSONArray("doneHabitNames")
                val doneNames = mutableListOf<String>()
                if (doneArr != null) {
                    for (j in 0 until doneArr.length()) {
                        val n = doneArr.optString(j, "").trim()
                        if (n.isNotBlank()) doneNames.add(n)
                    }
                }
                val freshness = if (obj.has("freshness") && !obj.isNull("freshness")) {
                    obj.optInt("freshness").takeIf { it in 1..10 }
                } else null
                val dayRating = if (obj.has("dayRating") && !obj.isNull("dayRating")) {
                    obj.optInt("dayRating").takeIf { it in 1..10 }
                } else null
                val win = obj.optString("win", "").trim()

                days.add(
                    ImportedDayDraft(
                        date = date,
                        doneHabitNames = doneNames,
                        freshness = freshness,
                        dayRating = dayRating,
                        win = win
                    )
                )
            }
        }

        return ParsedTrackerImport(
            ownerName = ownerName,
            partnerName = partnerName,
            sprintTitle = sprintTitle,
            startDate = startDate,
            endDate = endDate,
            habits = habits,
            days = days,
            addToActiveSprint = addToActiveSprint,
            sourceLabel = sourceLabel
        )
    }
}
