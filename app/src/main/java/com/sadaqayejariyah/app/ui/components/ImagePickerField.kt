package com.sadaqayejariyah.app.ui.components

import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sadaqayejariyah.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

// Guard against decoding huge camera originals into memory (checked before any decoding happens).
private const val MAX_INPUT_FILE_BYTES = 15L * 1024 * 1024
private const val TARGET_LONG_EDGE_PX = 1600
private const val JPEG_QUALITY = 85

/**
 * A tappable image box that opens the system photo picker. Always re-openable — tapping an
 * already-set image lets the admin replace it, there's no separate "remove then re-add" step.
 *
 * Picked images are decoded, downsampled, re-compressed as JPEG, and copied into app-private
 * storage (`filesDir/images/`) before [onImagePicked] is called with the resulting `file://`
 * path. We never persist the raw picker `content://` URI: the picker's read grant is not
 * guaranteed to survive a reboot or memory pressure, so a stored `content://` URI can silently
 * stop resolving later and leave the image blank.
 */
@Composable
fun ImagePickerField(
    imageUri: String?,
    onImagePicked: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    uploadLabel: String = "Upload Image",
    aspectRatio: Float = 16f / 9f,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) { processAndSavePickedImage(context, uri) }
            if (savedPath != null) {
                onImagePicked(savedPath)
            } else {
                Toast.makeText(context, "Couldn't use that image. Please pick a smaller photo (under 15MB).", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center,
        ) {
            if (imageUri != null) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.mosque_skyline),
                    error = painterResource(R.drawable.mosque_skyline),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(8.dp),
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = uploadLabel, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            } else {
                Image(
                    painter = painterResource(R.drawable.mosque_skyline),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    contentScale = ContentScale.Fit,
                    alpha = 0.6f,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(10.dp),
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(uploadLabel, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * Reads [uri] from the content resolver, downsamples it to roughly [TARGET_LONG_EDGE_PX] on the
 * long edge, re-encodes as JPEG, and writes it into app-private storage. Returns the resulting
 * `file://` path, or null if the source was too large / unreadable / undecodable.
 */
internal fun processAndSavePickedImage(context: Context, uri: Uri): String? {
    return try {
        val sizeBytes = queryFileSize(context, uri)
        if (sizeBytes > MAX_INPUT_FILE_BYTES) return null

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOptions)
        } ?: return null
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, TARGET_LONG_EDGE_PX)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOptions)
        } ?: return null

        val finalBitmap = downscaleToLongEdge(decoded, TARGET_LONG_EDGE_PX)

        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        val outFile = File(imagesDir, "img_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        if (finalBitmap !== decoded) decoded.recycle()
        finalBitmap.recycle()

        Uri.fromFile(outFile).toString()
    } catch (e: Exception) {
        null
    }
}

/** Best-effort file size lookup via [OpenableColumns.SIZE]; returns -1 if unknown (never blocks in that case). */
private fun queryFileSize(context: Context, uri: Uri): Long {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
        val sizeIndex = cursor?.getColumnIndex(OpenableColumns.SIZE) ?: -1
        if (cursor != null && sizeIndex >= 0 && cursor.moveToFirst()) cursor.getLong(sizeIndex) else -1L
    } catch (e: Exception) {
        -1L
    } finally {
        cursor?.close()
    }
}

/** Standard power-of-two downsample so the long edge lands close to (but usually still >=) [targetLongEdge]. */
private fun calculateInSampleSize(width: Int, height: Int, targetLongEdge: Int): Int {
    var inSampleSize = 1
    if (width > targetLongEdge || height > targetLongEdge) {
        val halfWidth = width / 2
        val halfHeight = height / 2
        while (halfWidth / inSampleSize >= targetLongEdge && halfHeight / inSampleSize >= targetLongEdge) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

/** Precisely scales down to [targetLongEdge] on the long edge (the sampled decode only gets us close). */
private fun downscaleToLongEdge(bitmap: Bitmap, targetLongEdge: Int): Bitmap {
    val longEdge = maxOf(bitmap.width, bitmap.height)
    if (longEdge <= targetLongEdge) return bitmap
    val scale = targetLongEdge.toFloat() / longEdge
    val newWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
    val newHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
}
