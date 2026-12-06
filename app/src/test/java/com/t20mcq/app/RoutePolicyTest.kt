package com.t20mcq.app

import com.t20mcq.app.offline.RoutePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePolicyTest {

    @Test
    fun googleSignInAndPaymentHostsStayInsideApp() {
        assertTrue(RoutePolicy.isAllowedInWebView("https://t20mcq.com/auth/redirect/google"))
        assertTrue(RoutePolicy.isAllowedInWebView("https://accounts.google.com/o/oauth2/v2/auth"))
        assertTrue(RoutePolicy.isAllowedInWebView("https://tokenized.pay.bka.sh/v1/checkout"))
        assertTrue(RoutePolicy.isAllowedInWebView("https://api.mynagad.com/check-out"))
        assertFalse(RoutePolicy.isAllowedInWebView("https://www.youtube.com/watch?v=12345"))
        assertFalse(RoutePolicy.isAllowedInWebView("https://wa.me/8801810282528"))
    }

    @Test
    fun liveExamsAndCoursePurchaseAreOnlineOnly() {
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/live-exam"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/live-exam/weekly-test/start"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/course"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/user/purchase-course/hsc-ict"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/bkash/pay"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/nagad/pay"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/user/login"))
        assertTrue(RoutePolicy.isOnlineOnlyRoute("https://t20mcq.com/auth/redirect/google"))
    }

    @Test
    fun studyPagesAreCacheableForFullOfflineMode() {
        assertTrue(RoutePolicy.isCacheablePage("https://t20mcq.com/"))
        assertTrue(RoutePolicy.isCacheablePage("https://t20mcq.com/mcq/Common-Subjects/ICT/chapter-1"))
        assertTrue(RoutePolicy.isCacheablePage("https://t20mcq.com/notes/Common-Subjects/ICT/chapter-1"))
        assertTrue(RoutePolicy.isCacheablePage("https://t20mcq.com/model-test/hsc"))
        assertTrue(RoutePolicy.isCacheablePage("https://t20mcq.com/question-bank/nu"))
        assertTrue(RoutePolicy.isCacheablePage("https://t20mcq.com/blog/post/study-tips"))

        assertFalse(RoutePolicy.isCacheablePage("https://t20mcq.com/live-exam"))
        assertFalse(RoutePolicy.isCacheablePage("https://t20mcq.com/user/purchase-course/pro"))
        assertFalse(RoutePolicy.isCacheablePage("https://t20mcq.com/offline-library"))
        assertFalse(RoutePolicy.isCacheablePage("https://t20mcq.com/build/assets/app.css"))
    }

    @Test
    fun normalizesPageOneAndTrailingSlashConsistently() {
        assertEquals(
            "https://t20mcq.com/mcq/common-subjects",
            RoutePolicy.normalizeUrl("https://t20mcq.com/mcq/common-subjects/?page=1#top")
        )
        assertEquals(
            "https://t20mcq.com/mcq/common-subjects?page=2",
            RoutePolicy.normalizeUrl("https://t20mcq.com/mcq/common-subjects?page=2")
        )
    }

    @Test
    fun handlesBengaliUnicodeUrlsProperly() {
        val bnUrl = "https://t20mcq.com/mcq/আবশ্যিক-বিষয়সমূহ/বাংলা-১ম-পত্র?page=1#section"
        assertTrue(RoutePolicy.isSiteHost(bnUrl))
        assertTrue(RoutePolicy.isCacheablePage(bnUrl))
        assertTrue(RoutePolicy.isPaginatedStudyPage(bnUrl))
        assertEquals(
            "https://t20mcq.com/mcq/আবশ্যিক-বিষয়সমূহ/বাংলা-১ম-পত্র",
            RoutePolicy.normalizeUrl(bnUrl)
        )
    }

    @Test
    fun detectsLogoutAndScreenshotProtectionRoutes() {
        assertTrue(RoutePolicy.isLogoutRoute("https://t20mcq.com/logout"))
        assertTrue(RoutePolicy.isLiveExamRoute("https://t20mcq.com/live-exam/test-1/start"))
        assertFalse(RoutePolicy.isLiveExamRoute("https://t20mcq.com/mcq/Common-Subjects"))
    }
}
