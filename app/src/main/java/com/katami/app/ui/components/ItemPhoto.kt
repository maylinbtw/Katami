package com.katami.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.katami.app.R
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ItemPhoto(uri: String?, modifier: Modifier = Modifier, thumbnail: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val target = if (thumbnail) 256 else 1440
    val preview by key(uri, target) {
        produceState<PhotoPreview>(if (uri == null) PhotoPreview.Empty else PhotoPreview.Loading) {
            if (uri != null) {
                val bitmap = withContext(Dispatchers.IO) { decodePhoto(uri, target) }
                value = if (bitmap == null) PhotoPreview.Unavailable else PhotoPreview.Ready(bitmap)
            }
        }
    }
    val bitmap = (preview as? PhotoPreview.Ready)?.bitmap
    val opacity by animateFloatAsState(
        targetValue = if (bitmap == null) 0f else 1f,
        animationSpec = tween(220),
        label = "photo"
    )
    Box(
        modifier.background(colors.surface).border(1.dp, colors.outline),
        contentAlignment = Alignment.Center
    ) {
        val photo = bitmap
        if (photo != null) {
            Image(
                bitmap = photo.asImageBitmap(),
                contentDescription = if (thumbnail) null else stringResource(R.string.photo_description),
                modifier = Modifier.fillMaxSize(),
                contentScale = if (thumbnail) ContentScale.Crop else ContentScale.Fit,
                alpha = opacity
            )
            if (thumbnail) {
                Canvas(Modifier.fillMaxSize()) {
                    val spacing = 3.dp.toPx()
                    for (row in 0 until (size.height / spacing).toInt()) {
                        for (column in 0 until (size.width / spacing).toInt()) {
                            val x = (column + if (row % 2 == 0) 0f else 0.5f) * spacing
                            drawCircle(
                                colors.background.copy(alpha = 0.32f),
                                radius = 0.65.dp.toPx(),
                                center = Offset(x, row * spacing)
                            )
                        }
                    }
                }
            }
        } else {
            if (!thumbnail) {
                Text(
                    stringResource(
                        when (preview) {
                            PhotoPreview.Loading -> R.string.loading_photo
                            PhotoPreview.Unavailable -> R.string.photo_unavailable
                            else -> R.string.photo_placeholder
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
            }
            Canvas(Modifier.fillMaxSize()) {
                val inset = 6.dp.toPx()
                val length = 8.dp.toPx()
                for (left in listOf(true, false)) {
                    for (top in listOf(true, false)) {
                        val x = if (left) inset else size.width - inset
                        val y = if (top) inset else size.height - inset
                        val start = Offset(x, y)
                        drawLine(colors.secondary, start, Offset(x + if (left) length else -length, y))
                        drawLine(colors.secondary, start, Offset(x, y + if (top) length else -length))
                    }
                }
            }
        }
    }
}

private sealed interface PhotoPreview {
    data object Empty : PhotoPreview
    data object Loading : PhotoPreview
    data object Unavailable : PhotoPreview
    data class Ready(val bitmap: Bitmap) : PhotoPreview
}

private fun decodePhoto(uri: String, target: Int): Bitmap? {
    val path = Uri.parse(uri).path ?: return null
    val file = File(path)
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                decoder.setTargetSampleSize(((longest - 1) / target + 1).coerceAtLeast(1))
            }
        } else {
            decodeLegacyPhoto(file, target)
        }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun decodeLegacyPhoto(file: File, target: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > target) sampleSize *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val photo = BitmapFactory.decodeFile(file.path, options) ?: return null
    val orientation = try {
        ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } catch (_: IOException) {
        return photo
    }
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                setRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                setRotate(-90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
        }
    }
    return if (matrix.isIdentity) photo
    else Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, matrix, true)
}
