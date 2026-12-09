package com.dynobyte.mindscroll.reels

data class ReelsFingerprint(
    val packageName: String,
    val modeIds: Set<String>,
    val authorId: String,
    val likeCountId: String,
    val commentsOpenId: String
) {
    val hasDetection: Boolean
        get() = modeIds.isNotEmpty() && authorId.isNotBlank()
}

object ReelsFingerprints {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
    const val TIKTOK_GLOBAL = "com.zhiliaoapp.musically"
    const val TIKTOK_ASIA = "com.ss.android.ugc.trill"

    val instagram = ReelsFingerprint(
        packageName = INSTAGRAM,
        modeIds = setOf(
            "com.instagram.android:id/clips_media_component",
            "com.instagram.android:id/like_button"
        ),
        authorId = "com.instagram.android:id/clips_author_username",
        likeCountId = "com.instagram.android:id/like_count",
        commentsOpenId = "com.instagram.android:id/layout_comment_thread_edittext_multiline"
    )

    private fun placeholder(packageName: String) = ReelsFingerprint(
        packageName = packageName,
        modeIds = emptySet(),
        authorId = "",
        likeCountId = "",
        commentsOpenId = ""
    )

    val byPackage: Map<String, ReelsFingerprint> = mapOf(
        INSTAGRAM to instagram,
        YOUTUBE to placeholder(YOUTUBE),
        TIKTOK_GLOBAL to placeholder(TIKTOK_GLOBAL),
        TIKTOK_ASIA to placeholder(TIKTOK_ASIA)
    )

    fun forPackage(packageName: String): ReelsFingerprint? = byPackage[packageName]
}
