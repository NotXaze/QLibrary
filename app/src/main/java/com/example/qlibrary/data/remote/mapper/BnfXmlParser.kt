package com.example.qlibrary.data.remote.mapper

import com.example.qlibrary.data.local.entity.Book
import com.example.qlibrary.data.local.entity.ReadingStatus
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader

object BnfXmlParser {

    private val NON_ISBN_REGEX = Regex("[^0-9X]")
    private val PAGE_COUNT_REGEX = Regex("(\\d{1,5})\\s*p(?:ages?)?\\b", RegexOption.IGNORE_CASE)

    fun parseDublinCoreToBook(xml: String, isbn: String): Book? {
        if (xml.isBlank()) return null

        val cleanIsbn = isbn.uppercase().replace(NON_ISBN_REGEX, "")
        var inRecord = false
        var rawTitle: String? = null
        val authors = mutableListOf<String>()
        var publisher: String? = null
        var publishedDate: String? = null
        val descriptions = mutableListOf<String>()
        var pageCount = 0

        try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
            }
            val parser = factory.newPullParser().apply {
                setInput(StringReader(xml))
            }

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val localName = parser.name?.lowercase()
                        if (localName == "dc" || localName == "recorddata") {
                            inRecord = true
                        } else if (inRecord) {
                            when (localName) {
                                "title" -> {
                                    val candidate = parser.nextText().trim()
                                    if (rawTitle == null && candidate.isNotEmpty()) {
                                        rawTitle = candidate
                                    }
                                }
                                "creator" -> {
                                    val creator = parser.nextText().trim()
                                        .substringBefore("(") // Remove role like "(19..-....)" or "Auteur du texte"
                                        .trim()
                                        .trimEnd(',')
                                    if (creator.isNotEmpty() && creator !in authors) {
                                        authors.add(creator)
                                    }
                                }
                                "publisher" -> {
                                    val candidate = parser.nextText().trim()
                                    if (publisher == null && candidate.isNotEmpty()) {
                                        publisher = candidate
                                    }
                                }
                                "date" -> {
                                    val candidate = parser.nextText().trim()
                                    if (publishedDate == null && candidate.isNotEmpty()) {
                                        publishedDate = candidate
                                    }
                                }
                                "description" -> {
                                    val desc = parser.nextText().trim()
                                    if (desc.isNotEmpty()) descriptions.add(desc)
                                }
                                "format" -> {
                                    val fmt = parser.nextText().trim()
                                    if (pageCount == 0) {
                                        pageCount = extractPageCount(fmt)
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val localName = parser.name?.lowercase()
                        if (inRecord && (localName == "dc" || localName == "recorddata")) {
                            inRecord = false
                            if (rawTitle != null) break
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: XmlPullParserException) {
            return null
        } catch (_: IOException) {
            return null
        }

        val cleanTitle = rawTitle?.substringBefore(" / ")?.trim() ?: return null
        if (cleanTitle.isEmpty()) return null

        val parts = cleanTitle.split(" : ", limit = 2)
        val title = parts[0].trim()
        if (title.isEmpty()) return null
        val subtitle = parts.getOrNull(1)?.trim()?.ifEmpty { null }

        return Book(
            isbn13 = if (cleanIsbn.length == 13) cleanIsbn else null,
            isbn10 = if (cleanIsbn.length == 10) cleanIsbn else null,
            title = title,
            subtitle = subtitle,
            authors = authors,
            publisher = publisher,
            publishedDate = publishedDate,
            description = descriptions.joinToString("\n\n").ifBlank { null },
            coverUrl = null,
            pageCount = pageCount,
            readingStatus = ReadingStatus.TO_READ
        )
    }

    internal fun extractPageCount(formatText: String): Int {
        // Matches patterns like "320 p.", "1 vol. (412 p.)", "256 pages"
        val match = PAGE_COUNT_REGEX.find(formatText)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }
}
