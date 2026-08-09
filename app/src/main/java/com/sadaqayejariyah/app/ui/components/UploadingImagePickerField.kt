package com.sadaqayejariyah.app.ui.components

import android.net.Uri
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.actionErrorMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Like [ImagePickerField], but for images that need to be visible to every user's device, not
 * just the picking device (e.g. an alert popup image) — [ImagePickerField] only ever produces a
 * local `file://` path, which is fine for avatars/banners today but useless here.
 *
 * Reuses [ImagePickerField]'s pick-and-compress pipeline ([processAndSavePickedImage]) so the
 * same downsample/JPEG-recompress behavior applies, then hands the resulting local file to
 * [onUpload] (expected to `POST /api/admin/uploads/image` — see AlertRepository.uploadImage) and,
 * on success, reports the server's absolute URL via [onImageUploaded]. [onUpload] is injected
 * rather than hardcoded to a repository so this component stays reusable for any future
 * upload-backed image field, not just alerts.
 */
@Composable
fun UploadingImagePickerField(
    imageUrl: String?,
    onImageUploaded: (String) -> Unit,
    onUpload: suspend (File) -> ApiResult<String>,
    label: String,
    modifier: Modifier = Modifier,
    uploadLabel: String = "Upload Image",
    uploadingLabel: String = "Uploading...",
    aspectRatio: Float = 16f / 9f,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isUploading by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploading = true
            uploadError = null
            val localPath = withContext(Dispatchers.IO) { processAndSavePickedImage(context, uri) }
            if (localPath == null) {
                isUploading = false
                Toast.makeText(context, "Couldn't use that image. Please pick a smaller photo (under 15MB).", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val localFile = Uri.parse(localPath).path?.let { File(it) }
            val result = if (localFile != null) onUpload(localFile) else ApiResult.UnknownError(null)
            when (result) {
                is ApiResult.Success -> onImageUploaded(result.data)
                else -> uploadError = result.actionErrorMessage()
            }
            isUploading = false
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
                .clickable(enabled = !isUploading) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.mosque_skyline),
                    error = painterResource(R.drawable.mosque_skyline),
                )
                if (!isUploading) {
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
                }
            } else if (!isUploading) {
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
            if (isUploading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(uploadingLabel, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (uploadError != null) {
            Spacer(Modifier.height(4.dp))
            Text(uploadError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
