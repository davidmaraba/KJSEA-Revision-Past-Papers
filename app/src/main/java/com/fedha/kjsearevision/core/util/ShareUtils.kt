package com.fedha.kjsearevision.core.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.fedha.kjsearevision.BuildConfig
import com.fedha.kjsearevision.R
import com.fedha.kjsearevision.core.common.SafeUrlResolver
import java.io.File

object ShareUtils {

    fun sharePdfFile(
        context: Context,
        file: File,
        title: String,
        appUrl: String = BuildConfig.PLAY_STORE_URL
    ): Boolean {
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)
            val appName = context.getString(R.string.app_name)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, buildSharePdfText(title, appName, appUrl))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share PDF")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun shareDocumentLink(
        context: Context,
        url: String,
        title: String,
        appUrl: String = BuildConfig.PLAY_STORE_URL
    ): Boolean {
        if (!SafeUrlResolver.isSafeHttpsUrl(url)) return false
        return runCatching {
            val appName = context.getString(R.string.app_name)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, buildShareLinkText(title, url, appName, appUrl))
            }
            val chooser = Intent.createChooser(intent, "Share link")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    internal fun buildSharePdfText(
        title: String,
        appName: String,
        appUrl: String = BuildConfig.PLAY_STORE_URL
    ): String = buildString {
        append(title)
        appendAppLinkFooter(appName, appUrl)
    }

    internal fun buildShareLinkText(
        title: String,
        url: String,
        appName: String,
        appUrl: String = BuildConfig.PLAY_STORE_URL
    ): String = buildString {
        append(title)
        append('\n')
        append(url)
        appendAppLinkFooter(appName, appUrl)
    }

    private fun StringBuilder.appendAppLinkFooter(appName: String, appUrl: String) {
        if (SafeUrlResolver.isSafeHttpsUrl(appUrl)) {
            append("\n\nGet ")
            append(appName)
            append(" on Google Play:\n")
            append(appUrl)
        }
    }

    fun openExternalHttpsUrl(context: Context, url: String): Boolean {
        if (!SafeUrlResolver.isSafeHttpsUrl(url)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
