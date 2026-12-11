package com.dynobyte.mindscroll.reels

data class ReelsFingerprint(
    val packageName: String,
    val modeIds: Set<String>,
    val authorId: String,
    val likeCountId: String,
    val commentsOpenId: String,
    val isGenericFallback: Boolean = false,
    /** Container whose subtree is dumped while Reels mode is active; blank = whole tree. */
    val treeScopeId: String = ""
) {
    /** True when the package exposes short-form container IDs we can watch. */
    val hasDetection: Boolean
        get() = modeIds.isNotEmpty()
}

object ReelsFingerprints {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
    const val TIKTOK_GLOBAL = "com.zhiliaoapp.musically"
    const val TIKTOK_ASIA = "com.ss.android.ugc.trill"

    private const val INSTAGRAM_CLIPS_MEDIA = "com.instagram.android:id/clips_media_component"

    val instagram = ReelsFingerprint(
        packageName = INSTAGRAM,
        modeIds = setOf(
            INSTAGRAM_CLIPS_MEDIA,
            "com.instagram.android:id/like_button"
        ),
        authorId = "com.instagram.android:id/clips_author_username",
        likeCountId = "com.instagram.android:id/like_count",
        commentsOpenId = "com.instagram.android:id/layout_comment_thread_edittext_multiline",
        isGenericFallback = false,
        treeScopeId = INSTAGRAM_CLIPS_MEDIA
    )

    // Generic scroll-session fallback for YouTube Shorts and TikTok.
    // These use broad container IDs that indicate a short-form feed is visible.
    // They do NOT have specific author/like-count IDs, so OCR will run on a
    // time-based checkpoint schedule without per-reel identity correlation.
    private fun genericFallback(
        packageName: String,
        modeIds: Set<String>,
        authorId: String = "",
        likeCountId: String = "",
        commentsOpenId: String = ""
    ) = ReelsFingerprint(
        packageName = packageName,
        modeIds = modeIds,
        authorId = authorId,
        likeCountId = likeCountId,
        commentsOpenId = commentsOpenId,
        isGenericFallback = true
    )

    val youtube = genericFallback(
        packageName = YOUTUBE,
        modeIds = setOf(
            "com.google.android.youtube:id/shorts_player_view",
            "com.google.android.youtube:id/reel_video_view"
        )
    )

    val tiktokGlobal = genericFallback(
        packageName = TIKTOK_GLOBAL,
        modeIds = setOf(
            "com.zhiliaoapp.musically:id/video_view",
            "com.zhiliaoapp.musically:id/video_container"
        )
    )

    val tiktokAsia = genericFallback(
        packageName = TIKTOK_ASIA,
        modeIds = setOf(
            "com.ss.android.ugc.trill:id/video_view",
            "com.ss.android.ugc.trill:id/video_container"
        )
    )

    val byPackage: Map<String, ReelsFingerprint> = mapOf(
        INSTAGRAM to instagram,
        YOUTUBE to youtube,
        TIKTOK_GLOBAL to tiktokGlobal,
        TIKTOK_ASIA to tiktokAsia
    )

    fun forPackage(packageName: String): ReelsFingerprint? = byPackage[packageName]
}
