package com.ef50.ko

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueReportHelperTest {
    private val sampleDiag = IssueReportHelper.Diagnostics(
        appVersion = "1.1.3",
        androidVersion = "14 (API 34)",
        deviceModel = "AYANEO Pocket Air Mini",
        socName = "mt6785",
        gpuSummary = "ARM Mali-G76",
        glesLabel = "OpenGL ES 3.2",
        ramTier = "Balanced (2890 MiB)",
        themeName = "AMOLED Black",
        coverStyle = "Box Covers",
        controllerProfile = "Auto (Xbox)",
    )

    @Test
    fun bugUrlUsesBugLabelAndPercentEncoding() {
        val url = IssueReportHelper.buildIssueUrl(
            IssueReportHelper.IssueKind.BUG,
            "Audio crackle on SNES",
            "Happens after resume",
            sampleDiag,
        )
        assertTrue(url.startsWith("${IssueReportHelper.ISSUES_NEW_URL}?labels=bug"))
        assertTrue(url.contains("title=Audio%20crackle%20on%20SNES"))
        assertFalse(url.contains(" "))
        assertFalse(url.contains("+"))
        assertTrue(url.contains("mt6785"))
        assertTrue(url.contains("v1.1.3"))
    }

    @Test
    fun featureUrlUsesEnhancementLabelAndHeading() {
        val body = IssueReportHelper.formatBody(
            IssueReportHelper.IssueKind.FEATURE,
            "Add favorites sort option",
            sampleDiag,
        )
        assertTrue(body.contains("### What would you like ko. to do?"))
        assertTrue(body.contains("Add favorites sort option"))
        val url = IssueReportHelper.buildIssueUrl(
            IssueReportHelper.IssueKind.FEATURE,
            "Favorites sort",
            "Add favorites sort option",
            sampleDiag,
        )
        assertTrue(url.startsWith("${IssueReportHelper.ISSUES_NEW_URL}?labels=enhancement"))
        assertFalse(url.contains("template="))
    }

    @Test
    fun veryLongDetailsTruncateSafelyUnderLimit() {
        val longDetails = "x".repeat(6000)
        val url = IssueReportHelper.buildIssueUrl(
            IssueReportHelper.IssueKind.BUG,
            "Long log test",
            longDetails,
            sampleDiag,
        )
        assertTrue("URL length was ${url.length}", url.length <= 3900)
        assertTrue(url.contains("truncated"))
    }
}
