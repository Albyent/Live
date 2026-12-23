package app.live.sanctuary.security

import app.live.sanctuary.anchor.QrCodeGenerator
import app.live.sanctuary.data.security.AnchorTokenVerifier
import app.live.sanctuary.domain.AnchorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Automated security & privacy invariants for Live:
 * - Zero INTERNET / ACCESS_NETWORK_STATE permissions (air-gapped by Android OS kernel).
 * - allowBackup="false" so reflections and vault state are never silently backed up.
 * - Sensitive components stay non-exported.
 * - Device Admin requests zero destructive policies.
 * - QR anchor payloads never double-prefix full URIs.
 */
class ManifestSecurityTest {

    private fun resolveAppFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from working dir ${File(".").absolutePath}")
    }

    private fun stripXmlComments(xml: String): String =
        xml.replace(Regex("<!--[\\s\\S]*?-->"), "")

    @Test
    fun manifestOmitsInternetAndNetworkPermissions() {
        val manifest = stripXmlComments(resolveAppFile("src/main/AndroidManifest.xml").readText())
        assertFalse(
            "Live must NEVER declare android.permission.INTERNET",
            manifest.contains("android.permission.INTERNET")
        )
        assertFalse(
            "Live must NEVER declare ACCESS_NETWORK_STATE",
            manifest.contains("ACCESS_NETWORK_STATE")
        )
    }

    @Test
    fun manifestDisablesCloudBackupAndProtectsInternalComponents() {
        val manifest = stripXmlComments(resolveAppFile("src/main/AndroidManifest.xml").readText())
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
        assertTrue(manifest.contains("android:fullBackupContent=\"false\""))
        assertTrue(
            "InterventionActivity must not be exported",
            manifest.contains("InterventionActivity") &&
                manifest.substringAfter("InterventionActivity")
                    .substringBefore("/>")
                    .contains("android:exported=\"false\"")
        )
        assertTrue(
            "SessionMonitorService must not be exported",
            manifest.contains("SessionMonitorService") &&
                manifest.substringAfter("SessionMonitorService")
                    .substringBefore("</service>")
                    .contains("android:exported=\"false\"")
        )
    }

    @Test
    fun deviceAdminRequestsZeroDestructivePolicies() {
        val xml = stripXmlComments(resolveAppFile("src/main/res/xml/device_admin_receiver.xml").readText())
        assertFalse(xml.contains("wipe-data"))
        assertFalse(xml.contains("force-lock"))
        assertFalse(xml.contains("reset-password"))
        assertFalse(xml.contains("limit-password"))
    }

    @Test
    fun qrCodeGeneratorAndAnchorTokenVerifierStayAlignedWithoutDoublePrefix() {
        val roomToken = AnchorTokenVerifier.generateToken(AnchorKind.ROOM)
        val builtRoom = QrCodeGenerator.buildAnchorPayload(AnchorKind.ROOM, roomToken)
        assertEquals(roomToken, builtRoom)

        val bibleToken = AnchorTokenVerifier.generateToken(AnchorKind.BIBLE_BOOKMARK)
        val builtBible = QrCodeGenerator.buildAnchorPayload(AnchorKind.BIBLE_BOOKMARK, bibleToken)
        assertEquals(bibleToken, builtBible)

        val parsed = QrCodeGenerator.parseAnchorPayload(builtRoom)
        assertEquals(AnchorKind.ROOM, parsed?.kind)
        assertTrue(AnchorTokenVerifier.isValidTokenFormat(builtRoom, AnchorKind.ROOM))
    }
}
