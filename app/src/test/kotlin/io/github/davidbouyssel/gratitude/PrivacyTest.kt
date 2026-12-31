package io.github.davidbouyssel.gratitude

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

@RunWith(AndroidJUnit4::class)
class PrivacyTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private val allDomains = setOf(
        "root", "file", "database", "sharedpref", "external",
        "device_root", "device_file", "device_database", "device_sharedpref",
    )

    @Test
    fun `app never asks for network access`() {
        val requested = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toSet()

        assertFalse(android.Manifest.permission.INTERNET in requested)
        assertFalse(android.Manifest.permission.ACCESS_NETWORK_STATE in requested)
    }

    @Test
    fun `backup is disabled`() {
        assertEquals(0, app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun `cloud backup and device transfer exclude every domain`() {
        val excluded = excludedDomains(R.xml.data_extraction_rules)

        assertEquals(allDomains, excluded["cloud-backup"])
        assertEquals(allDomains, excluded["device-transfer"])
    }

    @Test
    fun `legacy backup excludes every domain`() {
        assertEquals(allDomains, excludedDomains(R.xml.full_backup_content)["full-backup-content"])
    }

    /** Maps each section of a backup rules file to the domains it excludes entirely. */
    private fun excludedDomains(resource: Int): Map<String, Set<String>> {
        val result = mutableMapOf<String, MutableSet<String>>()
        val parser: XmlResourceParser = app.resources.getXml(resource)
        var section = ""
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            if (parser.name == "exclude") {
                if (parser.getAttributeValue(null, "path") == ".") {
                    result.getOrPut(section) { mutableSetOf() } += parser.getAttributeValue(null, "domain")
                }
            } else {
                section = parser.name
            }
        }
        return result
    }
}
