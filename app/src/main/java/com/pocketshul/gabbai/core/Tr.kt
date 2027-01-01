package com.pocketshul.gabbai.core

/** One text in both languages, kept side by side so neither can be forgotten. */
data class Tr(val en: String, val he: String) {
    operator fun get(hebrew: Boolean): String = if (hebrew) he else en
}
