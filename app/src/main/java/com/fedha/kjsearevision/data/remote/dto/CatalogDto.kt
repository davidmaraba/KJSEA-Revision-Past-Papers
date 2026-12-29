package com.fedha.kjsearevision.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Matches the verified live schema served by https://kjsea.jorabtravel.com/catalog.json.
 * Field names and nesting are preserved directly without renaming.
 */
@Serializable
data class CatalogDto(
    @SerialName("version") val version: Int? = null,
    @SerialName("lastUpdated") val lastUpdated: String? = null,
    @SerialName("subjects") val subjects: List<SubjectDto> = emptyList()
)

@Serializable
data class SubjectDto(
    @SerialName("id") val id: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("category") val category: String? = null,
    @SerialName("sortOrder") val sortOrder: Int? = null,
    @SerialName("years") val years: List<YearDto> = emptyList()
)

@Serializable
data class YearDto(
    @SerialName("year") val year: Int? = null,
    @SerialName("papers") val papers: List<PaperDto> = emptyList()
)

@Serializable
data class PaperDto(
    @SerialName("paper") val paper: Int? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("paperCode") val paperCode: String? = null,
    @SerialName("pastPaper") val pastPaper: String? = null,
    @SerialName("markingScheme") val markingScheme: String? = null
)
