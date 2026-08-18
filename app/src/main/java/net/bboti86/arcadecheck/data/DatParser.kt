package net.bboti86.arcadecheck.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

class DatParser {

    fun parse(inputStream: InputStream): DatProfile {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)

        var header = DatHeader("", "", "", "")
        val games = mutableListOf<Game>()

        var eventType = parser.eventType
        var currentGameName = ""
        var currentGameDescription = ""
        var currentRoms = mutableListOf<Rom>()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (tagName) {
                        "header" -> header = parseHeader(parser)
                        "game" -> {
                            currentGameName = parser.getAttributeValue(null, "name") ?: ""
                            currentGameDescription = ""
                            currentRoms = mutableListOf()
                        }
                        "description" -> {
                            if (parser.depth == 3) {
                                currentGameDescription = readText(parser)
                            }
                        }
                        "rom" -> {
                            val name = parser.getAttributeValue(null, "name") ?: ""
                            val size = parser.getAttributeValue(null, "size")?.toLongOrNull() ?: 0L
                            val crc = parser.getAttributeValue(null, "crc") ?: ""
                            currentRoms.add(Rom(name, size, crc.lowercase()))
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (tagName == "game") {
                        games.add(Game(currentGameName, currentGameDescription, currentRoms))
                    }
                }
            }
            eventType = parser.next()
        }

        return DatProfile(header, games)
    }

    private fun parseHeader(parser: XmlPullParser): DatHeader {
        var name = ""
        var description = ""
        var version = ""
        var author = ""

        while (!(parser.next() == XmlPullParser.END_TAG && parser.name == "header")) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "name" -> name = readText(parser)
                "description" -> description = readText(parser)
                "version" -> version = readText(parser)
                "author" -> author = readText(parser)
                else -> skip(parser)
            }
        }
        return DatHeader(name, description, version, author)
    }

    private fun readText(parser: XmlPullParser): String {
        var result = ""
        if (parser.next() == XmlPullParser.TEXT) {
            result = parser.text
            parser.nextTag()
        }
        return result
    }

    private fun skip(parser: XmlPullParser) {
        if (parser.eventType != XmlPullParser.START_TAG) {
            throw IllegalStateException()
        }
        var depth = 1
        while (depth != 0) {
            when (parser.next()) {
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.START_TAG -> depth++
            }
        }
    }
}
