package com.ailauncher.data.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Privacy check (1.9): Android's cloud backup gets nothing from the launcher; a phone-to-phone
 * transfer the user starts still works.
 */
class BackupRulesTest {

    /** Gradle runs unit tests from the module directory. */
    private fun xml(name: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$name")).documentElement

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    @Test
    fun android12CloudBackupExcludesEveryDomain() {
        val rules = xml("data_extraction_rules.xml")
        val cloud = rules.children("cloud-backup").single()
        assertThat(cloud.children("include")).isEmpty()
        val excluded = cloud.children("exclude").filter { it.getAttribute("path") == "." }.map { it.getAttribute("domain") }
        assertThat(excluded).containsExactly("root", "file", "database", "sharedpref", "external")
        // Phone-to-phone transfer stays on, with nothing left out.
        assertThat(rules.children("device-transfer")).hasSize(1)
    }

    @Test
    fun android10And11BackupOnlyForPhoneToPhoneTransfers() {
        val rules = xml("backup_rules.xml")
        val includes = rules.children("include")
        assertThat(includes.map { it.getAttribute("domain") }).containsExactly("sharedpref", "file", "database")
        includes.forEach { assertThat(it.getAttribute("requireFlags")).isEqualTo("deviceToDeviceTransfer") }
    }

    @Test
    fun theManifestUsesBothRuleFiles() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertThat(manifest).contains("android:dataExtractionRules=\"@xml/data_extraction_rules\"")
        assertThat(manifest).contains("android:fullBackupContent=\"@xml/backup_rules\"")
    }
}
