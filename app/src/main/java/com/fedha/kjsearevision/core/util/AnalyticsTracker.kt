package com.fedha.kjsearevision.core.util

import android.util.Log
import com.fedha.kjsearevision.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Minimal, privacy-conscious analytics contract aligned with PRD Section 15.
 * Raw search queries and learner identity are NEVER logged.
 */
interface AnalyticsTracker {
    fun trackCatalogRefresh(success: Boolean, subjectCount: Int? = null, reason: String? = null)
    fun trackLearningAreaOpened(learningAreaId: String)
    fun trackPaperOpened(paperId: String)
    fun trackDocumentOpened(documentId: String, documentType: String, offline: Boolean)
    fun trackDownloadEvent(documentId: String, event: String)
    fun trackBookmarkToggled(documentId: String, added: Boolean)
    fun trackSearchPerformed(resultCount: Int)
}

@Singleton
class PrivacySafeAnalyticsTracker @Inject constructor() : AnalyticsTracker {

    private fun emit(eventName: String, params: String = "") {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, if (params.isEmpty()) eventName else "$eventName [$params]")
        }
    }

    override fun trackCatalogRefresh(success: Boolean, subjectCount: Int?, reason: String?) {
        val event = if (success) "catalogue_refresh_success" else "catalogue_refresh_failure"
        val details = buildString {
            if (subjectCount != null) append("subjects=$subjectCount ")
            if (!reason.isNullOrBlank()) append("reason=$reason")
        }.trim()
        emit(event, details)
    }

    override fun trackLearningAreaOpened(learningAreaId: String) {
        emit("learning_area_opened", "id=$learningAreaId")
    }

    override fun trackPaperOpened(paperId: String) {
        emit("paper_opened", "id=$paperId")
    }

    override fun trackDocumentOpened(documentId: String, documentType: String, offline: Boolean) {
        emit("document_opened", "type=$documentType offline=$offline")
        if (offline) emit("offline_document_opened", "type=$documentType")
    }

    override fun trackDownloadEvent(documentId: String, event: String) {
        emit(event, "id=$documentId")
    }

    override fun trackBookmarkToggled(documentId: String, added: Boolean) {
        emit(if (added) "bookmark_added" else "bookmark_removed", "id=$documentId")
    }

    override fun trackSearchPerformed(resultCount: Int) {
        // Deliberately omits raw search query text for learner privacy
        emit("search_performed", "results=$resultCount")
    }

    private companion object {
        const val TAG = "KjseaAnalytics"
    }
}
