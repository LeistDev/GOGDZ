package io.github.leistdev.gogdz.data.source.euroki

import org.junit.Assert.assertEquals
import org.junit.Test

class EurokiTextTest {
    @Test
    fun `converts simple arithmetic with delimiters and spacing`() {
        assertEquals(
            "1) 0,72 + 3,018 = 3,738",
            EurokiText.latexToPlain("""\[1)\ 0,72 + 3,018 = 3,738\]"""),
        )
        assertEquals(
            "4) 5,4 :6 = 54 :60 = 54/60 =",
            EurokiText.latexToPlain("""\[4)\ 5,4\ :6 = 54\ \ :60 = \frac{54}{60} =\]"""),
        )
    }

    @Test
    fun `converts mixed fractions roots and symbols`() {
        assertEquals(
            "5) 4 7/10 = 4,7",
            EurokiText.latexToPlain("""\[5)\ 4\frac{7}{10} = 4,7\]"""),
        )
        assertEquals("2/3 = 0,666…", EurokiText.latexToPlain("""\frac{2}{3} = 0,666\ldots"""))
        assertEquals("√(16) = 4", EurokiText.latexToPlain("""\sqrt{16} = 4"""))
        assertEquals("3 · 4 = 12", EurokiText.latexToPlain("""3 \cdot 4 = 12"""))
        assertEquals("x² + y²", EurokiText.latexToPlain("""x^{2} + y^{2}"""))
        assertEquals("90°", EurokiText.latexToPlain("""90^{\circ}"""))
        assertEquals("a ≤ b", EurokiText.latexToPlain("""a \le b"""))
    }

    @Test
    fun `unwraps text and boxed commands`() {
        assertEquals(
            "1 (1). Еуроки - ДЗ без мороки",
            EurokiText.latexToPlain("""\[\boxed{\text{1\ (1).}\text{\ }\text{Еуроки\ -\ ДЗ\ без\ мороки}}\]"""),
        )
        assertEquals("Ответ: 2", EurokiText.latexToPlain("""\text{Ответ: 2}"""))
    }
}
