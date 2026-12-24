package com.ailauncher.domain.vault

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class PrivateFileRulesTest {

    private fun file(id: String, name: String, mime: String, size: Long = 10, addedAt: Long = 0) =
        PrivateFile(id = id, name = name, mimeType = mime, size = size, addedAt = addedAt)

    @Test
    fun kindComesFromTheTypeThenTheName() {
        assertThat(PrivateFileRules.kindOf("image/jpeg", "x")).isEqualTo(PrivateFileKind.PHOTO)
        assertThat(PrivateFileRules.kindOf("VIDEO/MP4", "x")).isEqualTo(PrivateFileKind.VIDEO)
        assertThat(PrivateFileRules.kindOf("audio/ogg", "x")).isEqualTo(PrivateFileKind.AUDIO)
        assertThat(PrivateFileRules.kindOf("application/pdf", "x")).isEqualTo(PrivateFileKind.DOCUMENT)
        assertThat(PrivateFileRules.kindOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "x"))
            .isEqualTo(PrivateFileKind.DOCUMENT)
        // A vague type: the name decides.
        assertThat(PrivateFileRules.kindOf("application/octet-stream", "Song.MP3")).isEqualTo(PrivateFileKind.AUDIO)
        assertThat(PrivateFileRules.kindOf("application/octet-stream", "clip.mkv")).isEqualTo(PrivateFileKind.VIDEO)
        assertThat(PrivateFileRules.kindOf("application/octet-stream", "IMG_1.HEIC")).isEqualTo(PrivateFileKind.PHOTO)
        assertThat(PrivateFileRules.kindOf("application/octet-stream", "notes.docx")).isEqualTo(PrivateFileKind.DOCUMENT)
        assertThat(PrivateFileRules.kindOf("application/zip", "backup.zip")).isEqualTo(PrivateFileKind.OTHER)
        assertThat(PrivateFileRules.kindOf("", "no-extension")).isEqualTo(PrivateFileKind.OTHER)
    }

    @Test
    fun eachKindOpensInTheRightViewer() {
        assertThat(PrivateFileRules.viewerFor("image/png", "a.png")).isEqualTo(PrivateViewer.IMAGE)
        assertThat(PrivateFileRules.viewerFor("video/mp4", "a.mp4")).isEqualTo(PrivateViewer.MEDIA)
        assertThat(PrivateFileRules.viewerFor("audio/mpeg", "a.mp3")).isEqualTo(PrivateViewer.MEDIA)
        assertThat(PrivateFileRules.viewerFor("application/pdf", "a.pdf")).isEqualTo(PrivateViewer.PDF)
        assertThat(PrivateFileRules.viewerFor("application/octet-stream", "a.pdf")).isEqualTo(PrivateViewer.PDF)
        assertThat(PrivateFileRules.viewerFor("text/plain", "a.txt")).isEqualTo(PrivateViewer.TEXT)
        assertThat(PrivateFileRules.viewerFor("application/json", "a.json")).isEqualTo(PrivateViewer.TEXT)
        // Shown by another app (chosen by the user).
        assertThat(PrivateFileRules.viewerFor("text/html", "a.html")).isEqualTo(PrivateViewer.NONE)
        assertThat(PrivateFileRules.viewerFor("application/msword", "a.doc")).isEqualTo(PrivateViewer.NONE)
        assertThat(PrivateFileRules.viewerFor("application/zip", "a.zip")).isEqualTo(PrivateViewer.NONE)
    }

    @Test
    fun aMissingTypeIsGuessedFromTheName() {
        assertThat(PrivateFileRules.mimeTypeFor("image/png", "a.jpg")).isEqualTo("image/png")
        assertThat(PrivateFileRules.mimeTypeFor(" Image/PNG ", "a")).isEqualTo("image/png")
        assertThat(PrivateFileRules.mimeTypeFor(null, "a.JPG")).isEqualTo("image/jpeg")
        assertThat(PrivateFileRules.mimeTypeFor("application/octet-stream", "a.pdf")).isEqualTo("application/pdf")
        assertThat(PrivateFileRules.mimeTypeFor("", "song.m4a")).isEqualTo("audio/mp4")
        assertThat(PrivateFileRules.mimeTypeFor("nonsense", "x.unknown")).isEqualTo("application/octet-stream")
    }

    @Test
    fun namesAreMadeSafe() {
        assertThat(PrivateFileRules.cleanName("DCIM/Camera/IMG_1.jpg")).isEqualTo("IMG_1.jpg")
        assertThat(PrivateFileRules.cleanName("C:\\Users\\me\\a.txt")).isEqualTo("a.txt")
        assertThat(PrivateFileRules.cleanName("bad<>:\"|?*\u0000name.pdf")).isEqualTo("badname.pdf")
        assertThat(PrivateFileRules.cleanName("..")).isEqualTo("File")
        assertThat(PrivateFileRules.cleanName(null, "Photo")).isEqualTo("Photo")
        assertThat(PrivateFileRules.cleanName("  .hidden  ")).isEqualTo("hidden")
        val long = "x".repeat(300) + ".jpeg"
        val clean = PrivateFileRules.cleanName(long)
        assertThat(clean.length).isAtMost(PrivateFileRules.MAX_NAME_LENGTH)
        assertThat(clean).endsWith(".jpeg")
    }

    @Test
    fun renamingKeepsTheExtension() {
        assertThat(PrivateFileRules.renamed("IMG_1.jpg", "Beach")).isEqualTo("Beach.jpg")
        assertThat(PrivateFileRules.renamed("IMG_1.jpg", "Beach.png")).isEqualTo("Beach.png")
        assertThat(PrivateFileRules.renamed("notes", "Plans")).isEqualTo("Plans")
        assertThat(PrivateFileRules.renamed("a.pdf", "   ")).isNull()
        assertThat(PrivateFileRules.renamed("a.pdf", "folder/name")).isEqualTo("name.pdf")
    }

    @Test
    fun filtersSearchesAndSorts() {
        val files = listOf(
            file("1", "beach.jpg", "image/jpeg", size = 300, addedAt = 1),
            file("2", "Beach video.mp4", "video/mp4", size = 900, addedAt = 3),
            file("3", "taxes.pdf", "application/pdf", size = 50, addedAt = 2),
            file("4", "alpha.jpg", "image/jpeg", size = 300, addedAt = 3),
        )
        assertThat(PrivateFileRules.visible(files, null, "", PrivateFileSort.NEWEST).map { it.id }).containsExactly("4", "2", "3", "1").inOrder()
        assertThat(PrivateFileRules.visible(files, null, "", PrivateFileSort.OLDEST).map { it.id }).containsExactly("1", "3", "4", "2").inOrder()
        assertThat(PrivateFileRules.visible(files, null, "", PrivateFileSort.NAME).map { it.id }).containsExactly("4", "2", "1", "3").inOrder()
        assertThat(PrivateFileRules.visible(files, null, "", PrivateFileSort.LARGEST).map { it.id }).containsExactly("2", "4", "1", "3").inOrder()
        assertThat(PrivateFileRules.visible(files, PrivateFileKind.PHOTO, "", PrivateFileSort.NAME).map { it.id }).containsExactly("4", "1").inOrder()
        // A space sorts before a dot: "beach video.mp4" comes before "beach.jpg".
        assertThat(PrivateFileRules.visible(files, null, " BEACH ", PrivateFileSort.NAME).map { it.id }).containsExactly("2", "1").inOrder()
        assertThat(PrivateFileRules.visible(files, PrivateFileKind.AUDIO, "", PrivateFileSort.NAME)).isEmpty()
        assertThat(PrivateFileRules.counts(files)).containsExactly(PrivateFileKind.PHOTO, 2, PrivateFileKind.VIDEO, 1, PrivateFileKind.DOCUMENT, 1)
    }

    @Test
    fun keepsRoomFreeOnThePhone() {
        val margin = PrivateFileRules.FREE_SPACE_MARGIN
        assertThat(PrivateFileRules.fits(100, margin + 100)).isTrue()
        assertThat(PrivateFileRules.fits(101, margin + 100)).isFalse()
        assertThat(PrivateFileRules.fits(-1, Long.MAX_VALUE)).isFalse()
    }

    @Test
    fun formatsSizesAndLengths() {
        assertThat(PrivateFileRules.size(0)).isEqualTo("0 B")
        assertThat(PrivateFileRules.size(999)).isEqualTo("999 B")
        assertThat(PrivateFileRules.size(1_500)).isEqualTo("1.5 kB")
        assertThat(PrivateFileRules.size(4_200_000)).isEqualTo("4.2 MB")
        assertThat(PrivateFileRules.size(250_000_000)).isEqualTo("250 MB")
        assertThat(PrivateFileRules.size(999_990_000)).isEqualTo("1.0 GB")
        assertThat(PrivateFileRules.duration(65_000)).isEqualTo("1:05")
        assertThat(PrivateFileRules.duration(3_723_000)).isEqualTo("1:02:03")
        assertThat(PrivateFileRules.duration(-5)).isEqualTo("0:00")
    }

    @Test
    fun describesAnImport() {
        assertThat(PrivateFileRules.importMessage(PrivateImportResult(added = 1, failed = 0))).isEqualTo("1 file added to Private Space")
        assertThat(PrivateFileRules.importMessage(PrivateImportResult(added = 3, failed = 1, removed = 2, notRemoved = 1)))
            .isEqualTo("3 files added to Private Space · 1 couldn't be read · 2 removed from the phone · 1 still on the phone (delete it in your files app)")
        assertThat(PrivateFileRules.importMessage(PrivateImportResult(added = 0, failed = 0, noSpace = true)))
            .isEqualTo("Nothing was added · the phone is almost full")
    }

    @Test
    fun importProgressStaysBetweenZeroAndOne() {
        assertThat(PrivateImportProgress(0, 2, 0, 0).fraction).isAtLeast(0f)
        assertThat(PrivateImportProgress(1, 2, 50, 100).fraction).isWithin(0.01f).of(0.5f)
        assertThat(PrivateImportProgress(2, 2, 200, 100).fraction).isAtMost(1f)
    }

    @Test
    fun theIndexReadsBackAndToleratesNewFields() {
        val json = Json { ignoreUnknownKeys = true }
        val index = PrivateFileIndex(files = listOf(file("a".repeat(32), "x.jpg", "image/jpeg").copy(durationMs = 5, hasThumbnail = true)))
        val text = json.encodeToString(PrivateFileIndex.serializer(), index)
        assertThat(json.decodeFromString(PrivateFileIndex.serializer(), text)).isEqualTo(index)
        val newer = text.replace("\"files\"", "\"later\":1,\"files\"")
        assertThat(json.decodeFromString(PrivateFileIndex.serializer(), newer)).isEqualTo(index)
    }
}
