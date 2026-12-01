package com.marco.audiopro.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun comparaVersiones() {
        assertTrue(Updates.isNewer("3.4", "3.3"))
        assertTrue(Updates.isNewer("3.3.1", "3.3"))
        assertTrue(Updates.isNewer("3.10", "3.9"))
        assertTrue(Updates.isNewer("4.0", "3.9.9"))
        assertFalse(Updates.isNewer("3.3", "3.3"))
        assertFalse(Updates.isNewer("3.3.0", "3.3"))
        assertFalse(Updates.isNewer("3.2.2", "3.3"))
    }

    @Test fun leeElReleaseDeGitHub() {
        val json = """
            {"tag_name":"v3.4","name":"v3.4 — Se actualiza sola","body":"Notas",
             "assets":[
               {"name":"Flacker.apk","browser_download_url":"https://github.com/Mapka21/flacker/releases/download/v3.4/Flacker.apk"},
               {"name":"Flacker-Windows.zip","browser_download_url":"https://github.com/Mapka21/flacker/releases/download/v3.4/Flacker-Windows.zip"}
             ]}
        """.trimIndent()
        val r = Updates.parseRelease(json)!!
        assertEquals("3.4", r.version)
        assertEquals("v3.4 — Se actualiza sola", r.title)
        assertTrue(r.apkUrl!!.endsWith("/Flacker.apk"))
        assertTrue(r.zipUrl!!.endsWith("/Flacker-Windows.zip"))
    }

    @Test fun sinArchivosNoHayUrl() {
        val r = Updates.parseRelease("""{"tag_name":"v3.4","assets":[]}""")!!
        assertNull(r.apkUrl)
        assertNull(r.zipUrl)
        assertEquals("Flacker 3.4", r.title)
    }
}
