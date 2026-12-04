package io.github.omeg4dev.fmhy.data.search.smart

import java.text.Normalizer

/**
 * BERT uncased WordPiece tokenizer without special tokens (`[CLS]`/`[SEP]`), matching HuggingFace
 * `BertTokenizer` (`add_special_tokens = False`) for `potion-base-8M`.
 */
class WordPieceTokenizer(vocabLines: List<String>) {

    private val vocab: Map<String, Int> = HashMap<String, Int>(vocabLines.size * 2).also { map ->
        vocabLines.forEachIndexed { i, token -> if (token.isNotEmpty()) map.putIfAbsent(token, i) }
    }
    private val unk = checkNotNull(vocab["[UNK]"]) { "vocab has no [UNK]" }

    fun encode(text: String): IntArray {
        if (text.isBlank()) return IntArray(0)
        val out = ArrayList<Int>(16)
        for (word in basicTokens(text)) {
            appendWordPieces(word, out)
        }
        return out.toIntArray()
    }

    private fun basicTokens(text: String): List<String> {
        val spaced = StringBuilder(text.length + 16)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            when {
                cp == 0 || cp == 0xFFFD || (isControl(cp) && !isWhitespace(cp)) -> Unit
                isWhitespace(cp) -> spaced.append(' ')
                isCjk(cp) -> spaced.append(' ').appendCodePoint(cp).append(' ')
                else -> spaced.appendCodePoint(cp)
            }
        }
        val tokens = ArrayList<String>()
        val n = spaced.length
        var start = 0
        while (start < n) {
            while (start < n && spaced[start] == ' ') start++
            if (start >= n) break
            var end = start
            while (end < n && spaced[end] != ' ') end++
            val raw = spaced.substring(start, end)
            start = end
            val word = normalizeWord(raw)
            val current = StringBuilder()
            var j = 0
            while (j < word.length) {
                val cp = word.codePointAt(j)
                j += Character.charCount(cp)
                if (isPunctuation(cp)) {
                    if (current.isNotEmpty()) {
                        tokens.add(current.toString())
                        current.setLength(0)
                    }
                    tokens.add(String(Character.toChars(cp)))
                } else {
                    current.appendCodePoint(cp)
                }
            }
            if (current.isNotEmpty()) tokens.add(current.toString())
        }
        return tokens
    }

    private fun appendWordPieces(word: String, out: MutableList<Int>) {
        if (word.codePointCount(0, word.length) > MAX_WORD_CHARS) {
            out.add(unk)
            return
        }
        val piecesStart = out.size
        var start = 0
        while (start < word.length) {
            var end = word.length
            var found = -1
            while (start < end) {
                val sub = if (start == 0) word.substring(start, end) else "##" + word.substring(start, end)
                val match = vocab[sub]
                if (match != null) {
                    found = match
                    break
                }
                end = word.offsetByCodePoints(end, -1)
            }
            if (found < 0) {
                // Any unmatched piece turns the whole word into [UNK], rolling back earlier pieces.
                while (out.size > piecesStart) out.removeAt(out.lastIndex)
                out.add(unk)
                return
            }
            out.add(found)
            start = end
        }
    }

    private companion object {
        const val MAX_WORD_CHARS = 100

        fun normalizeWord(raw: String): String {
            var asciiOnly = true
            for (i in 0 until raw.length) {
                if (raw[i].code >= 128) {
                    asciiOnly = false
                    break
                }
            }
            val lower = raw.lowercase()
            if (asciiOnly) return lower
            val nfd = Normalizer.normalize(lower, Normalizer.Form.NFD)
            val sb = StringBuilder(nfd.length)
            var i = 0
            while (i < nfd.length) {
                val cp = nfd.codePointAt(i)
                i += Character.charCount(cp)
                if (Character.getType(cp) != Character.NON_SPACING_MARK.toInt()) {
                    sb.appendCodePoint(cp)
                }
            }
            return sb.toString()
        }

        fun isWhitespace(cp: Int) =
            cp == ' '.code || cp == '\t'.code || cp == '\n'.code || cp == '\r'.code ||
                Character.getType(cp) == Character.SPACE_SEPARATOR.toInt()

        fun isControl(cp: Int): Boolean {
            if (cp == '\t'.code || cp == '\n'.code || cp == '\r'.code) return false
            val t = Character.getType(cp)
            return t == Character.CONTROL.toInt() || t == Character.FORMAT.toInt() ||
                t == Character.PRIVATE_USE.toInt() || t == Character.SURROGATE.toInt() || t == Character.UNASSIGNED.toInt()
        }

        fun isPunctuation(cp: Int): Boolean {
            if (cp in 33..47 || cp in 58..64 || cp in 91..96 || cp in 123..126) return true
            return when (Character.getType(cp).toByte()) {
                Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
                Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
                Character.OTHER_PUNCTUATION -> true
                else -> false
            }
        }

        fun isCjk(cp: Int) =
            cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x20000..0x2A6DF || cp in 0x2A700..0x2B73F ||
                cp in 0x2B740..0x2B81F || cp in 0x2B820..0x2CEAF || cp in 0xF900..0xFAFF || cp in 0x2F800..0x2FA1F
    }
}
