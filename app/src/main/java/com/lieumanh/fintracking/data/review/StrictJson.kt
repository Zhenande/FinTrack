package com.lieumanh.fintracking.data.review

import org.json.JSONArray

/** Checks the RFC JSON syntax before handing input to Android's lenient decoder. */
internal class StrictJson(private val input: String) {
    private var index = 0

    fun validate() {
        spaces()
        require(input.getOrNull(index) == '{')
        value(0)
        spaces()
        require(index == input.length)
    }

    private fun value(depth: Int) {
        require(depth <= 24)
        spaces()
        when (input.getOrNull(index)) {
            '{' -> {
                index++
                val seen = mutableSetOf<String>()
                list('}') {
                    val key = string()
                    require(seen.add(JSONArray("[$key]").getString(0)))
                    spaces()
                    require(consume(':'))
                    value(depth + 1)
                }
            }
            '[' -> {
                index++
                list(']') { value(depth + 1) }
            }
            '"' -> string()
            else -> index = requireNotNull(atom.matchAt(input, index)).range.last + 1
        }
    }

    private fun list(end: Char, read: () -> Unit) {
        spaces()
        if (consume(end)) return
        do {
            spaces()
            read()
            spaces()
        } while (consume(','))
        require(consume(end))
    }

    private fun string(): String {
        val token = requireNotNull(quoted.matchAt(input, index))
        index = token.range.last + 1
        return token.value
    }

    private fun spaces() {
        while (input.getOrNull(index) in whitespace) index++
    }

    private fun consume(char: Char): Boolean {
        if (input.getOrNull(index) != char) return false
        index++
        return true
    }

    private companion object {
        val whitespace = setOf(' ', '\n', '\r', '\t')
        val atom = Regex("true|false|null|-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?")
        val quoted = Regex("\"(?:[^\"\\\\\\x00-\\x1F]|\\\\(?:[\"\\\\/bfnrt]|u[0-9A-Fa-f]{4}))*+\"")
    }
}
