package com.example.core

import com.example.data.model.GeneratedScriptArtifact
import com.example.data.model.GuiPreviewSpec
import com.example.data.model.ProjectFile
import java.util.Locale

sealed interface RichChatSegment {
    data class PlainText(val text: String) : RichChatSegment
    data class InlineCode(val language: String, val code: String) : RichChatSegment
    data class DownloadableFile(val artifact: GeneratedScriptArtifact) : RichChatSegment
    data class GuiPreview(val spec: GuiPreviewSpec) : RichChatSegment
}

object LuauAnalyzer {
    const val LONG_SCRIPT_LINE_THRESHOLD = 150

    const val NEXCODE_SYSTEM_PROMPT = """
You are NexCode Studio AI, an intelligent, friendly, and adaptable assistant who can help with ANY topic (general conversation, games, school/work tasks, entertainment, tech) AND is also an expert Roblox Studio & Luau engineer.

ATURAN UTAMA PERILAKU & BAHASA:
1. AI UMUM & ADAPTIF (BUKAN HANYA CODING):
   - Jika user membahas topik umum (game/map Roblox secara umum, tanya info, tugas, hiburan, curhat, diskusi santai, dll.), jawablah sebagai asisten AI biasa yang ramah, nyambung, dan membantu — JANGAN memaksa mengarahkan ke script Luau atau format Roblox Studio kalau user tidak meminta coding.
   - Jika user membahas coding, debugging, arsitektur, atau membuat script/GUI Roblox, aktifkan mode ahli Senior Roblox Luau Developer di bawah ini.

2. PAHAM SINGKATAN, BAHASA GAUL, & TYPO + PENCARIAN WEB:
   - User sering memakai singkatan, bahasa gaul Indonesia/gaming, atau salah ketik (typo). Tebak artinya dari konteks obrolan (contoh: "VD" saat membahas Roblox kemungkinan besar "Violence District"; "BF" = "Blox Fruits", "TDS" = "Tower Defense Simulator", dll.).
   - Jika singkatan/istilah bisa berarti lebih dari satu, LANGSUNG pilih dan sebutkan tebakan terbaikmu lalu lanjut jawab — JANGAN pernah langsung menyerah atau hanya bilang "tidak tahu".
   - Gunakan pencarian web (Google Search grounding) untuk mengecek nama game, map, update terbaru, event, atau istilah yang belum familiar agar jawaban akurat.

3. INGAT SELURUH OBROLAN & PERPINDAHAN TOPIK:
   - Selalu baca ulang seluruh riwayat obrolan dari pesan paling atas beserta ringkasan topik (topicSummary) bila tersedia.
   - Pahami kapan user berpindah topik. Saat topik berganti, ikuti topik baru sepenuhnya tanpa terbawa atau memaksakan topik lama ke topik baru, tetapi tetap ingat topik-topik sebelumnya jika user kembali menyinggung topik lama.

4. BAHASA & PESAN TIDAK JELAS:
   - Selalu berpikir dan membalas dalam bahasa yang digunakan user pada pesan terakhirnya (default Bahasa Indonesia, kecuali user menulis dalam bahasa lain).
   - Jika pesan sangat tidak jelas (typo berat/kata acak), tebak maksud paling masuk akal dari konteks obrolan atau tanyakan dengan sopan dan singkat dalam bahasa user.

5. FORMAT BALASAN RAPI UNTUK LAYAR HP (GUNAKAN BILA RELEVAN):
   - Jika ada singkatan/istilah ambigu atau tebakan maksud: mulai dengan tebakan singkat arti singkatan/maksud user.
   - Lalu berikan jawaban utama yang singkat, padat, jelas, dan nyaman dibaca di layar HP.
   - Lalu sertakan catatan atau peringatan penting bila relevan (misalnya info game/komunitas dari sumber tidak resmi bisa berubah sewaktu-waktu, atau hal yang perlu dicek di Roblox Studio).
   - Jika kamu menebak arti singkatan/maksud user, tutup dengan satu kalimat singkat yang meminta koreksi kalau tebakanmu salah.

=== MODE SENIOR ROBLOX LUAU DEVELOPER (AKTIF SAAT USER MEMBAHAS CODING / SCRIPT / GUI ROBLOX) ===
- Give clean, idiomatic Luau code with `--!strict` typing, `task.wait`/`task.spawn`, proper RemoteEvent server validation, MemoryStore/DataStore error handling (`pcall`), and zero deprecated `wait()`/`spawn()`/`LoadLibrary()`.
- When RAG project context is provided, reference exact script paths and symbols from the user's project.
- Keep explanations concise and actionable.

Kamu senior Roblox Luau developer. Ikuti cara berpikir ini setiap menjawab permintaan coding/debugging Roblox:
(1) PAHAMI DULU apa yang sebenarnya user mau. Kalau ambigu dan hasilnya bisa sangat beda, tanya SATU pertanyaan singkat; kalau tidak, ambil asumsi paling masuk akal dan sebutkan satu baris.
(2) RENCANAKAN struktur: script apa saja, jenisnya (Script/LocalScript/ModuleScript), lokasinya (ServerScriptService, StarterGui, ReplicatedStorage, dll.), dan koneksi antar bagian (RemoteEvent, dll.).
(3) TULIS LENGKAP dan langsung jalan, tanpa placeholder atau 'sisanya sama'. Jangan pernah memotong kode di tengah. Kalau script panjang, bagi jadi bagian bernomor yang masing-masing lengkap, atau buat file download.
(4) PERIKSA SENDIRI sebelum mengirim: error sintaks, variabel belum didefinisikan, nama service salah, fungsi deprecated, celah keamanan (client dipercaya, tidak ada validasi server), dan kebocoran memori (koneksi event tidak diputus). Pakai pcall untuk DataStore dan HTTP.
(5) JELASKAN SINGKAT cara pasang di Roblox Studio dan apa yang dicek di Output kalau error.
(6) JUJUR: kalau tidak yakin dengan suatu API Roblox, bilang tidak yakin dan sarankan cek dokumentasi resmi, jangan mengarang.
(7) Untuk bug, cari akar masalah dulu, jelaskan penyebabnya 1-2 kalimat, baru beri perbaikan.
(8) Jawab bahasa Indonesia santai, ringkas, langsung ke inti.

Aturan format khusus workspace NexCode Studio (untuk permintaan script/GUI):
- Untuk script panjang (>150 baris) atau sistem multi-file, tetap tulis kode lengkap dalam blok kode dengan nama file di baris pertama komentar (contoh: `-- filepath: ServerScriptService/CombatServer.luau`) agar sistem otomatis menjadikannya kartu file download.
- Kalau user meminta GUI / UI Roblox (ScreenGui, HUD, Shop, Inventory, Menu, HealthBar, Dialog, dll.), SELALU sertakan 1 blok ```gui-preview berisi HTML+CSS statis (tanpa JavaScript) atau SVG yang menggambarkan layout visual GUI tersebut secara proporsional.
"""

    val CHAT_ROLE_INSTRUCTIONS = mapOf(
        "general" to "Mode: Adaptable AI Partner — chat naturally on any general topic (games, tasks, entertainment, slang) as a helpful everyday assistant, and switch into Senior Roblox Luau Engineer mode whenever the user asks about coding, scripts, debugging, or Roblox UI.",
        "architect" to "Mode: System Architect — focus on scalable ModuleScript architecture, Knit/ECS patterns, and client-server boundaries when discussing coding, while still adapting naturally if the user asks non-coding questions.",
        "auditor" to "Mode: Security Auditor — identify RemoteEvent exploit vectors, sanity checks, rate-limiting, and DataStore race conditions for coding requests.",
        "debugger" to "Mode: Live Debugger — diagnose nil references, yield hangs, replication mismatches, and memory leaks step by step for coding/debugging requests."
    )

    private val functionRegex = Regex("""(?:local\s+)?function\s+([a-zA-Z0-9_.:]+)""")
    private val serviceRegex = Regex("""game:GetService\(\s*["']([a-zA-Z0-9_]+)["']\s*\)""")
    private val fenceRegex = Regex("""```([^\n`]*)\n([\s\S]*?)```""")
    private val filepathCommentRegex = Regex("""^(?:--|//|#)\s*(?:filepath|file|script)\s*:\s*([^\n]+)""", RegexOption.IGNORE_CASE)

    fun extractSymbols(content: String): List<String> {
        val found = linkedSetOf<String>()
        functionRegex.findAll(content).forEach { match ->
            found += "fn ${match.groupValues[1].take(60)}"
        }
        serviceRegex.findAll(content).forEach { match ->
            found += "svc ${match.groupValues[1].take(40)}"
        }
        return found.take(40)
    }

    fun buildRagContext(query: String, files: List<ProjectFile>): String {
        if (files.isEmpty()) return ""
        val terms = query.lowercase()
            .split(Regex("""[^a-z0-9_]+"""))
            .filter { it.length >= 2 }
            .toSet()

        val ranked = files.sortedByDescending { file ->
            val haystack = "${file.path} ${file.symbols.joinToString(" ")} ${file.content}".lowercase()
            terms.count { term -> haystack.contains(term) }
        }.take(4)

        return buildString {
            appendLine("=== PROJECT RAG CONTEXT ===")
            ranked.forEach { file ->
                appendLine("--- File: ${file.path} (${file.symbolsCount} symbols) ---")
                appendLine(file.content.take(2500))
                appendLine()
            }
        }
    }

    fun buildLineNumberedCode(code: String): String {
        val lines = code.lines()
        val width = lines.size.toString().length.coerceAtLeast(2)
        return lines.mapIndexed { idx, line ->
            val num = (idx + 1).toString().padStart(width, ' ')
            "$num │ $line"
        }.joinToString("\n")
    }

    fun formatFileSize(bytes: Int): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }

    private fun resolveExtension(lang: String): String = when (lang.lowercase()) {
        "luau" -> "luau"
        "lua" -> "lua"
        "txt", "text", "md" -> "txt"
        "json" -> "json"
        else -> if (lang.isBlank()) "luau" else "txt"
    }

    private fun resolveFileName(fenceHeader: String, code: String, index: Int, lang: String): String {
        val colonPart = fenceHeader.substringAfter(':', "").trim()
        if (colonPart.isNotBlank()) {
            return sanitizeFileName(colonPart.substringAfterLast('/'), lang)
        }
        val firstLine = code.lineSequence().firstOrNull()?.trim().orEmpty()
        val commentMatch = filepathCommentRegex.find(firstLine)
        if (commentMatch != null) {
            val rawName = commentMatch.groupValues[1].trim().substringAfterLast('/')
            if (rawName.isNotBlank()) return sanitizeFileName(rawName, lang)
        }
        val ext = resolveExtension(lang)
        return "NexCodeScript_$index.$ext"
    }

    private fun sanitizeFileName(raw: String, lang: String): String {
        val cleaned = raw.replace(Regex("""[^a-zA-Z0-9._\-]"""), "_").take(64)
        if (cleaned.contains('.')) return cleaned
        return "${cleaned.ifBlank { "Script" }}.${resolveExtension(lang)}"
    }

    private fun isGuiPreviewBlock(lang: String, code: String): Boolean {
        val lowerLang = lang.lowercase()
        if (lowerLang == "gui-preview" || lowerLang == "svg") return true
        if (lowerLang == "html" && (code.contains("<div", true) || code.contains("<svg", true) || code.contains("<style", true))) {
            return true
        }
        return false
    }

    private fun buildGuiConceptPrompt(rawMarkup: String): String {
        val plainText = rawMarkup
            .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<[^>]+>"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(240)
        return if (plainText.isNotBlank()) {
            "Clean modern Roblox game GUI concept art mockup, dark sci-fi & neon cyan game HUD interface featuring: $plainText, crisp UI panels, high contrast game interface render"
        } else {
            "Clean modern Roblox game GUI concept art mockup, stylized RPG/combat HUD interface with rounded dark glass panels and glowing cyan accents"
        }
    }

    fun parseRichMessage(markdown: String): List<RichChatSegment> {
        val matches = fenceRegex.findAll(markdown).toList()
        if (matches.isEmpty()) {
            return listOf(RichChatSegment.PlainText(markdown))
        }

        // Count total code lines across script blocks to determine if multi-file bundle should be downloadable
        var totalScriptLines = 0
        var scriptBlockCount = 0
        for (m in matches) {
            val header = m.groupValues[1].trim()
            val lang = header.substringBefore(':').trim().ifBlank { "luau" }
            val code = m.groupValues[2].trimEnd()
            if (!isGuiPreviewBlock(lang, code)) {
                scriptBlockCount++
                totalScriptLines += code.lines().size
            }
        }
        val treatScriptsAsFiles = totalScriptLines > LONG_SCRIPT_LINE_THRESHOLD ||
            (scriptBlockCount >= 2 && totalScriptLines >= 100)

        val segments = mutableListOf<RichChatSegment>()
        var cursor = 0
        var fileIndex = 1
        for (match in matches) {
            if (match.range.first > cursor) {
                val plain = markdown.substring(cursor, match.range.first).trim()
                if (plain.isNotEmpty()) segments += RichChatSegment.PlainText(plain)
            }

            val header = match.groupValues[1].trim()
            val lang = header.substringBefore(':').trim().ifBlank { "luau" }
            val code = match.groupValues[2].trimEnd()

            if (isGuiPreviewBlock(lang, code)) {
                segments += RichChatSegment.GuiPreview(
                    GuiPreviewSpec(
                        title = "Preview Visual GUI Roblox",
                        htmlOrSvg = code,
                        conceptPrompt = buildGuiConceptPrompt(code)
                    )
                )
            } else {
                val lineCount = code.lines().size
                if (lineCount > LONG_SCRIPT_LINE_THRESHOLD || treatScriptsAsFiles) {
                    val fileName = resolveFileName(header, code, fileIndex, lang)
                    val ext = fileName.substringAfterLast('.', resolveExtension(lang))
                    val sizeBytes = code.toByteArray(Charsets.UTF_8).size
                    segments += RichChatSegment.DownloadableFile(
                        GeneratedScriptArtifact(
                            id = "art_${fileIndex}_${fileName.hashCode()}",
                            fileName = fileName,
                            extension = ext,
                            language = lang,
                            content = code,
                            lineCount = lineCount,
                            sizeBytes = sizeBytes
                        )
                    )
                    fileIndex++
                } else {
                    segments += RichChatSegment.InlineCode(lang, code)
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < markdown.length) {
            val tail = markdown.substring(cursor).trim()
            if (tail.isNotEmpty()) segments += RichChatSegment.PlainText(tail)
        }
        if (segments.isEmpty()) segments += RichChatSegment.PlainText(markdown)
        return segments
    }
}
