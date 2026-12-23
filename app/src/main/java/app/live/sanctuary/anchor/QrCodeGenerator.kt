package app.live.sanctuary.anchor

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import app.live.sanctuary.domain.AnchorKind
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

/**
 * Parsed representation of a Live physical anchor URI (`live://anchor/room/<token>`
 * or `live://anchor/bible/<token>`).
 */
data class ParsedAnchor(
    val kind: AnchorKind,
    val token: String
)

/**
 * Generates high-contrast, printable **Sanctuary Card** PNG bitmaps (1080×1440 warm linen)
 * completely offline using ZXing [QRCodeWriter], saves them to `cacheDir/anchors/`, and
 * exposes a shareable [FileProvider] [Uri].
 */
object QrCodeGenerator {

    const val SCHEME_PREFIX = "live://anchor/"
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1440
    private const val QR_SIZE_PX = 620

    private const val COLOR_WARM_LINEN = 0xFFF6F2EA.toInt()
    private const val COLOR_BORDER = 0xFFDDD4C6.toInt()
    private const val COLOR_SAGE_OLIVE = 0xFF4A6B53.toInt()
    private const val COLOR_CHARCOAL = 0xFF1F1D1A.toInt()
    private const val COLOR_MUTED_SEPIA = 0xFF6B6359.toInt()
    private const val COLOR_QR_INK = 0xFF111111.toInt()

    fun buildAnchorPayload(kind: AnchorKind, token: String): String {
        val cleaned = token.trim()
        if (cleaned.startsWith(SCHEME_PREFIX, ignoreCase = true)) {
            return cleaned
        }
        val segment = when (kind) {
            AnchorKind.ROOM -> "room"
            AnchorKind.BIBLE_BOOKMARK -> "bible"
        }
        return "$SCHEME_PREFIX$segment/$cleaned"
    }

    fun parseAnchorPayload(raw: String?): ParsedAnchor? {
        val cleaned = raw?.trim().orEmpty()
        if (!cleaned.startsWith(SCHEME_PREFIX, ignoreCase = true)) return null
        val remainder = cleaned.substring(SCHEME_PREFIX.length)
        val slash = remainder.indexOf('/')
        if (slash <= 0 || slash + 1 >= remainder.length) return null

        val kindSegment = remainder.substring(0, slash).lowercase()
        val token = remainder.substring(slash + 1).trim()
        if (token.isEmpty()) return null

        val kind = when (kindSegment) {
            "room" -> AnchorKind.ROOM
            "bible" -> AnchorKind.BIBLE_BOOKMARK
            else -> return null
        }
        return ParsedAnchor(kind = kind, token = token)
    }

    /**
     * Generates a pure black-on-white QR code [Bitmap] for [payload].
     */
    fun generateQrBitmap(payload: String, sizePx: Int = QR_SIZE_PX): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 2
        )
        val matrix = QRCodeWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val rowOffset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[rowOffset + x] = if (matrix.get(x, y)) COLOR_QR_INK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    /**
     * Generates a 1080×1440 warm-linen printable Sanctuary Card containing the card title,
     * high-contrast QR matrix, placement instruction, and quiet Scripture verse.
     */
    fun generateSanctuaryCardBitmap(
        kind: AnchorKind,
        token: String,
        title: String? = null,
        placementInstruction: String? = null,
        scriptureVerse: String? = null,
        scriptureReference: String? = null
    ): Bitmap {
        val resolvedTitle = title ?: when (kind) {
            AnchorKind.ROOM -> "Room Anchor"
            AnchorKind.BIBLE_BOOKMARK -> "Bible Bookmark"
        }
        val resolvedPlacement = placementInstruction ?: when (kind) {
            AnchorKind.ROOM ->
                "Place this card outside your bedroom or across the room. Walk over and scan it only when you choose a mindful override."
            AnchorKind.BIBLE_BOOKMARK ->
                "Keep this card tucked inside your physical Bible. Scan it after your morning reading to unlock your day."
        }
        val resolvedVerse = scriptureVerse ?: when (kind) {
            AnchorKind.ROOM -> "“Be still, and know that I am God.”"
            AnchorKind.BIBLE_BOOKMARK -> "“Your word is a lamp to my feet and a light to my path.”"
        }
        val resolvedReference = scriptureReference ?: when (kind) {
            AnchorKind.ROOM -> "Psalm 46:10"
            AnchorKind.BIBLE_BOOKMARK -> "Psalm 119:105"
        }

        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Warm linen background
        canvas.drawColor(COLOR_WARM_LINEN)

        // 2. Subtle outer print frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = COLOR_BORDER
        }
        canvas.drawRoundRect(
            RectF(44f, 44f, CARD_WIDTH - 44f, CARD_HEIGHT - 44f),
            36f,
            36f,
            framePaint
        )

        // 3. Eyebrow header
        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SAGE_OLIVE
            textSize = 26f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("LIVE  ·  SANCTUARY ANCHOR", CARD_WIDTH / 2f, 132f, eyebrowPaint)

        // 4. Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CHARCOAL
            textSize = 64f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(resolvedTitle, CARD_WIDTH / 2f, 218f, titlePaint)

        // 5. Pure white elevated QR container for maximal scan contrast
        val qrBoxPadding = 36f
        val qrBoxSize = QR_SIZE_PX + qrBoxPadding * 2f
        val qrBoxLeft = (CARD_WIDTH - qrBoxSize) / 2f
        val qrBoxTop = 276f
        val qrBoxRect = RectF(qrBoxLeft, qrBoxTop, qrBoxLeft + qrBoxSize, qrBoxTop + qrBoxSize)

        val qrBoxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        canvas.drawRoundRect(qrBoxRect, 28f, 28f, qrBoxFill)
        canvas.drawRoundRect(qrBoxRect, 28f, 28f, framePaint)

        val payload = buildAnchorPayload(kind, token)
        val qrBitmap = generateQrBitmap(payload, QR_SIZE_PX)
        canvas.drawBitmap(qrBitmap, qrBoxLeft + qrBoxPadding, qrBoxTop + qrBoxPadding, null)
        qrBitmap.recycle()

        // 6. Placement instruction (wrapped cleanly)
        val instructionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CHARCOAL
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val textWidth = CARD_WIDTH - 192
        val instructionLayout = StaticLayout.Builder
            .obtain(resolvedPlacement, 0, resolvedPlacement.length, instructionPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.0f)
            .build()

        canvas.save()
        canvas.translate(96f, qrBoxRect.bottom + 56f)
        instructionLayout.draw(canvas)
        canvas.restore()

        // 7. Soft sage divider
        val dividerY = qrBoxRect.bottom + 56f + instructionLayout.height + 44f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 3f
        }
        canvas.drawLine(CARD_WIDTH * 0.34f, dividerY, CARD_WIDTH * 0.66f, dividerY, dividerPaint)

        // 8. Quiet Scripture verse & reference
        val versePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED_SEPIA
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val verseLayout = StaticLayout.Builder
            .obtain(resolvedVerse, 0, resolvedVerse.length, versePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f, 1.0f)
            .build()

        val verseTop = dividerY + 34f
        canvas.save()
        canvas.translate(96f, verseTop)
        verseLayout.draw(canvas)
        canvas.restore()

        val refPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SAGE_OLIVE
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            resolvedReference,
            CARD_WIDTH / 2f,
            verseTop + verseLayout.height + 42f,
            refPaint
        )

        return bitmap
    }

    /**
     * Generates and writes the printable Sanctuary Card PNG into `context.cacheDir/anchors/`
     * and returns a [FileProvider] [Uri] ready for Android printing or sharing.
     */
    fun saveSanctuaryCardToCache(
        context: Context,
        kind: AnchorKind,
        token: String,
        title: String? = null,
        placementInstruction: String? = null,
        scriptureVerse: String? = null,
        scriptureReference: String? = null
    ): Uri {
        val anchorsDir = File(context.cacheDir, "anchors").apply { mkdirs() }
        val fileName = "live_sanctuary_${kind.name.lowercase()}.png"
        val outFile = File(anchorsDir, fileName)

        val bitmap = generateSanctuaryCardBitmap(
            kind = kind,
            token = token,
            title = title,
            placementInstruction = placementInstruction,
            scriptureVerse = scriptureVerse,
            scriptureReference = scriptureReference
        )
        try {
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                stream.flush()
            }
        } finally {
            bitmap.recycle()
        }

        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, outFile)
    }

    fun buildShareCardIntent(context: Context, cardUri: Uri, chooserTitle: String = "Print or Share Sanctuary Card"): Intent {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, cardUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
