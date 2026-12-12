package io.github.omeg4dev.fmhy.ui.common

/**
 * An entry's heading path split for display, without a repeated neighbour. Ten wiki pages open with a
 * level-1 heading equal to the section title ("# Internet Tools"), so the stored path reads
 * "Internet Tools › Internet Tools › Password Managers". The stored value stays as it is (sync, bookmark
 * matching and search compare it); only what is shown drops the repeat.
 */
fun headingPathSegments(path: String): List<String> =
    path.split(HEADING_PATH_SEPARATOR)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .fold(mutableListOf()) { acc, part ->
            if (acc.lastOrNull()?.equals(part, ignoreCase = true) != true) acc += part
            acc
        }

/** [headingPathSegments] joined back with " › ", for places that show the whole path. */
fun displayHeadingPath(path: String): String = headingPathSegments(path).joinToString(" › ")
