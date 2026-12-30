package com.github.api

import kotlinx.serialization.Serializable

@Serializable
data class Release(
    val draft: Boolean,
    val name: String,
    val prerelease: Boolean,
    @kotlinx.serialization.SerialName("tag_name")
    val tagName: String = ""
) {
    /**
     * The version string to show and compare: the tag (`v1.2.4` → `1.2.4`) is authoritative, the
     * release title is only a display name and can be anything.
     */
    val version: String
        get() = tagName.ifBlank { name }.trim().removePrefix("v")
}