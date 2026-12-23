package app.live.sanctuary.anchor

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import app.live.sanctuary.domain.AnchorKind
import java.io.IOException
import java.nio.charset.StandardCharsets

sealed interface NfcWriteResult {
    data object Success : NfcWriteResult
    data class Failure(val reason: String) : NfcWriteResult
}

/**
 * Optional offline NFC anchor helper for reading and writing Live NDEF URI records:
 * - `live://anchor/room/<token>`
 * - `live://anchor/bible/<token>`
 *
 * Gracefully no-ops on Android devices that do not include NFC hardware.
 */
object NfcAnchorHandler {

    fun isNfcAvailable(context: Context): Boolean {
        return runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false)
    }

    fun isNfcEnabled(context: Context): Boolean {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() ?: return false
        return runCatching { adapter.isEnabled }.getOrDefault(false)
    }

    fun createAnchorNdefMessage(kind: AnchorKind, token: String): NdefMessage {
        val payloadUri = QrCodeGenerator.buildAnchorPayload(kind, token)
        val uriRecord = NdefRecord.createUri(payloadUri)
        return NdefMessage(arrayOf(uriRecord))
    }

    /**
     * Extracts a [ParsedAnchor] from an NFC discovery [Intent], if present.
     */
    @Suppress("DEPRECATION")
    fun extractAnchorFromIntent(intent: Intent?): ParsedAnchor? {
        if (intent == null) return null
        val action = intent.action
        if (action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED
        ) {
            return null
        }

        val messages: List<NdefMessage> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(
                NfcAdapter.EXTRA_NDEF_MESSAGES,
                NdefMessage::class.java
            )?.toList().orEmpty()
        } else {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
                ?.mapNotNull { it as? NdefMessage }
                .orEmpty()
        }

        for (message in messages) {
            for (record in message.records) {
                val candidate = extractRecordString(record) ?: continue
                val parsed = QrCodeGenerator.parseAnchorPayload(candidate)
                if (parsed != null) return parsed
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    fun extractTagFromIntent(intent: Intent?): Tag? {
        if (intent == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
    }

    /**
     * Writes an NDEF URI record (`live://anchor/room/<token>` or `live://anchor/bible/<token>`)
     * to a tapped writable NFC tag.
     */
    fun writeAnchorToTag(tag: Tag, kind: AnchorKind, token: String): NfcWriteResult {
        val message = createAnchorNdefMessage(kind, token)
        val messageBytes = message.toByteArray()

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return try {
                ndef.connect()
                if (!ndef.isWritable) {
                    NfcWriteResult.Failure("This NFC tag is read-only.")
                } else if (ndef.maxSize < messageBytes.size) {
                    NfcWriteResult.Failure("This NFC tag does not have enough memory for the anchor.")
                } else {
                    ndef.writeNdefMessage(message)
                    NfcWriteResult.Success
                }
            } catch (e: IOException) {
                NfcWriteResult.Failure("Tag moved away too quickly. Hold it steady and try again.")
            } catch (e: FormatException) {
                NfcWriteResult.Failure("Tag format could not be written.")
            } catch (_: SecurityException) {
                NfcWriteResult.Failure("NFC write permission is unavailable.")
            } finally {
                runCatching { ndef.close() }
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            return try {
                formatable.connect()
                formatable.format(message)
                NfcWriteResult.Success
            } catch (_: IOException) {
                NfcWriteResult.Failure("Could not format NFC tag. Hold it steady and try again.")
            } catch (_: FormatException) {
                NfcWriteResult.Failure("This tag cannot be formatted as NDEF.")
            } finally {
                runCatching { formatable.close() }
            }
        }

        return NfcWriteResult.Failure("This NFC tag does not support NDEF records.")
    }

    /**
     * Enables NFC foreground dispatch for [activity]. Safely no-ops if NFC is missing or off.
     */
    fun enableForegroundDispatch(activity: Activity) {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() ?: return
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return

        val intent = Intent(activity, activity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getActivity(activity, 0, intent, flags)
        val filters = arrayOf(
            IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
            IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
            IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED)
        )

        runCatching {
            adapter.enableForegroundDispatch(activity, pendingIntent, filters, null)
        }
    }

    /**
     * Disables NFC foreground dispatch for [activity]. Safely no-ops if NFC is missing.
     */
    fun disableForegroundDispatch(activity: Activity) {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() ?: return
        runCatching {
            adapter.disableForegroundDispatch(activity)
        }
    }

    private fun extractRecordString(record: NdefRecord): String? {
        record.toUri()?.toString()?.let { return it }

        if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT)) {
            val payload = record.payload
            if (payload.isEmpty()) return null
            val isUtf16 = (payload[0].toInt() and 0x80) != 0
            val langCodeLen = payload[0].toInt() and 0x3F
            val textStart = 1 + langCodeLen
            if (textStart >= payload.size) return null
            val charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
            return String(payload, textStart, payload.size - textStart, charset)
        }

        if (record.tnf == NdefRecord.TNF_ABSOLUTE_URI && record.payload.isNotEmpty()) {
            return String(record.payload, StandardCharsets.UTF_8)
        }

        return null
    }
}
