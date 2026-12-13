package io.github.omeg4dev.fmhy.report

/**
 * Selects the most diagnostic stack frames: the first 3 frames where the error occurred,
 * followed by in-app frames up to [max], inserting `… N frames` markers for skipped gaps.
 */
object FrameSelector {
    private const val HEAD_FRAMES = 3

    fun select(
        trace: Array<StackTraceElement>,
        appPackage: String,
        max: Int,
    ): List<String> {
        return selectItems(
            items = trace.asList(),
            max = max,
            isApp = { it.className.startsWith(appPackage) },
            format = ::formatElement,
        )
    }

    fun select(
        frames: List<String>,
        appPackage: String,
        max: Int,
    ): List<String> {
        return selectItems(
            items = frames,
            max = max,
            isApp = { it.startsWith(appPackage) },
            format = { it },
        )
    }

    private fun <T> selectItems(
        items: List<T>,
        max: Int,
        isApp: (T) -> Boolean,
        format: (T) -> String,
    ): List<String> {
        if (max <= 0 || items.isEmpty()) return emptyList()

        val hasAppFrame = items.any(isApp)
        val selectedIndices = ArrayList<Int>(minOf(max, items.size))

        if (!hasAppFrame) {
            val count = minOf(max, items.size)
            for (i in 0 until count) {
                selectedIndices.add(i)
            }
        } else {
            val headCount = minOf(HEAD_FRAMES, max, items.size)
            for (i in 0 until headCount) {
                selectedIndices.add(i)
            }
            var i = headCount
            while (i < items.size && selectedIndices.size < max) {
                if (isApp(items[i])) {
                    selectedIndices.add(i)
                }
                i++
            }
        }

        val out = ArrayList<String>(selectedIndices.size * 2)
        var prevIndex = -1
        for (idx in selectedIndices) {
            if (prevIndex >= 0) {
                val skipped = idx - prevIndex - 1
                if (skipped > 0) {
                    out.add("\u2026 $skipped frames")
                }
            }
            out.add(format(items[idx]))
            prevIndex = idx
        }
        return out
    }

    private fun formatElement(element: StackTraceElement): String {
        val simpleClass = element.className.substringAfterLast('.')
        val fileName = element.fileName
        val fileInfo = if (fileName != null) "$fileName:${element.lineNumber}" else "${element.lineNumber}"
        return "$simpleClass.${element.methodName}($fileInfo)"
    }
}
