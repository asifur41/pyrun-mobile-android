package com.pyrun.mobile.runtime

/**
 * Splits the "program arguments" box into the values a script sees as sys.argv[1:]. No shell is involved and
 * nothing is expanded or executed: $, *, ;, | and & are ordinary characters.
 *
 * Quoting follows the POSIX shell:
 * - spaces and tabs separate values;
 * - 'single quotes' keep everything inside as it is;
 * - "double quotes" keep spaces; inside them \" is a quote and \\ is a backslash, other backslashes stay;
 * - outside quotes a backslash makes the next character ordinary;
 * - quoted and unquoted parts that touch form one value, and "" is an empty value.
 */
object ArgsParser {
    const val MAX_CHARS = 4000
    const val MAX_ARGS = 100

    sealed class Result {
        data class Ok(val args: List<String>) : Result()
        data class Error(val message: String) : Result()
    }

    fun parse(input: String): Result {
        if (input.length > MAX_CHARS) return Result.Error("Arguments are too long (limit $MAX_CHARS characters).")
        val args = ArrayList<String>()
        val current = StringBuilder()
        var started = false // true once the current value exists, even if it is still empty ("")
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> {
                    if (started) args += current.toString()
                    current.setLength(0)
                    started = false
                }
                c == '\'' -> {
                    val end = input.indexOf('\'', i + 1)
                    if (end < 0) return unclosed('\'', i)
                    current.append(input, i + 1, end)
                    started = true
                    i = end
                }
                c == '"' -> {
                    var j = i + 1
                    while (j < input.length && input[j] != '"') {
                        if (input[j] == '\\' && j + 1 < input.length && (input[j + 1] == '"' || input[j + 1] == '\\')) j++
                        current.append(input[j])
                        j++
                    }
                    if (j >= input.length) return unclosed('"', i)
                    started = true
                    i = j
                }
                c == '\\' -> {
                    if (i + 1 >= input.length) return Result.Error("A backslash at the end has nothing after it.")
                    current.append(input[++i])
                    started = true
                }
                else -> {
                    current.append(c)
                    started = true
                }
            }
            i++
        }
        if (started) args += current.toString()
        if (args.size > MAX_ARGS) return Result.Error("Too many arguments (limit $MAX_ARGS).")
        return Result.Ok(args)
    }

    private fun unclosed(quote: Char, at: Int) =
        Result.Error("The $quote quote at position ${at + 1} is never closed.")
}
