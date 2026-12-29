package com.fedha.kjsearevision.core.util

import com.fedha.kjsearevision.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareUtilsTest {

    @Test
    fun `buildSharePdfText includes title and Play Store link`() {
        val text = ShareUtils.buildSharePdfText(
            title = "Mathematics 2025 Paper 1 - Question Paper",
            appName = "KJSEA Revision"
        )
        assertEquals(
            "Mathematics 2025 Paper 1 - Question Paper\n\n" +
                "Get KJSEA Revision on Google Play:\n" +
                BuildConfig.PLAY_STORE_URL,
            text
        )
    }

    @Test
    fun `buildShareLinkText includes title document url and Play Store link`() {
        val text = ShareUtils.buildShareLinkText(
            title = "Integrated Science 2025 Paper 1 - Marking Scheme",
            url = "https://kjsea.jorabtravel.com/int_science/paper1/ms.pdf",
            appName = "KJSEA Revision"
        )
        assertEquals(
            "Integrated Science 2025 Paper 1 - Marking Scheme\n" +
                "https://kjsea.jorabtravel.com/int_science/paper1/ms.pdf\n\n" +
                "Get KJSEA Revision on Google Play:\n" +
                BuildConfig.PLAY_STORE_URL,
            text
        )
    }

    @Test
    fun `omits app link footer when appUrl is not https`() {
        val pdfText = ShareUtils.buildSharePdfText(
            title = "Mathematics 2025 Paper 1 - Question Paper",
            appName = "KJSEA Revision",
            appUrl = "http://example.com/app"
        )
        assertEquals("Mathematics 2025 Paper 1 - Question Paper", pdfText)

        val linkText = ShareUtils.buildShareLinkText(
            title = "Mathematics 2025 Paper 1 - Question Paper",
            url = "https://kjsea.jorabtravel.com/maths/paper1.pdf",
            appName = "KJSEA Revision",
            appUrl = ""
        )
        assertEquals(
            "Mathematics 2025 Paper 1 - Question Paper\n" +
                "https://kjsea.jorabtravel.com/maths/paper1.pdf",
            linkText
        )
    }
}
