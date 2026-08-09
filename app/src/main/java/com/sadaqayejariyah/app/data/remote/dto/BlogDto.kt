package com.sadaqayejariyah.app.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Mirrors `blog_posts` (BACKEND_API_SPEC.md § Blog endpoints / data model). Bare responses only —
 * no `{"post": {...}}` envelope, per the spec's "Response shape convention" section.
 */
@Serializable
data class BlogPostDto(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val excerptEn: String = "",
    val excerptBn: String = "",
    val contentEn: String = "",
    val contentBn: String = "",
    val category: String = "faith", // quran_hadith | faith | lifestyle | stories
    val coverImageUrl: String? = null,
    val author: String = "",
    val readTimeMinutes: Int = 4,
    val isPublished: Boolean = true,
    val likeCount: Int = 0,
    val createdBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class BlogPostCreateRequestDto(
    val titleEn: String,
    val titleBn: String,
    val excerptEn: String? = null,
    val excerptBn: String? = null,
    val contentEn: String? = null,
    val contentBn: String? = null,
    val category: String? = null,
    val coverImageUrl: String? = null,
    val author: String? = null,
    val readTimeMinutes: Int? = null,
    val isPublished: Boolean? = null,
)
