package org.nsh07.pomodoro.foco

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodigoTest {

    private fun error(texto: String): String {
        val c = leerCodigo(texto)
        assertNull(c.codigo, texto)
        return c.error!!
    }

    @Test
    fun `se acepta en minusculas, sin guiones o con espacios, y queda como en el PC`() {
        listOf(
            "ABCD-EFGH-IJKL-2345", "abcd-efgh-ijkl-2345", "abcdefghijkl2345",
            "  ABCD EFGH IJKL 2345\n",
        ).forEach {
            assertEquals(Codigo("ABCD-EFGH-IJKL-2345", null), leerCodigo(it), it)
        }
    }

    @Test
    fun `codigo mal escrito, mensaje claro`() {
        assertEquals("Escribe el código que muestra tu ordenador.", error("  - "))
        assertEquals("El código tiene 16 caracteres y has escrito 12.", error("ABCD-EFGH-IJKL"))
        assertEquals("El código tiene 16 caracteres y has escrito 17.", error("ABCDEFGHIJKL23456"))
        val cero = error("ABCD-EFGH-IJKL-0345")
        assertTrue("«0»" in cero && "0, 1, 8 ni 9" in cero, cero)
        assertTrue("«Ñ»" in error("ñBCD-EFGH-IJKL-2345"))
    }
}
