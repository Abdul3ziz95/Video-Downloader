package com.abdul3ziz.downloader.engine

/**
 * One entry per supported social platform. To add a platform, add a line to [all]; nothing else
 * needs to change (detection, login page, session check and the button label all read from here).
 *
 * [hosts]: host names (and their sub-domains) that belong to the platform. The first one is the
 * cookie domain. [loginUrl]: the platform's official sign-in page. [session]: cookie names that
 * prove a real signed-in session (all of a group must be present; any group is enough). An empty
 * list means the platform has no reliable marker and any cookies are accepted.
 */
data class Platform(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val hosts: List<String>,
    val loginUrl: String,
    val session: List<Set<String>> = emptyList()
) {
    val cookieDomain get() = hosts.first()
    fun name(arabic: Boolean) = if (arabic) nameAr else nameEn
}

object Platforms {
    val all = listOf(
        Platform("tiktok", "تيك توك", "TikTok", listOf("tiktok.com"), "https://www.tiktok.com/login",
            listOf(setOf("sessionid"), setOf("sessionid_ss"), setOf("sid_tt"))),
        Platform("instagram", "إنستغرام", "Instagram", listOf("instagram.com"),
            "https://www.instagram.com/accounts/login/", listOf(setOf("sessionid"))),
        Platform("facebook", "فيسبوك", "Facebook", listOf("facebook.com", "fb.watch", "fb.com"),
            "https://m.facebook.com/login/", listOf(setOf("c_user", "xs"))),
        Platform("youtube", "يوتيوب", "YouTube", listOf("youtube.com", "youtu.be"),
            "https://accounts.google.com/ServiceLogin?service=youtube",
            listOf(setOf("SAPISID"), setOf("__Secure-3PAPISID"))),
        Platform("x", "إكس (تويتر)", "X (Twitter)", listOf("x.com", "twitter.com"),
            "https://x.com/i/flow/login", listOf(setOf("auth_token"))),
        Platform("snapchat", "سناب شات", "Snapchat", listOf("snapchat.com"), "https://accounts.snapchat.com/accounts/v2/login"),
        Platform("pinterest", "بينتريست", "Pinterest", listOf("pinterest.com", "pin.it"),
            "https://www.pinterest.com/login/", listOf(setOf("_pinterest_sess"))),
        Platform("reddit", "ريديت", "Reddit", listOf("reddit.com", "redd.it"),
            "https://www.reddit.com/login/", listOf(setOf("reddit_session"))),
        Platform("threads", "ثريدز", "Threads", listOf("threads.net", "threads.com"),
            "https://www.threads.net/login", listOf(setOf("sessionid"))),
        Platform("vimeo", "فيميو", "Vimeo", listOf("vimeo.com"), "https://vimeo.com/log_in"),
        Platform("dailymotion", "ديلي موشن", "Dailymotion", listOf("dailymotion.com", "dai.ly"),
            "https://www.dailymotion.com/signin"),
        Platform("twitch", "تويتش", "Twitch", listOf("twitch.tv"), "https://www.twitch.tv/login", listOf(setOf("auth-token"))),
        Platform("likee", "لايكي", "Likee", listOf("likee.video", "likee.com"), "https://likee.video/"),
        Platform("kwai", "كواي", "Kwai", listOf("kwai.com", "kw.ai", "kwai-video.com"), "https://www.kwai.com/"),
        Platform("telegram", "تيليجرام", "Telegram", listOf("t.me", "telegram.me"), "https://web.telegram.org/"),
        Platform("vk", "في كي", "VK", listOf("vk.com", "vk.ru", "vkvideo.ru"), "https://vk.com/login", listOf(setOf("remixsid"))),
        Platform("linkedin", "لينكدإن", "LinkedIn", listOf("linkedin.com", "lnkd.in"),
            "https://www.linkedin.com/login", listOf(setOf("li_at")))
    )

    private fun hostOf(url: String): String? = runCatching {
        java.net.URI(url.trim()).host?.lowercase()
    }.getOrNull()

    fun detect(url: String): Platform? {
        val h = hostOf(url) ?: return null
        return all.firstOrNull { p -> p.hosts.any { h == it || h.endsWith(".$it") } }
    }

    fun byDomain(cookieDomain: String): Platform? = all.firstOrNull { it.cookieDomain == cookieDomain }
}
