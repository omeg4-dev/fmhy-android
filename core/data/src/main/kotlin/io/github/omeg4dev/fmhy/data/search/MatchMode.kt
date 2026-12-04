package io.github.omeg4dev.fmhy.data.search

/** FUZZY: prefixes, typo corrections and substring matches. EXACT: whole words and phrases only. SMART: fuzzy fused with semantic ranking. */
enum class MatchMode { FUZZY, EXACT, SMART }
