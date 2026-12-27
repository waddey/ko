package com.ef50.ko

import java.net.URLEncoder

/**
 * Pure-JVM builder for pre-filled GitHub issue reports on waddey/ko.
 * Keeps issue formatting and URL encoding unit-testable with zero Android deps.
 */
internal object IssueReportHelper {
    const val ISSUES_NEW_URL = "https://github.com/waddey/ko/issues/new"
    private const val MAX_URL_LENGTH = 3900

    enum class IssueKind(val label: String, val githubLabel: String) {
        BUG("Bug Report", "bug"),
        FEATURE("Feature Request", "enhancement"),
    }

    data class Diagnostics(
        val appVersion: String,
        val androidVersion: String,
        val deviceModel: String,
        val socName: String,
        val gpuSummary: String,
        val glesLabel: String,
        val ramTier: String,
        val themeName: String,
        val coverStyle: String,
        val controllerProfile: String,
    )

    fun formatBody(kind: IssueKind, details: String, diag: Diagnostics): String {
        val heading = if (kind == IssueKind.BUG) "### What happened?" else "### What would you like ko. to do?"
        val cleanDetails = details.trim().ifEmpty {
            if (kind == IssueKind.BUG) "_Describe the issue and steps to reproduce._"
            else "_Describe the feature and why it would help._"
        }
        return buildString {
            appendLine(heading)
            appendLine()
            appendLine(cleanDetails)
            appendLine()
            appendLine("### Device & App Diagnostics")
            appendLine("- ko. version: v${diag.appVersion}")
            appendLine("- Device: ${diag.deviceModel.ifBlank { "Unknown" }}")
            appendLine("- Android: ${diag.androidVersion.ifBlank { "Unknown" }}")
            appendLine("- SoC / Board: ${diag.socName.ifBlank { "Unknown" }}")
            appendLine("- GPU / OpenGL ES: ${diag.gpuSummary.ifBlank { "Unknown" }} (${diag.glesLabel.ifBlank { "Unknown" }})")
            appendLine("- RAM Tier: ${diag.ramTier.ifBlank { "Unknown" }}")
            appendLine("- Theme / Covers: ${diag.themeName} / ${diag.coverStyle}")
            appendLine("- Controller Profile: ${diag.controllerProfile}")
            appendLine()
            append("Please do not include ROMs, BIOS files, passwords, or personal data.")
        }
    }

    fun buildIssueUrl(kind: IssueKind, title: String, details: String, diag: Diagnostics): String {
        val cleanTitle = title.trim()
        val labelEnc = encodeQuery(kind.githubLabel)
        val titlePart = if (cleanTitle.isNotEmpty()) "&title=${encodeQuery(cleanTitle)}" else ""
        val prefix = "$ISSUES_NEW_URL?labels=$labelEnc$titlePart&body="
        val fullBody = formatBody(kind, details, diag)
        val maxEncodedBody = (MAX_URL_LENGTH - prefix.length).coerceAtLeast(120)
        var bodyText = fullBody
        var encodedBody = encodeQuery(bodyText)
        if (encodedBody.length > maxEncodedBody) {
            val trimmedSuffix = "\n\n...(truncated for URL length)"
            var hi = bodyText.length
            var lo = 0
            while (lo < hi) {
                val mid = (lo + hi + 1) / 2
                val candidate = bodyText.substring(0, mid) + trimmedSuffix
                if (encodeQuery(candidate).length <= maxEncodedBody) lo = mid else hi = mid - 1
            }
            bodyText = bodyText.substring(0, lo) + trimmedSuffix
            encodedBody = encodeQuery(bodyText)
        }
        return prefix + encodedBody
    }

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
