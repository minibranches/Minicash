package com.uramos.minicash

import com.uramos.minicash.data.update.NoteSpan
import com.uramos.minicash.data.update.parseReleaseNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    private val notes = """
        ### Novedades
        - **Quincenas abre donde toca.** Abre con la del último pago.
        - Sin `arrastre` manual.

        ### Interno
        - `Fortnight`, con pruebas.

        ---
        **English:** Paydays now opens on the right pay period.
    """.trimIndent()

    @Test
    fun `lee secciones y puntos con negritas y sin la seccion interna`() {
        val sections = parseReleaseNotes(notes, english = false)
        assertEquals(listOf("Novedades"), sections.map { it.title })
        val blocks = sections.single().blocks
        assertEquals(2, blocks.size)
        assertTrue(blocks.all { it.bullet })
        assertEquals(
            listOf(NoteSpan("Quincenas abre donde toca.", true), NoteSpan(" Abre con la del último pago.", false)),
            blocks[0].spans
        )
        assertEquals(listOf(NoteSpan("Sin arrastre manual.", false)), blocks[1].spans)
    }

    @Test
    fun `en ingles muestra solo el resumen en ingles`() {
        val block = parseReleaseNotes(notes, english = true).single().blocks.single()
        assertEquals(listOf(NoteSpan("Paydays now opens on the right pay period.", false)), block.spans)
    }

    @Test
    fun `en ingles sin resumen se queda con el espanol`() {
        assertEquals("Novedades", parseReleaseNotes("### Novedades\n- Algo", english = true).single().title)
    }

    @Test
    fun `un texto sin formato queda como parrafo`() {
        val section = parseReleaseNotes("Arreglos varios.", english = false).single()
        assertEquals(null, section.title)
        assertEquals(false, section.blocks.single().bullet)
    }

    @Test
    fun `una negrita sin pareja no rompe el texto`() {
        val block = parseReleaseNotes("- Precio **especial", english = false).single().blocks.single()
        assertEquals(listOf(NoteSpan("Precio especial", false)), block.spans)
    }

    @Test
    fun `las notas vacias no dan secciones`() {
        assertTrue(parseReleaseNotes("", english = false).isEmpty())
    }

    @Test
    fun `el encabezado con la version no se repite`() {
        val sections = parseReleaseNotes("## Minicash 1.9.0\nResumen.\n\n### Novedades\n- Algo", english = false)
        assertEquals(listOf(null, "Novedades"), sections.map { it.title })
    }
}
