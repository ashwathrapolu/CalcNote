package com.danilkinkin.buckwheat.calculator

// Existing user tags become ordinary note text; new blocks have no tags.
fun migrateLegacyNote(note: String, tags: List<String>): String {
    val oldTags = tags.map { it.trim().trimStart('#') }.filter { it.isNotBlank() }.distinct()
    return if (oldTags.isEmpty()) note else listOf(note, oldTags.joinToString(", ")).filter { it.isNotBlank() }.joinToString(" · ")
}
