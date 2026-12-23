package app.live.sanctuary.domain

import app.live.sanctuary.data.security.AnchorSecretStore
import app.live.sanctuary.data.security.AnchorTokenVerifier
import app.live.sanctuary.data.security.InMemoryAnchorKeyValueStorage
import app.live.sanctuary.data.security.SaltedTokenHash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnchorTokenVerifierTest {

    @Test
    fun `generates valid unique tokens for room and bible bookmark kinds`() {
        val room1 = AnchorTokenVerifier.generateToken(AnchorKind.ROOM)
        val room2 = AnchorTokenVerifier.generateToken(AnchorKind.ROOM)
        val bible = AnchorTokenVerifier.generateToken(AnchorKind.BIBLE_BOOKMARK)

        assertTrue(room1.startsWith(AnchorTokenVerifier.ROOM_PREFIX))
        assertTrue(bible.startsWith(AnchorTokenVerifier.BIBLE_PREFIX))
        assertNotEquals(room1, room2)

        assertEquals(AnchorKind.ROOM, AnchorTokenVerifier.parseKind(room1))
        assertEquals(AnchorKind.BIBLE_BOOKMARK, AnchorTokenVerifier.parseKind(bible))
        assertTrue(AnchorTokenVerifier.isValidTokenFormat(room1, AnchorKind.ROOM))
        assertFalse(AnchorTokenVerifier.isValidTokenFormat(room1, AnchorKind.BIBLE_BOOKMARK))
    }

    @Test
    fun `rejects malformed token formats`() {
        assertNull(AnchorTokenVerifier.parseKind(""))
        assertNull(AnchorTokenVerifier.parseKind("live://anchor/room/short"))
        assertNull(AnchorTokenVerifier.parseKind("live://anchor/room/zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"))
        assertNull(AnchorTokenVerifier.parseKind("https://example.com/anchor/room/0123456789abcdef0123456789abcdef"))
        assertNull(AnchorTokenVerifier.parseKind("live://anchor/other/0123456789abcdef0123456789abcdef"))
    }

    @Test
    fun `salted sha256 verification uses unique salts and rejects tampered tokens`() {
        val token = AnchorTokenVerifier.generateToken(AnchorKind.ROOM)
        val hash1 = AnchorTokenVerifier.createSaltedHash(token)
        val hash2 = AnchorTokenVerifier.createSaltedHash(token)

        assertNotEquals(hash1.saltHex, hash2.saltHex)
        assertNotEquals(hash1.hashHex, hash2.hashHex)

        assertTrue(AnchorTokenVerifier.verifyToken(token, hash1))
        assertTrue(AnchorTokenVerifier.verifyToken("  ${token.uppercase()}  ", hash1))

        val mutatedLastChar = if (token.endsWith("a")) "b" else "a"
        val tampered = token.dropLast(1) + mutatedLastChar
        assertFalse(AnchorTokenVerifier.verifyToken(tampered, hash1))
        assertFalse(AnchorTokenVerifier.verifyToken(token, SaltedTokenHash("not-hex", hash1.hashHex)))
    }

    @Test
    fun `secret store never persists plaintext token and verifies scanned payloads`() {
        val storage = InMemoryAnchorKeyValueStorage()
        val store = AnchorSecretStore(storage)

        assertFalse(store.hasAnchorConfigured(AnchorKind.ROOM))

        val roomToken = store.provisionAnchor(AnchorKind.ROOM)
        val bibleToken = store.provisionAnchor(AnchorKind.BIBLE_BOOKMARK)

        assertTrue(store.hasAnchorConfigured(AnchorKind.ROOM))
        assertTrue(store.hasAnchorConfigured(AnchorKind.BIBLE_BOOKMARK))

        // Plaintext URI must never appear in stored values
        assertNotEquals(roomToken, storage.getString("anchor_room_hash"))
        assertNotEquals(roomToken, storage.getString("anchor_room_salt"))

        assertTrue(store.verifyScannedToken(AnchorKind.ROOM, roomToken))
        assertFalse(store.verifyScannedToken(AnchorKind.ROOM, bibleToken))
        assertFalse(store.verifyScannedToken(AnchorKind.BIBLE_BOOKMARK, roomToken))
        assertTrue(store.verifyScannedToken(AnchorKind.BIBLE_BOOKMARK, bibleToken))

        assertEquals(AnchorKind.ROOM, store.verifyAnyAnchor(roomToken))
        assertEquals(AnchorKind.BIBLE_BOOKMARK, store.verifyAnyAnchor(bibleToken))
        assertNull(store.verifyAnyAnchor(AnchorTokenVerifier.generateToken(AnchorKind.ROOM)))

        store.clearAnchor(AnchorKind.ROOM)
        assertFalse(store.hasAnchorConfigured(AnchorKind.ROOM))
        assertFalse(store.verifyScannedToken(AnchorKind.ROOM, roomToken))
    }

    @Test
    fun `parses and verifies uppercase anchor token prefixes case-insensitively`() {
        val storage = InMemoryAnchorKeyValueStorage()
        val store = AnchorSecretStore(storage)
        val roomToken = store.provisionAnchor(AnchorKind.ROOM)
        val bibleToken = store.provisionAnchor(AnchorKind.BIBLE_BOOKMARK)

        val upperRoom = "  ${roomToken.uppercase()}  "
        val upperBible = bibleToken.uppercase()

        assertTrue(upperRoom.trim().startsWith("LIVE://ANCHOR/ROOM/"))
        assertEquals(AnchorKind.ROOM, AnchorTokenVerifier.parseKind(upperRoom))
        assertEquals(AnchorKind.BIBLE_BOOKMARK, AnchorTokenVerifier.parseKind(upperBible))
        assertTrue(AnchorTokenVerifier.isValidTokenFormat(upperRoom, AnchorKind.ROOM))
        assertTrue(store.verifyScannedToken(AnchorKind.ROOM, upperRoom))
        assertTrue(store.verifyScannedToken(AnchorKind.BIBLE_BOOKMARK, upperBible))
        assertEquals(AnchorKind.ROOM, store.verifyAnyAnchor(upperRoom))
    }
}
