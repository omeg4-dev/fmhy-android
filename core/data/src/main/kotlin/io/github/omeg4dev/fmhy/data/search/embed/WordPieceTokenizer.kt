package io.github.omeg4dev.fmhy.data.search.embed

import java.text.Normalizer

/** BERT uncased tokenizer (basic split + WordPiece), matching HuggingFace `BertTokenizer` for bge-small-en. */
class WordPieceTokenizer(vocabLines: List<String>, private val maxTokens: Int = 128) {

    private val vocab: Map<String, Int> = HashMap<String, Int>(vocabLines.size * 2).also { map ->
        vocabLines.forEachIndexed { i, token -> if (token.isNotEmpty()) map.putIfAbsent(token, i) }
    }
    private val cls = id("[CLS]")
    private val sep = id("[SEP]")
    private val unk = id("[UNK]")

    private fun id(token: String) = checkNotNull(vocab[token]) { "vocab has no $token" }

    fun encode(text: String): IntArray {
        val out = ArrayList<Int>(32)
        out.add(cls)
        val budget = maxTokens - 1
        loop@ for (word in basicTokens(text)) {
            for (piece in wordPieces(word)) {
                if (out.size >= budget) break@loop
                out.add(piece)
            }
        }
        out.add(sep)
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
        for (raw in spaced.split(' ')) {
            if (raw.isEmpty()) continue
            val word = stripAccents(raw.lowercase())
            val current = StringBuilder()
            var j = 0
            while (j < word.length) {
                val cp = word.codePointAt(j)
                j += Character.charCount(cp)
                if (isPunctuation(cp)) {
                    if (current.isNotEmpty()) tokens.add(current.toString()).also { current.setLength(0) }
                    tokens.add(String(Character.toChars(cp)))
                } else {
                    current.appendCodePoint(cp)
                }
            }
            if (current.isNotEmpty()) tokens.add(current.toString())
        }
        return tokens
    }

    private fun wordPieces(word: String): List<Int> {
        if (word.codePointCount(0, word.length) > MAX_WORD_CHARS) return listOf(unk)
        val pieces = ArrayList<Int>(4)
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
            if (found < 0) return listOf(unk)
            pieces.add(found)
            start = end
        }
        return pieces
    }

    private companion object {
        const val MAX_WORD_CHARS = 100
        val MARKS = Regex("\\p{Mn}+")

        fun stripAccents(s: String): String = MARKS.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "")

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
