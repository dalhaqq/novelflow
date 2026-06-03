package dev.novelflow.api.epub

import dev.novelflow.application.readmodel.ChapterReadModel
import dev.novelflow.application.readmodel.NovelReadModel
import java.io.ByteArrayOutputStream
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubGenerator {

    fun generate(novel: NovelReadModel, chapters: List<ChapterReadModel>, authorName: String): ByteArray {
        val sorted = chapters.sortedBy { it.orderIndex }
        val uid = "urn:uuid:${UUID.randomUUID()}"
        val now = java.time.Instant.now().atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            // 1. mimetype (first, uncompressed)
            val mimeEntry = ZipEntry("mimetype")
            mimeEntry.method = ZipEntry.STORED
            mimeEntry.size = 20
            mimeEntry.compressedSize = 20
            mimeEntry.crc = crc32("application/epub+zip".toByteArray())
            zip.putNextEntry(mimeEntry)
            zip.write("application/epub+zip".toByteArray())
            zip.closeEntry()

            // 2. META-INF/container.xml
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write(containerXml().toByteArray())
            zip.closeEntry()

            // 3. OEBPS/content.opf
            zip.putNextEntry(ZipEntry("OEBPS/content.opf"))
            zip.write(contentOpf(novel, uid, now, authorName, sorted).toByteArray())
            zip.closeEntry()

            // 4. OEBPS/toc.ncx
            zip.putNextEntry(ZipEntry("OEBPS/toc.ncx"))
            zip.write(tocNcx(novel, uid, sorted).toByteArray())
            zip.closeEntry()

            // 5. OEBPS/style.css
            zip.putNextEntry(ZipEntry("OEBPS/style.css"))
            zip.write(styleCss().toByteArray())
            zip.closeEntry()

            // 6. Chapter XHTML files
            for ((index, ch) in sorted.withIndex()) {
                val filename = "OEBPS/chapter-${index + 1}.xhtml"
                zip.putNextEntry(ZipEntry(filename))
                zip.write(chapterXhtml(novel.title, ch).toByteArray())
                zip.closeEntry()
            }
        }

        return baos.toByteArray()
    }

    private fun containerXml() = """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""

    private fun contentOpf(
        novel: NovelReadModel,
        uid: String,
        now: String,
        author: String,
        chapters: List<ChapterReadModel>,
    ): String {
        val items = buildString {
            for ((i, _) in chapters.withIndex()) {
                val id = "chapter-${i + 1}"
                appendLine("""    <item id="$id" href="chapter-${i + 1}.xhtml" media-type="application/xhtml+xml"/>""")
            }
        }
        val itemrefs = buildString {
            for ((i, _) in chapters.withIndex()) {
                appendLine("""    <itemref idref="chapter-${i + 1}"/>""")
            }
        }
        return """<?xml version="1.0" encoding="UTF-8"?>
<package version="3.0" unique-identifier="book-id" xmlns="http://www.idpf.org/2007/opf"
         xmlns:dc="http://purl.org/dc/elements/1.1/">
  <metadata>
    <dc:identifier id="book-id">$uid</dc:identifier>
    <dc:title>${escapeXml(novel.title)}</dc:title>
    <dc:creator>${escapeXml(author)}</dc:creator>
    <dc:language>en</dc:language>
    <dc:date>$now</dc:date>
    <meta property="dcterms:modified">$now</meta>
  </metadata>
  <manifest>
    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
    <item id="style" href="style.css" media-type="text/css"/>
$items
  </manifest>
  <spine toc="ncx">
$itemrefs
  </spine>
</package>"""
    }

    private fun tocNcx(
        novel: NovelReadModel,
        uid: String,
        chapters: List<ChapterReadModel>,
    ): String {
        val navPoints = buildString {
            var playOrder = 1
            for ((i, ch) in chapters.withIndex()) {
                val label = if (ch.title.isNotBlank()) ch.title else "Chapter ${ch.orderIndex}"
                appendLine("""    <navPoint id="nav-${i + 1}" playOrder="$playOrder">""")
                appendLine("""      <navLabel><text>${escapeXml(label)}</text></navLabel>""")
                appendLine("""      <content src="chapter-${i + 1}.xhtml"/>""")
                appendLine("""    </navPoint>""")
                playOrder++
            }
        }
        return """<?xml version="1.0" encoding="UTF-8"?>
<ncx version="2005-1" xmlns="http://www.daisy.org/z3986/2005/ncx/">
  <head>
    <meta name="dtb:uid" content="$uid"/>
    <meta name="dtb:depth" content="1"/>
    <meta name="dtb:totalPageCount" content="0"/>
    <meta name="dtb:maxPageNumber" content="0"/>
  </head>
  <docTitle><text>${escapeXml(novel.title)}</text></docTitle>
  <navMap>
$navPoints
  </navMap>
</ncx>"""
    }

    private fun chapterXhtml(novelTitle: String, chapter: ChapterReadModel): String {
        val title = escapeXml(chapter.title)
        val body = chapterContentHtml(chapter.content ?: "")
        return """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head>
  <title>$title</title>
  <link rel="stylesheet" type="text/css" href="style.css"/>
</head>
<body epub:type="bodymatter">
  <h1>$title</h1>
$body
</body>
</html>"""
    }

    private fun chapterContentHtml(raw: String): String {
        if (raw.isBlank()) return ""

        // Split into paragraphs at double newlines or single newlines
        val paragraphs = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split(Regex("\n{2,}"))
            .filter { it.isNotBlank() }

        return buildString {
            for (p in paragraphs) {
                // Handle markdown-style headers
                val (tag, text) = when {
                    p.trimStart().startsWith("### ") -> "h2" to p.trimStart().removePrefix("### ")
                    p.trimStart().startsWith("## ") -> "h2" to p.trimStart().removePrefix("## ")
                    p.trimStart().startsWith("# ") -> "h1" to p.trimStart().removePrefix("# ")
                    else -> "p" to p
                }
                val content = escapeXml(text.replace("\n", " "))
                appendLine("  <$tag>$content</$tag>")
            }
        }
    }

    private fun styleCss() = """body { font-family: Georgia, serif; line-height: 1.6; max-width: 40em; margin: 0 auto; padding: 1em; }
h1 { font-size: 1.5em; margin-top: 1.5em; margin-bottom: 0.5em; page-break-before: always; }
h1:first-of-type { page-break-before: avoid; }
h2 { font-size: 1.2em; margin-top: 1em; }
p { text-indent: 1.5em; margin: 0.5em 0; }
p:first-of-type { text-indent: 0; }"""

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun crc32(data: ByteArray): Long {
        val crc = java.util.zip.CRC32()
        crc.update(data)
        return crc.value
    }
}
