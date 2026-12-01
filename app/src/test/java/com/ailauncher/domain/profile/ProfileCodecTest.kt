package com.ailauncher.domain.profile

import com.ailauncher.domain.model.AppTheme
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ModelConfig
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileCodecTest {

    private val settings = LauncherSettings(appTheme = AppTheme.AMOLED, gridColumns = 5, iconPackPackage = "com.example.icons", searchHistory = true)

    private fun sample(): ProfileFile {
        val categories = ProfileCategories(
            launcher = LauncherSection(
                settings = ProfileSettingsMap.slice(settings, ProfileCategory.LAUNCHER),
                pages = 2,
                homeItems = listOf(
                    HomeItemRecord("app", 0, 1, 2, app = "com.example.mail/.Main"),
                    HomeItemRecord("folder", 1, 0, 0, folder = "Work & play"),
                    HomeItemRecord("launcher_widget", 0, 0, 0, spanX = 4, spanY = 2, widget = "TODO_TODAY"),
                ),
                folders = listOf(FolderRecord("Work & play", "Mail, <chat> \"and\" docs", "GREEN", 0, listOf("com.example.mail", "com.example.docs"))),
                apps = listOf(AppPrefRecord("com.example.mail/.Main", "com.example.mail", customLabel = "Mail ✉", hidden = false, dockPosition = 1)),
            ),
            appearance = ProfileSettingsMap.slice(settings, ProfileCategory.APPEARANCE),
            gestures = ProfileSettingsMap.slice(settings, ProfileCategory.GESTURES),
            aiConfiguration = AiConfigurationSection(ProfileSettingsMap.slice(settings, ProfileCategory.AI_CONFIGURATION), ProfileSettingsMap.toJson(ModelConfig())),
            aiMemories = listOf(MemoryRecord("My sister's birthday is 3 May", "PERSONAL", "HIGH", createdAt = 1_700_000_000_000)),
            assistantHistory = listOf(ChatRecord(role = "user", text = "hello\nthere", at = 1_700_000_000_000), ChatRecord(role = "assistant", text = "Hi!", at = 1_700_000_001_000)),
            productivity = ProductivitySection(
                settings = ProfileSettingsMap.slice(settings, ProfileCategory.PRODUCTIVITY),
                todos = listOf(TodoRecord("Buy milk", list = "Home", priority = "high", createdAt = 1_700_000_000_000)),
                planner = listOf(PlannerRecord("2026-12-02", "09:30", 45, "Deep work")),
                reminders = listOf(ReminderRecord("Call mum", 1_900_000_000_000)),
            ),
            automation = listOf(
                RoutineRecord(
                    "Work time",
                    enabled = true,
                    trigger = buildJsonObject {
                        put("type", "time")
                        put("minutes", 540)
                        put("days", buildJsonArray { add(JsonPrimitive(1)); add(JsonPrimitive(2)) })
                    },
                    actions = buildJsonArray { add(buildJsonObject { put("type", "minimal_home"); put("on", true) }) },
                ),
            ),
            appOrganization = AppOrganizationSection(listOf(CategoryRecord("com.example.mail", "PRODUCTIVITY", "USER")), listOf(AliasRecord("post", "com.example.mail/.Main"))),
            searchPreferences = SearchSection(ProfileSettingsMap.slice(settings, ProfileCategory.SEARCH_PREFERENCES), history = listOf("weather", "mail")),
            privacyPreferences = ProfileSettingsMap.slice(settings, ProfileCategory.PRIVACY_PREFERENCES),
        )
        return ProfileFile(ProfileMetadata(profileName = "Test", exportVersion = "1.14.0", exportedAt = "2026-12-01T10:00:00Z", categories = categories.present.map { it.key }), categories)
    }

    // ------------------------------------------------------------------------- settings map

    @Test
    fun everySettingIsInExactlyOneCategoryOrExcluded() {
        val fields = ProfileSettingsMap.toJson(LauncherSettings()).keys
        val assigned = ProfileSettingsMap.SETTINGS.values.flatten()
        assertThat(assigned).containsNoDuplicates()
        assertThat(assigned.toSet() intersect ProfileSettingsMap.EXCLUDED).isEmpty()
        // A new LauncherSettings field must be given a category here (or excluded on purpose).
        assertThat(assigned.toSet() + ProfileSettingsMap.EXCLUDED).containsExactlyElementsIn(fields)
    }

    @Test
    fun settingsRoundTripThroughEveryCategory() {
        var restored = LauncherSettings()
        ProfileSettingsMap.SETTINGS.keys.forEach { cat ->
            val (next, skipped) = ProfileSettingsMap.apply(restored, cat, ProfileSettingsMap.slice(settings, cat))
            assertThat(skipped).isEmpty()
            restored = next
        }
        assertThat(restored).isEqualTo(settings)
    }

    @Test
    fun badSettingValuesAreSkippedOneByOne() {
        val values = buildJsonObject {
            put("gridColumns", "lots")
            put("appTheme", "NO_SUCH_THEME")
            put("minimalMode", true)
            put("notARealSetting", 3)
            put("onboardingCompleted", true)
        }
        val (next, skipped) = ProfileSettingsMap.apply(LauncherSettings(), ProfileCategory.APPEARANCE, values)
        assertThat(next.minimalMode).isTrue()
        assertThat(next.gridColumns).isEqualTo(4)
        assertThat(next.onboardingCompleted).isFalse()
        assertThat(skipped).containsAtLeast("gridColumns", "appTheme", "notARealSetting", "onboardingCompleted")
    }

    // -------------------------------------------------------------------------------- JSON

    @Test
    fun jsonRoundTrip() {
        val file = sample()
        val text = ProfileCodec.toJson(file)
        assertThat(ProfileCodec.detect(text)).isEqualTo(ProfileCodec.Detected.JSON_PROFILE)
        assertThat(ProfileCodec.fromJson(text)).isEqualTo(file)
        assertThat(text).contains("\"schema_version\": 1")
        assertThat(text).contains("\"format\": \"ailauncher-profile\"")
    }

    @Test
    fun emptyProfileRoundTrips() {
        val file = ProfileFile(ProfileMetadata(profileName = "Empty", exportVersion = "1.14.0", exportedAt = "2026-12-01T10:00:00Z"))
        assertThat(ProfileCodec.fromJson(ProfileCodec.toJson(file))).isEqualTo(file)
        assertThat(ProfileCodec.fromXml(ProfileCodec.toXml(file))).isEqualTo(file)
        assertThat(file.categories.present).isEmpty()
    }

    @Test
    fun corruptedJsonIsRejectedWithAPlainMessage() {
        val text = ProfileCodec.toJson(sample())
        val cut = text.substring(0, text.length / 2)
        val e = assertThrows(ProfileException::class.java) { ProfileCodec.fromJson(cut) }
        assertThat(e.message).contains("isn't valid JSON")
        assertThrows(ProfileException::class.java) { ProfileCodec.fromJson("[1, 2, 3]") }
        assertThrows(ProfileException::class.java) { ProfileCodec.fromJson("""{"metadata": {"format": "something-else", "schema_version": 1}}""") }
        // Right shape outside, wrong inside.
        val wrong = text.replace("\"pages\": 2", "\"pages\": \"two\"")
        assertThat(assertThrows(ProfileException::class.java) { ProfileCodec.fromJson(wrong) }.message).contains("wrong shape")
    }

    @Test
    fun newerSchemaIsRefusedAndOlderIsMigrated() {
        val tree = ProfileCodec.toJsonTree(sample())
        fun withVersion(v: Int) = JsonObject(tree + ("metadata" to JsonObject(tree["metadata"]!!.jsonObject + ("schema_version" to JsonPrimitive(v))))).toString()
        val e = assertThrows(ProfileException::class.java) { ProfileCodec.fromJson(withVersion(ProfileMetadata.SCHEMA_VERSION + 1)) }
        assertThat(e.message).contains("newer version")
        assertThrows(ProfileException::class.java) { ProfileCodec.fromJson(withVersion(0)) }
        assertThat(ProfileCodec.fromJson(withVersion(1)).categories).isEqualTo(sample().categories)
    }

    @Test
    fun unknownFieldsFromALaterVersionAreIgnored() {
        val tree = ProfileCodec.toJsonTree(sample())
        val extra = JsonObject(tree + ("future_section" to buildJsonObject { put("x", 1) })).toString()
        assertThat(ProfileCodec.fromJson(extra)).isEqualTo(sample())
    }

    @Test
    fun oversizedFileIsRejected() {
        val big = " ".repeat(ProfileCodec.MAX_BYTES + 1)
        assertThat(assertThrows(ProfileException::class.java) { ProfileCodec.fromJson(big) }.message).contains("too large")
    }

    // --------------------------------------------------------------------------------- XML

    @Test
    fun xmlRoundTrip() {
        val file = sample()
        val xml = ProfileCodec.toXml(file)
        assertThat(ProfileCodec.detect(xml)).isEqualTo(ProfileCodec.Detected.XML_PROFILE)
        assertThat(xml).startsWith("<?xml")
        assertThat(ProfileCodec.fromXml(xml)).isEqualTo(file)
    }

    @Test
    fun xmlKeepsKeysThatAreNotXmlNames() {
        val odd = sample().copy(
            categories = sample().categories.copy(appearance = buildJsonObject {
                put("2fast", true)
                put("with space", "a < b & c")
                put("", JsonPrimitive(null as String?))
                put("back\\slash", "C:\\new \\u0041 tab\tbell\u0007 end")
            }),
        )
        assertThat(ProfileCodec.fromXml(ProfileCodec.toXml(odd))).isEqualTo(odd)
    }

    @Test
    fun corruptedXmlIsRejected() {
        val xml = ProfileCodec.toXml(sample())
        assertThrows(ProfileException::class.java) { ProfileCodec.fromXml(xml.substring(0, xml.length - 40)) }
        assertThrows(ProfileException::class.java) { ProfileCodec.fromXml("<other-root/>") }
    }

    @Test
    fun xmlWithADoctypeIsRefused() {
        // External entities could read files on the phone; a profile never needs a DOCTYPE.
        val evil = """<?xml version="1.0"?><!DOCTYPE x [<!ENTITY e SYSTEM "file:///etc/hosts">]><ailauncher-profile type="object"><metadata type="object"><profile_name type="string">&e;</profile_name></metadata></ailauncher-profile>"""
        assertThrows(ProfileException::class.java) { ProfileCodec.fromXml(evil) }
    }

    // ---------------------------------------------------------------------------- Markdown

    @Test
    fun markdownIsReadableAndDetectedButNotImportable() {
        val md = ProfileCodec.toMarkdown(sample())
        assertThat(md).startsWith("# ")
        assertThat(md).contains("Test")
        assertThat(md).contains("Buy milk")
        assertThat(md).contains("Work time")
        assertThat(ProfileCodec.detect(md)).isEqualTo(ProfileCodec.Detected.MARKDOWN)
        assertThat(ProfileFormat.MARKDOWN.importable).isFalse()
    }

    @Test
    fun detectsOtherFiles() {
        assertThat(ProfileCodec.detect("""{"format": "ailauncher-backup", "version": 1}""")).isEqualTo(ProfileCodec.Detected.LEGACY_BACKUP)
        assertThat(ProfileCodec.detect("""{"hello": 1}""")).isEqualTo(ProfileCodec.Detected.UNKNOWN)
        assertThat(ProfileCodec.detect("just text")).isEqualTo(ProfileCodec.Detected.UNKNOWN)
        assertThat(ProfileCodec.detect("﻿" + ProfileCodec.toJson(sample()))).isEqualTo(ProfileCodec.Detected.JSON_PROFILE)
    }

    // ---------------------------------------------------------------------------- crypto

    private val header = ProfileCrypto.Header("Test", "2026-12-01T10:00:00Z", 1, listOf("launcher", "ai_memories"))

    @Test
    fun encryptedProfileRoundTrips() {
        val json = ProfileCodec.toJson(sample())
        val sealed = ProfileCrypto.encrypt(json, ProfileFormat.JSON, header, "correct horse".toCharArray(), iterations = 100_000)
        assertThat(sealed).doesNotContain("Buy milk")
        assertThat(sealed).doesNotContain("birthday")
        assertThat(ProfileCodec.detect(sealed)).isEqualTo(ProfileCodec.Detected.ENCRYPTED_PROFILE)
        val envelope = ProfileCrypto.readEnvelope(sealed)
        assertThat(envelope.header).isEqualTo(header)
        val (format, plain) = ProfileCrypto.decrypt(envelope, "correct horse".toCharArray())
        assertThat(format).isEqualTo(ProfileFormat.JSON)
        assertThat(ProfileCodec.fromJson(plain)).isEqualTo(sample())
    }

    @Test
    fun encryptedXmlRoundTrips() {
        val xml = ProfileCodec.toXml(sample())
        val sealed = ProfileCrypto.encrypt(xml, ProfileFormat.XML, header, "pass phrase".toCharArray(), iterations = 100_000)
        val (format, plain) = ProfileCrypto.decrypt(ProfileCrypto.readEnvelope(sealed), "pass phrase".toCharArray())
        assertThat(format).isEqualTo(ProfileFormat.XML)
        assertThat(ProfileCodec.fromXml(plain)).isEqualTo(sample())
    }

    @Test
    fun wrongPassphraseIsReported() {
        val sealed = ProfileCrypto.encrypt("{}", ProfileFormat.JSON, header, "right one".toCharArray(), iterations = 100_000)
        assertThrows(ProfileCrypto.WrongPassphraseException::class.java) {
            ProfileCrypto.decrypt(ProfileCrypto.readEnvelope(sealed), "wrong one".toCharArray())
        }
    }

    @Test
    fun tamperedCiphertextOrHeaderIsDetected() {
        val sealed = ProfileCrypto.encrypt("{\"a\":1}", ProfileFormat.JSON, header, "secret pass".toCharArray(), iterations = 100_000)
        val envelope = ProfileCrypto.readEnvelope(sealed)
        // The header (shown before decrypting) is authenticated: changing it breaks decryption.
        val renamed = envelope.copy(header = envelope.header.copy(profileName = "Someone else"))
        assertThrows(ProfileCrypto.WrongPassphraseException::class.java) { ProfileCrypto.decrypt(renamed, "secret pass".toCharArray()) }
        val asXml = envelope.copy(payloadFormat = "xml")
        assertThrows(ProfileCrypto.WrongPassphraseException::class.java) { ProfileCrypto.decrypt(asXml, "secret pass".toCharArray()) }
        val bytes = java.util.Base64.getDecoder().decode(envelope.ciphertext)
        bytes[0] = (bytes[0].toInt() xor 1).toByte()
        val flipped = envelope.copy(ciphertext = java.util.Base64.getEncoder().encodeToString(bytes))
        assertThrows(ProfileCrypto.WrongPassphraseException::class.java) { ProfileCrypto.decrypt(flipped, "secret pass".toCharArray()) }
    }

    @Test
    fun suspiciousEnvelopesAreRefusedBeforeAnyWork() {
        val sealed = ProfileCrypto.encrypt("{}", ProfileFormat.JSON, header, "secret pass".toCharArray(), iterations = 100_000)
        assertThrows(ProfileException::class.java) { ProfileCrypto.readEnvelope(sealed.replace("\"iterations\": 100000", "\"iterations\": 999999999")) }
        assertThrows(ProfileException::class.java) { ProfileCrypto.readEnvelope(sealed.replace("\"iterations\": 100000", "\"iterations\": 10")) }
        assertThrows(ProfileException::class.java) { ProfileCrypto.readEnvelope(sealed.replace("PBKDF2WithHmacSHA256", "MD5")) }
        assertThrows(ProfileException::class.java) { ProfileCrypto.readEnvelope("not json") }
        assertThrows(IllegalArgumentException::class.java) { ProfileCrypto.encrypt("x", ProfileFormat.MARKDOWN, header, "secret pass".toCharArray()) }
    }

    @Test
    fun eachEncryptionUsesAFreshSaltAndNonce() {
        val a = ProfileCrypto.readEnvelope(ProfileCrypto.encrypt("{}", ProfileFormat.JSON, header, "same pass".toCharArray(), iterations = 100_000))
        val b = ProfileCrypto.readEnvelope(ProfileCrypto.encrypt("{}", ProfileFormat.JSON, header, "same pass".toCharArray(), iterations = 100_000))
        assertThat(a.salt).isNotEqualTo(b.salt)
        assertThat(a.iv).isNotEqualTo(b.iv)
        assertThat(a.ciphertext).isNotEqualTo(b.ciphertext)
    }
}
