package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UserProfile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.ComposeView

fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    if (content.isBlank()) return null
    return try {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun RealQrCodeImage(
    content: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(content) { generateQrBitmap(content, 512) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .padding(4.dp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

fun compressImageUriToBase64(context: Context, uri: android.net.Uri, maxDim: Int = 960, maxBytes: Int = 420_000): Result<Pair<String, Float>> {
    return try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return Result.failure(IllegalArgumentException("Unable to read selected image."))
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return Result.failure(IllegalArgumentException("Please select a valid JPG or PNG image."))
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample
        }) ?: return Result.failure(IllegalArgumentException("Could not decode image."))
        val aspect = decoded.width.toFloat() / decoded.height.toFloat()
        val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded
        var quality = 78
        var out: ByteArray
        do {
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            out = stream.toByteArray()
            quality -= 10
        } while (out.size > maxBytes && quality >= 30)
        if (out.size > maxBytes) {
            return Result.failure(IllegalArgumentException("Image is too large even after compression. Choose a smaller photo."))
        }
        Result.success(Base64.encodeToString(out, Base64.NO_WRAP) to aspect)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun decodeBase64ToBitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        // Accept both raw Base64 and legacy data-URI values from profile/group photos.
        val trimmed = base64.trim()
        val payload = if (trimmed.startsWith("data:", ignoreCase = true) && trimmed.contains(",")) {
            trimmed.substringAfter(",")
        } else {
            trimmed
        }
        val normalized = payload.filterNot { it.isWhitespace() }
        val raw = Base64.decode(normalized, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(
            raw, 0, raw.size,
            BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = true
            }
        )
    } catch (_: Exception) {
        null
    }
}


/**
 * Saves both sides by rendering the same Compose component used on the Profile screen.
 * This prevents the Gallery export from drifting away from the on-screen card design.
 */
suspend fun saveTwoSidedMembershipCardPng(context: Context, profile: UserProfile, darkTheme: Boolean): Result<String> {
    return try {
        val (front, back) = withContext(Dispatchers.Main.immediate) {
            var currentContext: android.content.Context? = context
            while (currentContext != null && currentContext !is android.app.Activity) {
                currentContext = (currentContext as? android.content.ContextWrapper)?.baseContext
            }
            val activity = currentContext as? android.app.Activity
                ?: throw IllegalStateException("Unable to render card from the current screen.")

            val host = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
                ?: throw IllegalStateException("Unable to prepare card export.")
            val density = activity.resources.displayMetrics.density
            val cardWidth = (420f * density).toInt().coerceAtLeast(1)
            val cardHeight = (cardWidth / 1.586f).toInt().coerceAtLeast(1)
            val margin = (18f * density).toInt()
            val viewWidth = cardWidth + margin * 2
            val viewHeight = cardHeight + margin * 2

            val composeView = ComposeView(activity).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                // Force software-compatible drawing for Gallery export; hardware bitmaps
                // cannot be drawn into the software Canvas used by this PNG renderer.
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                clipChildren = false
                clipToPadding = false
            }
            host.addView(composeView, android.view.ViewGroup.LayoutParams(viewWidth, viewHeight))
            composeView.translationX = -viewWidth.toFloat()

            suspend fun captureFace(flipped: Boolean): Bitmap {
                composeView.setContent {
                    com.example.ui.theme.EmpyrOneTheme(darkTheme = darkTheme) {
                        DigitalMembershipCard(
                            profile = profile,
                            flipped = flipped,
                            onFlip = {},
                            modifier = Modifier.padding(18.dp).fillMaxSize()
                        )
                    }
                }
                // Compose must finish its first composition before the view is measured.
                delay(120L)
                composeView.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(viewWidth, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(viewHeight, android.view.View.MeasureSpec.EXACTLY)
                )
                composeView.layout(0, 0, viewWidth, viewHeight)
                // The card uses a real animated 3D flip; wait for the back to face forward.
                delay(if (flipped) 750L else 120L)
                val frame = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888)
                try {
                    composeView.draw(AndroidCanvas(frame))
                    return Bitmap.createBitmap(frame, margin, margin, cardWidth, cardHeight)
                } finally {
                    frame.recycle()
                }
            }

            try {
                val frontBitmap = captureFace(flipped = false)
                val backBitmap = captureFace(flipped = true)
                frontBitmap to backBitmap
            } catch (error: Exception) {
                host.removeView(composeView)
                composeView.disposeComposition()
                throw error
            } finally {
                if (composeView.parent != null) host.removeView(composeView)
                composeView.disposeComposition()
            }
        }

        withContext(Dispatchers.IO) {
            val gap = (24f * context.resources.displayMetrics.density).toInt()
            val output = Bitmap.createBitmap(
                maxOf(front.width, back.width),
                front.height + gap + back.height,
                Bitmap.Config.ARGB_8888
            )
            try {
                val canvas = AndroidCanvas(output)
                canvas.drawColor(android.graphics.Color.parseColor("#080808"))
                canvas.drawBitmap(front, 0f, 0f, null)
                canvas.drawBitmap(back, 0f, (front.height + gap).toFloat(), null)

                val filename = "EMPYR_CONNECT_Card_${profile.memberId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/EMPYR CONNECT")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to save card image.")
                try {
                    resolver.openOutputStream(uri)?.use { stream ->
                        if (!output.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                            throw IllegalStateException("Unable to encode card image.")
                        }
                    } ?: throw IllegalStateException("Unable to open Gallery destination.")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                        resolver.update(uri, ready, null, null)
                    }
                } catch (error: Exception) {
                    resolver.delete(uri, null, null)
                    throw error
                }
                Result.success(filename)
            } finally {
                front.recycle()
                back.recycle()
                output.recycle()
            }
        }
    } catch (error: Exception) {
        Result.failure(error)
    }
}
