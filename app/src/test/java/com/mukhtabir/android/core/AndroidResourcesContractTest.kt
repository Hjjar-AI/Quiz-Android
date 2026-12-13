package com.mukhtabir.android.core

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class AndroidResourcesContractTest {
    private val sources = sequenceOf(File("src"), File("app/src")).first { it.resolve("main/AndroidManifest.xml").isFile }
    private val android = "http://schemas.android.com/apk/res/android"
    private val placeholders = Regex("%(?:[0-9]+\\$)?[sdf]")

    @Test fun `translatable resources keep Arabic keys and positional placeholders in sync`() {
        val catalogs = listOf("shared/strings.xml", "shared/api_errors.xml", "shared/demo.xml", "demo/strings.xml")
        for (catalog in catalogs) {
            val (module, file) = catalog.split('/')
            val english = xml("$module/res/values/$file")
            val arabic = xml("$module/res/values-ar/$file")
            val englishStrings = english.elements("string").filter { its -> its.getAttribute("translatable") != "false" }
            val arabicStrings = arabic.elements("string")
            assertEquals(catalog, englishStrings.map { it.getAttribute("name") }.sorted(),
                arabicStrings.map { it.getAttribute("name") }.sorted())
            val translations = arabicStrings.associateBy { it.getAttribute("name") }
            for (text in englishStrings) {
                val key = text.getAttribute("name")
                assertEquals("$catalog/$key", formatKeys(text), formatKeys(translations.getValue(key)))
            }
            val translatedPlurals = arabic.elements("plurals").associateBy { it.getAttribute("name") }
            val originalPlurals = english.elements("plurals")
            assertEquals(originalPlurals.map { it.getAttribute("name") }.toSet(), translatedPlurals.keys)
            for (plural in originalPlurals) {
                val key = plural.getAttribute("name")
                val other = plural.elements("item").single { it.getAttribute("quantity") == "other" }
                val translated = translatedPlurals.getValue(key).elements("item")
                    .single { it.getAttribute("quantity") == "other" }
                assertEquals("$catalog/$key", formatKeys(other), formatKeys(translated))
            }
        }
        val launcher = xml("shared/res/values/strings.xml").elements("string")
            .single { it.getAttribute("name") == "launcher_name" }
        assertEquals("false", launcher.getAttribute("translatable"))
        assertFalse(xml("shared/res/values-ar/strings.xml").elements("string")
            .any { it.getAttribute("name") == "launcher_name" })
    }

    @Test fun `Help and Privacy sections have matching ordered identities and readable content`() {
        for (document in listOf("manual", "privacy")) {
            fun sections(locale: String) = Json.parseToJsonElement(
                sources.resolve("main/assets/content/$document.$locale.json").readText(),
            ).jsonObject.getValue("sections").jsonArray.map { it.jsonObject }
            val english = sections("en")
            val arabic = sections("ar")
            assertTrue(document, english.isNotEmpty())
            val ids = english.map { it.getValue("id") }
            assertEquals(document, ids, arabic.map { it.getValue("id") })
            assertEquals(document, ids.size, ids.toSet().size)
            for (section in english + arabic) {
                assertTrue(section.getValue("title").jsonPrimitive.content.isNotBlank())
                assertTrue(section.getValue("content").jsonPrimitive.content.isNotBlank())
            }
        }
    }

    @Test fun `main manifest exposes the two app link hosts and keeps reminder receiver internal`() {
        val manifest = xml("main/AndroidManifest.xml")
        // Android combines the scheme and host attributes of all data elements within a filter.
        val hosts = manifest.elements("intent-filter").flatMap { filter ->
            val data = filter.elements("data")
            val schemes = data.map { it.androidAttribute("scheme") }.filter(String::isNotEmpty).toSet()
            if ("mukhtabir" !in schemes) return@flatMap emptyList()

            assertEquals(setOf("mukhtabir"), schemes)
            data.map { it.androidAttribute("host") }.filter(String::isNotEmpty).also {
                assertTrue("A mukhtabir filter must name its hosts", it.isNotEmpty())
            }
        }
        assertEquals(listOf("exams", "questions"), hosts.sorted())
        val receiver = manifest.elements("receiver").single { it.androidAttribute("name").endsWith("StudyReminderReceiver") }
        assertEquals("false", receiver.androidAttribute("exported"))
        assertEquals(setOf("android.intent.action.BOOT_COMPLETED", "android.intent.action.TIME_SET",
            "android.intent.action.TIMEZONE_CHANGED"), receiver.elements("action").map { it.androidAttribute("name") }.toSet())
        val configuration = manifest.elements("application").single()
        assertEquals("false", configuration.androidAttribute("allowBackup"))
        assertEquals("true", configuration.androidAttribute("supportsRtl"))
        assertEquals("@xml/network_security_config", configuration.androidAttribute("networkSecurityConfig"))
        assertEquals(setOf("system", "user"), xml("main/res/xml/network_security_config.xml").elements("certificates")
            .map { it.getAttribute("src") }.toSet())
    }

    @Test fun `backup rules exclude preferences and camera provider grants access only to its cache directory`() {
        val manifest = xml("main/AndroidManifest.xml")
        val application = manifest.elements("application").single()
        assertEquals("@xml/backup_rules", application.androidAttribute("fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", application.androidAttribute("dataExtractionRules"))
        val extraction = xml("main/res/xml/data_extraction_rules.xml")
        for (rule in listOf(xml("main/res/xml/backup_rules.xml"), extraction.elements("cloud-backup").single(),
            extraction.elements("device-transfer").single())) {
            val exclusion = rule.elements("exclude").single()
            assertEquals("sharedpref", exclusion.getAttribute("domain"))
            assertEquals(".", exclusion.getAttribute("path"))
        }
        val camera = manifest.elements("provider").single { it.androidAttribute("authorities").endsWith(".camera") }
        assertEquals("false", camera.androidAttribute("exported"))
        assertEquals("true", camera.androidAttribute("grantUriPermissions"))
        val paths = xml("main/res/xml/camera_paths.xml")
        assertEquals("question-camera/", paths.elements("cache-path").single().getAttribute("path"))
        assertEquals(1, paths.elements("*").size)
    }

    private fun xml(path: String): Element = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
    }.newDocumentBuilder().parse(sources.resolve(path)).documentElement

    private fun Element.elements(tag: String): List<Element> = getElementsByTagName(tag).let { nodes ->
        (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun Element.androidAttribute(name: String): String = getAttributeNS(android, name)
    private fun formatKeys(text: Element): List<String> = placeholders.findAll(text.textContent).map { it.value }.sorted().toList()
}
