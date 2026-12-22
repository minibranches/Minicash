package com.uramos.minicash.data.update

/** Tramo de texto de las notas; [bold] resalta la frase clave de un punto. */
data class NoteSpan(val text: String, val bold: Boolean)

/** Un punto de lista o un párrafo. */
data class NoteBlock(val spans: List<NoteSpan>, val bullet: Boolean)

data class NoteSection(val title: String?, val blocks: List<NoteBlock>)

private val HEADING = Regex("""^#{1,6}\s+(.*)$""")
private val BULLET = Regex("""^[-*]\s+(.*)$""")
private val SEPARATOR = Regex("""^-{3,}\s*$""")
private val ENGLISH_PREFIX = Regex("""^\s*\*\*English:\*\*\s*""")

/** Sección de las notas que es para desarrollo y no se muestra en la app. */
private const val INTERNAL_SECTION = "Interno"

/** «Minicash 1.9.0» como encabezado repite el título del diálogo. */
private val VERSION_HEADING = Regex("""^Minicash\s+\d[\d.]*$""", RegexOption.IGNORE_CASE)

/**
 * Convierte las notas de un release (Markdown sencillo) en secciones que se puedan dibujar. Las notas van en español
 * con un resumen en inglés después de una línea «---»: con [english] se muestra ese resumen, si existe; si no, el
 * español. La sección «Interno» se omite y un texto sin formato queda como párrafos.
 */
fun parseReleaseNotes(markdown: String, english: Boolean): List<NoteSection> {
    val lines = markdown.replace("\r\n", "\n").split('\n')
    val cut = lines.indexOfFirst { SEPARATOR.matches(it) }
    val main = if (cut < 0) lines else lines.take(cut)
    val summary = if (cut < 0) "" else lines.drop(cut + 1).joinToString("\n").trim()
    if (english && summary.isNotBlank()) {
        return parseLines(summary.replaceFirst(ENGLISH_PREFIX, "").split('\n'))
    }
    return parseLines(main)
}

private fun parseLines(lines: List<String>): List<NoteSection> {
    val sections = mutableListOf<NoteSection>()
    var title: String? = null
    var blocks = mutableListOf<Pair<String, Boolean>>()

    fun close() {
        if (blocks.isNotEmpty() && !title.equals(INTERNAL_SECTION, ignoreCase = true)) {
            sections += NoteSection(title, blocks.map { (text, bullet) -> NoteBlock(spansOf(text), bullet) })
        }
        blocks = mutableListOf()
    }

    for (line in lines) {
        val heading = HEADING.find(line)
        val bullet = BULLET.find(line)
        when {
            heading != null -> {
                close()
                title = heading.groupValues[1].trim().takeUnless { VERSION_HEADING.matches(it) }
            }
            bullet != null -> blocks += bullet.groupValues[1].trim() to true
            line.isBlank() -> Unit
            // Una línea con sangría continúa el punto anterior
            line.first().isWhitespace() && blocks.lastOrNull()?.second == true ->
                blocks[blocks.lastIndex] = (blocks.last().first + " " + line.trim()) to true
            else -> blocks += line.trim() to false
        }
    }
    close()
    return sections
}

/** Separa las negritas «**así**» y quita las comillas invertidas de código. */
private fun spansOf(text: String): List<NoteSpan> {
    val parts = text.replace("`", "").split("**")
    // Con un «**» sin pareja no hay forma de saber qué iba en negrita: se deja todo normal
    if (parts.size % 2 == 0) return listOf(NoteSpan(parts.joinToString(""), bold = false))
    return parts.mapIndexedNotNull { i, part -> if (part.isEmpty()) null else NoteSpan(part, bold = i % 2 == 1) }
}
