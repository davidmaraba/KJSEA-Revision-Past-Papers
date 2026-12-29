package com.fedha.kjsearevision.data.mapper

import com.fedha.kjsearevision.data.local.entities.DocumentEntity
import com.fedha.kjsearevision.data.remote.dto.CatalogDto
import com.fedha.kjsearevision.domain.model.DownloadState
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = false
    }

    private val baseUrl = "https://kjsea.jorabtravel.com/"

    @Test
    fun `parses live catalog schema with multiple papers and spaces in filenames`() {
        val sampleJson = """
            {
              "version": 1,
              "lastUpdated": "2026-12-21",
              "subjects": [
                {
                  "id": "agriculture",
                  "name": "Agriculture & Nutrition",
                  "category": "Sciences",
                  "years": [
                    {
                      "year": 2025,
                      "papers": [
                        {
                          "paper": 1,
                          "pastPaper": "agriculture/AGR NUT KJSEA 2025.pdf",
                          "markingScheme": "agriculture/markingscheme/2025-agri-ms.pdf"
                        }
                      ]
                    }
                  ]
                },
                {
                  "id": "integrated-science",
                  "name": "Integrated Science",
                  "category": "Sciences",
                  "years": [
                    {
                      "year": 2025,
                      "papers": [
                        {
                          "paper": 1,
                          "pastPaper": "int_science/paper1/INTEGRATED-SCIENCE-PAPER-1.pdf",
                          "markingScheme": "int_science/paper1/markingscheme/p1-ms.pdf"
                        },
                        {
                          "paper": 2,
                          "pastPaper": "int_science/paper2/INT SCI PP2 KJSEA 2025.pdf"
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val dto = json.decodeFromString<CatalogDto>(sampleJson)
        val parsed = CatalogMapper.mapCatalog(dto, baseUrl)
        assertNotNull(parsed)
        parsed!!

        assertEquals(1, parsed.version)
        assertEquals("2026-12-21", parsed.lastUpdated)
        assertEquals(2, parsed.learningAreas.size)
        assertEquals(3, parsed.papers.size)
        // Missing marking scheme on Integrated Science P2 must NOT fabricate a broken doc
        assertEquals(5, parsed.documents.size)

        val agriQp = parsed.documents.first { it.id == "agriculture-2025-paper-1-question_paper" }
        assertEquals(
            "https://kjsea.jorabtravel.com/agriculture/AGR%20NUT%20KJSEA%202025.pdf",
            agriQp.remoteUrl
        )
        assertEquals("Sciences", agriQp.learningAreaCategory)

        val intSciP2Ms = parsed.documents.firstOrNull { it.id == "integrated-science-2025-paper-2-marking_scheme" }
        assertNull(intSciP2Ms)
    }

    @Test
    fun `preserves existing local download state and path on refresh`() {
        val sampleJson = """
            {
              "version": 2,
              "lastUpdated": "2026-12-22",
              "subjects": [
                {
                  "id": "mathematics",
                  "name": "Mathematics",
                  "category": "Sciences",
                  "years": [
                    {
                      "year": 2025,
                      "papers": [
                        {
                          "paper": 1,
                          "pastPaper": "maths/MAT KJSEA 2025.pdf"
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val docId = "mathematics-2025-paper-1-question_paper"
        val existing = DocumentEntity(
            id = docId,
            paperId = "mathematics-2025-paper-1",
            learningAreaId = "mathematics",
            learningAreaName = "Mathematics",
            year = 2025,
            paperNumber = 1,
            paperTitle = "Paper 1",
            type = "question_paper",
            title = "Mathematics 2025 Paper 1 - Question Paper",
            remoteUrl = "https://kjsea.jorabtravel.com/maths/MAT%20KJSEA%202025.pdf",
            fileSizeBytes = 5_515_264L,
            localPath = "/data/user/0/com.fedha.kjsearevision/files/pdfs/math.pdf",
            downloadState = DownloadState.DOWNLOADED.name,
            downloadProgress = 100
        )

        val parsed = CatalogMapper.mapCatalog(
            dto = json.decodeFromString(sampleJson),
            baseUrl = baseUrl,
            existingDocumentsById = mapOf(docId to existing)
        )!!

        val updated = parsed.documents.single()
        assertEquals(DownloadState.DOWNLOADED.name, updated.downloadState)
        assertEquals(existing.localPath, updated.localPath)
        assertEquals(5_515_264L, updated.fileSizeBytes)
        assertEquals(100, updated.downloadProgress)
        assertTrue(updated.isListedOnline)
    }

    @Test
    fun `skips empty learning areas and rejects unsafe urls`() {
        val sampleJson = """
            {
              "version": 1,
              "lastUpdated": "2026-12-21",
              "subjects": [
                {
                  "id": "empty-sub",
                  "name": "Empty Subject",
                  "years": [
                    {
                      "year": 2025,
                      "papers": [
                        { "paper": 1, "pastPaper": "javascript:alert(1)" }
                      ]
                    }
                  ]
                },
                {
                  "id": "cre",
                  "name": "CRE",
                  "years": [
                    {
                      "year": 2025,
                      "papers": [
                        { "paper": 1, "pastPaper": "cre/CRE.pdf" }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = CatalogMapper.mapCatalog(json.decodeFromString(sampleJson), baseUrl)!!
        assertEquals(listOf("cre"), parsed.learningAreas.map { it.id })
    }

    @Test
    fun `returns null for empty or invalid catalog`() {
        val emptyDto = CatalogDto(version = 1, lastUpdated = "2026-12-21", subjects = emptyList())
        assertNull(CatalogMapper.mapCatalog(emptyDto, baseUrl))
    }
}
