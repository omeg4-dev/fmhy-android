package io.github.omeg4dev.fmhy.data.model

import kotlinx.serialization.Serializable

/**
 * A mirror or extra link of an entry. [desc] is set when the link sits inside the entry's description text: it is the
 * 0-based occurrence of [label] there ("Extensions, 2 / Forks, 2": the second "2" has 1). Null = shown on its own.
 */
@Serializable
data class Link(val label: String, val url: String, val desc: Int? = null)
