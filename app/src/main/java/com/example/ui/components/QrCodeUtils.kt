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
        BitmapFactory.decodeByteArray(raw, 0, raw.size)
    } catch (_: Exception) {
        null
    }
}

/**
 * Renders BOTH the front (with original golden EMPYR emblem, no profile picture) and back
 * (preserving VERIFIED CREDENTIAL icon + exact text, plus real scannable QR code)
 * of the EMPYR CONNECT Digital Membership Card into a single high-resolution PNG and saves it via MediaStore.
 */
fun saveTwoSidedMembershipCardPng(context: Context, profile: UserProfile): Result<String> {
    return try {
        val w = 1080
        val cardH = 680
        val gap = 48
        val pad = 48
        val totalH = pad * 2 + cardH * 2 + gap
        val bmp = Bitmap.createBitmap(w, totalH, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#080808"))

        val gold = android.graphics.Color.parseColor("#E6C875")
        val goldDark = android.graphics.Color.parseColor("#C69A2B")
        val silver = android.graphics.Color.parseColor("#C5C5C5")
        val white = android.graphics.Color.WHITE
        val cardBg = android.graphics.Color.parseColor("#141414")

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = goldDark
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            textSize = 40f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = silver
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // FRONT CARD (golden EMPYR emblem, no QR code, no profile picture)
        val frontRect = RectF(pad.toFloat(), pad.toFloat(), (w - pad).toFloat(), (pad + cardH).toFloat())
        c.drawRoundRect(frontRect, 34f, 34f, fillPaint)
        c.drawRoundRect(frontRect, 34f, 34f, borderPaint)
        c.drawText("EMPYR INTERNATIONAL", frontRect.left + 44f, frontRect.top + 86f, titlePaint)
        c.drawText("OFFICIAL DIGITAL MEMBERSHIP CARD", frontRect.left + 44f, frontRect.top + 124f, labelPaint)

        val screenName = profile.publicScreenName
        c.drawText("EMPYR SCREEN NAME", frontRect.left + 44f, frontRect.top + 260f, labelPaint)
        c.drawText(screenName.take(26), frontRect.left + 44f, frontRect.top + 308f, valuePaint)

        c.drawText("MEMBER ID", frontRect.left + 44f, frontRect.top + 390f, labelPaint)
        c.drawText(profile.memberId, frontRect.left + 44f, frontRect.top + 436f, Paint(valuePaint).apply { color = gold })

        c.drawText("AFFILIATION", frontRect.left + 44f, frontRect.top + 516f, labelPaint)
        c.drawText("EMPYR INTERNATIONAL", frontRect.left + 44f, frontRect.top + 560f, Paint(valuePaint).apply { textSize = 30f })

        c.drawText("STATUS: ${profile.membershipStatus}", frontRect.left + 44f, frontRect.bottom - 42f, Paint(labelPaint).apply { color = gold })

        val emblemBmp = BitmapFactory.decodeResource(context.resources, R.drawable.ic_empyr_original)
        if (emblemBmp != null) {
            val radius = 136f
            val ex = frontRect.right - 190f
            val ey = frontRect.top + 360f
            val dst = RectF(ex - radius, ey - radius, ex + radius, ey + radius)
            val matrix = Matrix().apply {
                val scale = maxOf(dst.width() / emblemBmp.width, dst.height() / emblemBmp.height)
                setScale(scale, scale)
                val dx = dst.left + (dst.width() - emblemBmp.width * scale) / 2f
                val dy = dst.top + (dst.height() - emblemBmp.height * scale) / 2f
                postTranslate(dx, dy)
            }
            val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(emblemBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(matrix)
                }
            }
            c.drawCircle(ex, ey, radius + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#0B0B0B") })
            c.drawCircle(ex, ey, radius, shaderPaint)
            c.drawCircle(ex, ey, radius + 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 6f
                color = gold
            })
        }

        // BACK CARD (preserving VERIFIED CREDENTIAL icon + exact text, plus real scannable QR code)
        val backTop = (pad + cardH + gap).toFloat()
        val backRect = RectF(pad.toFloat(), backTop, (w - pad).toFloat(), backTop + cardH)
        c.drawRoundRect(backRect, 34f, 34f, fillPaint)
        c.drawRoundRect(backRect, 34f, 34f, borderPaint)

        // Draw verified badge circle & checkmark icon + exact text "VERIFIED CREDENTIAL"
        val cx = backRect.left + 72f
        val cy = backRect.top + 82f
        c.drawCircle(cx, cy, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#080808")
            strokeWidth = 6f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(cx - 11f, cy + 1f, cx - 3f, cy + 9f, checkPaint)
        c.drawLine(cx - 3f, cy + 9f, cx + 13f, cy - 9f, checkPaint)
        c.drawText("VERIFIED CREDENTIAL", backRect.left + 114f, backRect.top + 94f, Paint(titlePaint).apply { textSize = 36f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
        c.drawText("EST. ${profile.joinedYear}", backRect.right - 190f, backRect.top + 92f, labelPaint)

        c.drawText("STANDING", backRect.left + 44f, backRect.top + 220f, labelPaint)
        c.drawText(profile.membershipStatus, backRect.left + 44f, backRect.top + 266f, valuePaint)

        c.drawText("POSITION", backRect.left + 44f, backRect.top + 356f, labelPaint)
        c.drawText(profile.position.ifBlank { "Member" }, backRect.left + 44f, backRect.top + 402f, Paint(valuePaint).apply { color = gold })

        c.drawText("STARSHIP", backRect.left + 44f, backRect.top + 492f, labelPaint)
        c.drawText("EMPYR INTERNATIONAL", backRect.left + 44f, backRect.top + 538f, Paint(valuePaint).apply { textSize = 30f })

        val qrPayload = "empyrconnect://verify/${profile.verificationToken?.takeIf { it.isNotBlank() } ?: profile.memberId}"
        val qrBmp = generateQrBitmap(qrPayload, 290)
        if (qrBmp != null) {
            val qrBg = RectF(backRect.right - 338f, backRect.top + 210f, backRect.right - 44f, backRect.top + 504f)
            c.drawRoundRect(qrBg, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
            c.drawRoundRect(qrBg, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = gold
            })
            c.drawBitmap(qrBmp, null, RectF(qrBg.left + 12f, qrBg.top + 12f, qrBg.right - 12f, qrBg.bottom - 12f), null)
            c.drawText("SCAN TO VERIFY", qrBg.left + 46f, qrBg.bottom + 36f, Paint(labelPaint).apply { textSize = 20f; color = gold })
        }

        c.drawText("Powered by EMPYR INTERNATIONAL.", backRect.left + 44f, backRect.bottom - 44f, labelPaint)

        val filename = "EMPYR_CONNECT_Card_${profile.memberId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/EMPYR CONNECT")
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return Result.failure(IllegalStateException("Unable to save card image."))
        resolver.openOutputStream(uri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        Result.success(filename)
    } catch (e: Exception) {
        Result.failure(e)
    }
}suspend fun saveTwoSidedMembershipCardPng(context: Context, profile: UserProfile): Result<String> {
    return try {
        // Export the actual Compose card twice. This keeps the saved PNG tied to the
        // same DigitalMembershipCard composable shown in ProfileScreen instead of
        // maintaining a second, hand-drawn approximation.
        val bitmaps = withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
            val activity = generateSequence(context) { current ->
                (current as? android.content.ContextWrapper)?.baseContext
            }.filterIsInstance<android.app.Activity>().firstOrNull()
                ?: throw IllegalStateException("Unable to render card from the current screen.")

            val host = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
                ?: throw IllegalStateException("Unable to prepare card export.")
            val density = activity.resources.displayMetrics.density
            val cardWidthPx = (420f * density).toInt().coerceAtLeast(1)
            val cardHeightPx = (cardWidthPx / 1.586f).toInt().coerceAtLeast(1)
            val marginPx = (18f * density).toInt()
            val viewWidth = cardWidthPx + marginPx * 2
            val viewHeight = cardHeightPx + marginPx * 2

            val composeView = androidx.compose.ui.platform.ComposeView(activity).apply {
                alpha = 0f
                clipChildren = false
                clipToPadding = false
                setViewCompositionStrategy(
                    androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnDetachedFromWindow
                )
            }
            val params = android.widget.FrameLayout.LayoutParams(viewWidth, viewHeight).apply {
                leftMargin = -viewWidth
                topMargin = 0
            }

            fun captureFace(flipped: Boolean): Bitmap {
                composeView.setContent {
                    com.example.ui.theme.EmpyrOneTheme(darkTheme = true) {
                        DigitalMembershipCard(
                            profile = profile,
                            flipped = flipped,
                            onFlip = {},
                            modifier = androidx.compose.ui.Modifier
                                .padding(marginPx / density.dpToPx())
                                .fillMaxSize()
                        )
                    }
                }
                // Let the attached ComposeView create its composition before measuring it.
                kotlinx.coroutines.delay(100L)
                composeView.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(viewWidth, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(viewHeight, android.view.View.MeasureSpec.EXACTLY)
                )
                composeView.layout(0, 0, viewWidth, viewHeight)
                // Allow the card-flip animation to finish before capturing the back face.
                kotlinx.coroutines.delay(if (flipped) 700L else 120L)
                val bitmap = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888)
                composeView.draw(AndroidCanvas(bitmap))
                return Bitmap.createBitmap(bitmap, marginPx, marginPx, cardWidthPx, cardHeightPx)
            }

            host.addView(composeView, params)
            try {
                val front = captureFace(flipped = false)
                val back = captureFace(flipped = true)
                front to back
            } finally {
                host.removeView(composeView)
                composeView.disposeComposition()
            }
        }

        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val (front, back) = bitmaps
            val gap = (24f * context.resources.displayMetrics.density).toInt()
            val output = Bitmap.createBitmap(
                maxOf(front.width, back.width),
                front.height + gap + back.height,
                Bitmap.Config.ARGB_8888
            )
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
            } finally {
                front.recycle()
                back.recycle()
                output.recycle()
            }
            Result.success(filename)
        }
    } catch (error: Exception) {
        Result.failure(error)
    }
}suspend fun saveTwoSidedMembershipCardPng(context: Context, profile: UserProfile): Result<String> {
    return try {
        // Export the actual Compose card twice. This keeps the saved PNG tied to the
        // same DigitalMembershipCard composable shown in ProfileScreen instead of
        // maintaining a second, hand-drawn approximation.
        val bitmaps = withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
            val activity = generateSequence(context) { current ->
                (current as? android.content.ContextWrapper)?.baseContext
            }.filterIsInstance<android.app.Activity>().firstOrNull()
                ?: throw IllegalStateException("Unable to render card from the current screen.")

            val host = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
                ?: throw IllegalStateException("Unable to prepare card export.")
            val density = activity.resources.displayMetrics.density
            val cardWidthPx = (420f * density).toInt().coerceAtLeast(1)
            val cardHeightPx = (cardWidthPx / 1.586f).toInt().coerceAtLeast(1)
            val marginPx = (18f * density).toInt()
            val viewWidth = cardWidthPx + marginPx * 2
            val viewHeight = cardHeightPx + marginPx * 2

            val composeView = androidx.compose.ui.platform.ComposeView(activity).apply {
                alpha = 0f
                clipChildren = false
                clipToPadding = false
                setViewCompositionStrategy(
                    androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnDetachedFromWindow
                )
            }
            val params = android.widget.FrameLayout.LayoutParams(viewWidth, viewHeight).apply {
                leftMargin = -viewWidth
                topMargin = 0
            }

            fun captureFace(flipped: Boolean): Bitmap {
                composeView.setContent {
                    com.example.ui.theme.EmpyrOneTheme(darkTheme = true) {
                        DigitalMembershipCard(
                            profile = profile,
                            flipped = flipped,
                            onFlip = {},
                            modifier = androidx.compose.ui.Modifier
                                .padding(18.dp)
                                .fillMaxSize()
                        )
                    }
                }
                composeView.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(viewWidth, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(viewHeight, android.view.View.MeasureSpec.EXACTLY)
                )
                composeView.layout(0, 0, viewWidth, viewHeight)
                // Allow Compose to attach, lay out, and finish the card-flip animation
                // before taking the frame so the back is captured face-on.
                kotlinx.coroutines.runBlocking { kotlinx.coroutines.delay(if (flipped) 700L else 120L) }
                val bitmap = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888)
                composeView.draw(AndroidCanvas(bitmap))
                return Bitmap.createBitmap(bitmap, marginPx, marginPx, cardWidthPx, cardHeightPx)
            }

            host.addView(composeView, params)
            try {
                val front = captureFace(flipped = false)
                val back = captureFace(flipped = true)
                front to back
            } finally {
                host.removeView(composeView)
                composeView.disposeComposition()
            }
        }

        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val (front, back) = bitmaps
            val gap = (24f * context.resources.displayMetrics.density).toInt()
            val output = Bitmap.createBitmap(
                maxOf(front.width, back.width),
                front.height + gap + back.height,
                Bitmap.Config.ARGB_8888
            )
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
            } finally {
                front.recycle()
                back.recycle()
                output.recycle()
            }
            Result.success(filename)
        }
    } catch (error: Exception) {
        Result.failure(error)
    }
}
