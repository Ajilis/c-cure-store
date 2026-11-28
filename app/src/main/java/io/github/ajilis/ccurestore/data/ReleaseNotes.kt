package io.github.ajilis.ccurestore.data

/**
 * Les notes de version GitHub sont écrites en Markdown. L'application les affiche en texte
 * simple : titres sans « # », puces « • », liens réduits à leur texte, liens vers les
 * Pull Requests et issues réduits à « #123 ». Logique pure, testée dans src/test.
 */
object ReleaseNotes {
    private val htmlComment = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
    private val htmlTag = Regex("""</?(?:p|br|details|summary|b|i|strong|em|code|ul|li|h\d)\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val heading = Regex("""^\s{0,3}#{1,6}\s+""")
    private val bullet = Regex("""^(\s*)[*+-]\s+""")
    private val image = Regex("""!\[[^\]]*]\([^)]*\)""")
    private val link = Regex("""\[([^\]]+)]\((?:[^)\s]+)\)""")
    private val githubRef = Regex("""https://github\.com/[\w.-]+/[\w.-]+/(?:pull|issues)/(\d+)""")
    private val bold = Regex("""(\*\*|__)(.+?)\1""")
    private val code = Regex("""`([^`]+)`""")
    private val blankLines = Regex("""\n{3,}""")

    fun toPlainText(markdown: String): String {
        val text = markdown.replace("\r\n", "\n")
            .replace(htmlComment, "")
            .replace(htmlTag, "")
        return text.lines().joinToString("\n") { raw ->
            var line = raw.trimEnd()
            line = line.replace(heading, "")
            line = line.replace(bullet) { m -> "${m.groupValues[1]}• " }
            line = line.replace(image, "")
            line = line.replace(link) { m -> m.groupValues[1] }
            line = line.replace(githubRef) { m -> "#${m.groupValues[1]}" }
            line = line.replace(bold) { m -> m.groupValues[2] }
            line = line.replace(code) { m -> m.groupValues[1] }
            line
        }.replace(blankLines, "\n\n").trim()
    }
}
