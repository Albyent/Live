package app.live.sanctuary.anchor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.live.sanctuary.domain.AnchorKind
import app.live.sanctuary.ui.components.LivePrimaryButton
import app.live.sanctuary.ui.components.LiveSecondaryButton
import app.live.sanctuary.ui.theme.DarkLiveColors
import app.live.sanctuary.ui.theme.LightLiveColors
import app.live.sanctuary.ui.theme.LiveRadii
import app.live.sanctuary.ui.theme.LiveSpacing
import app.live.sanctuary.ui.theme.LiveThemeTokens
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Offline Jetpack Compose CameraX + ZXing [MultiFormatReader] bottom sheet for scanning
 * Room Anchor or Physical Bible Bookmark QR codes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerSheet(
    expectedKind: AnchorKind? = null,
    title: String = "Scan Sanctuary Anchor",
    subtitle: String = "Point your camera at your printed Sanctuary Card or Bible Bookmark.",
    onQrScanned: (rawValue: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LiveThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusMessage = "Camera access is needed only while scanning your printed QR card."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = LiveRadii.card, topEnd = LiveRadii.card)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LiveSpacing.screenHorizontal)
                .padding(bottom = LiveSpacing.sectionGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close scanner",
                        tint = colors.mutedInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(LiveSpacing.compactGap))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(LiveSpacing.sectionGap))

            if (hasCameraPermission) {
                OfflineQrCameraPreview(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(LiveRadii.card)),
                    onDecoded = { raw ->
                        val parsed = QrCodeGenerator.parseAnchorPayload(raw)
                        if (parsed == null || (expectedKind != null && parsed.kind != expectedKind)) {
                            val expectedLabel = when (expectedKind) {
                                AnchorKind.BIBLE_BOOKMARK -> "Bible Bookmark"
                                AnchorKind.ROOM -> "Room Anchor"
                                null -> "Sanctuary Anchor"
                            }
                            statusMessage = if (parsed == null) {
                                "That QR code isn't a Live $expectedLabel."
                            } else {
                                "That card is a different anchor. Please scan your $expectedLabel."
                            }
                            false
                        } else {
                            statusMessage = null
                            onQrScanned(raw)
                            true
                        }
                    },
                    onCameraError = { message ->
                        statusMessage = message
                    }
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LiveRadii.card)),
                    shape = RoundedCornerShape(LiveRadii.card),
                    color = colors.well,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(LiveSpacing.sectionGap),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = colors.sage,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(LiveSpacing.itemGap))
                        Text(
                            text = "Offline QR Camera Access",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(LiveSpacing.compactGap))
                        Text(
                            text = "Live scans QR codes 100% locally on your device. Camera frames are never saved or shared.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedInk,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(LiveSpacing.cardPadding))
                        LivePrimaryButton(
                            text = "Allow Camera",
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                        )
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(LiveSpacing.cardGap))
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.terracotta,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(LiveSpacing.sectionGap))

            LiveSecondaryButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OfflineQrCameraPreview(
    modifier: Modifier = Modifier,
    onDecoded: (String) -> Boolean,
    onCameraError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val hasCompleted = remember { AtomicBoolean(false) }

    val reader = remember {
        MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true
                )
            )
        }
    }

    var boundCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { boundCameraProvider?.unbindAll() }
            analysisExecutor.shutdown()
        }
    }

    Box(
        modifier = modifier.background(DarkLiveColors.canvas),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                val previewView = PreviewView(viewContext).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val providerFuture = ProcessCameraProvider.getInstance(viewContext)
                providerFuture.addListener(
                    {
                        try {
                            val cameraProvider = providerFuture.get()
                            boundCameraProvider = cameraProvider

                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }

                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { analysis ->
                                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                        analyzeQrFrame(
                                            imageProxy = imageProxy,
                                            reader = reader,
                                            hasCompleted = hasCompleted,
                                            mainHandler = mainHandler,
                                            onDecoded = onDecoded
                                        )
                                    }
                                }

                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageAnalysis
                            )
                        } catch (_: Throwable) {
                            mainHandler.post {
                                onCameraError("Could not start the back camera on this device.")
                            }
                        }
                    },
                    ContextCompat.getMainExecutor(viewContext)
                )

                previewView
            }
        )

        // Subtle calm viewfinder frame
        Box(
            modifier = Modifier
                .size(220.dp)
                .border(
                    width = 2.5.dp,
                    color = LightLiveColors.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(LiveRadii.well)
                )
        )
    }
}

private fun analyzeQrFrame(
    imageProxy: ImageProxy,
    reader: MultiFormatReader,
    hasCompleted: AtomicBoolean,
    mainHandler: Handler,
    onDecoded: (String) -> Boolean
) {
    try {
        if (hasCompleted.get()) return
        val yPlane = imageProxy.planes.firstOrNull() ?: return
        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0) return

        val yBytes = extractTightYPlane(
            buffer = yPlane.buffer,
            width = width,
            height = height,
            rowStride = yPlane.rowStride,
            pixelStride = yPlane.pixelStride
        )

        val source = PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )

        val resultText = decodeSafely(reader, source)
            ?: decodeSafely(reader, source.invert())

        if (!resultText.isNullOrBlank() && hasCompleted.compareAndSet(false, true)) {
            mainHandler.post {
                val accepted = onDecoded(resultText)
                if (!accepted) {
                    // Hold scan lock briefly so invalid/wrong-anchor QR feedback stays readable.
                    mainHandler.postDelayed(
                        { hasCompleted.set(false) },
                        INVALID_SCAN_RESET_DELAY_MS
                    )
                }
            }
        }
    } catch (_: Throwable) {
        // Ignore transient frame decoding issues.
    } finally {
        reader.reset()
        imageProxy.close()
    }
}

private fun decodeSafely(
    reader: MultiFormatReader,
    source: com.google.zxing.LuminanceSource
): String? {
    return try {
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap).text
    } catch (_: NotFoundException) {
        null
    } catch (_: Throwable) {
        null
    } finally {
        reader.reset()
    }
}

/**
 * Copies the Y luminance plane into a tightly packed [width] × [height] array,
 * safely handling MediaTek/Infinix ISP row-stride padding.
 */
private fun extractTightYPlane(
    buffer: java.nio.ByteBuffer,
    width: Int,
    height: Int,
    rowStride: Int,
    pixelStride: Int
): ByteArray {
    val dup = buffer.duplicate()
    dup.rewind()
    val output = ByteArray(width * height)

    if (pixelStride == 1 && rowStride == width && dup.remaining() >= output.size) {
        dup.get(output)
        return output
    }

    val limit = dup.limit()
    var outOffset = 0
    for (row in 0 until height) {
        val rowStart = row * rowStride
        if (rowStart >= limit) break
        if (pixelStride == 1) {
            val copyLen = minOf(width, limit - rowStart)
            dup.position(rowStart)
            dup.get(output, outOffset, copyLen)
        } else {
            for (col in 0 until width) {
                val srcIdx = rowStart + col * pixelStride
                if (srcIdx < limit) {
                    output[outOffset + col] = dup.get(srcIdx)
                }
            }
        }
        outOffset += width
    }
    return output
}

private const val INVALID_SCAN_RESET_DELAY_MS = 1_200L
