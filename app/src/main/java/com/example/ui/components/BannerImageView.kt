package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.util.QrAndGeoUtils

@Composable
fun BannerImageView(
    imageUrl: String?,
    @DrawableRes fallbackResId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopCenter
) {
    val safeUrl = remember(imageUrl) { QrAndGeoUtils.safeLogoUrl(imageUrl) }
    val decodedBitmap = remember(safeUrl) {
        if (safeUrl.startsWith("data:image/")) QrAndGeoUtils.decodeLogoBitmap(safeUrl) else null
    }

    when {
        decodedBitmap != null -> {
            Image(
                bitmap = decodedBitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                alignment = alignment,
                modifier = modifier
            )
        }
        safeUrl.startsWith("https://") -> {
            AsyncImage(
                model = safeUrl,
                contentDescription = contentDescription,
                placeholder = painterResource(fallbackResId),
                error = painterResource(fallbackResId),
                contentScale = ContentScale.Crop,
                alignment = alignment,
                modifier = modifier
            )
        }
        else -> {
            Image(
                painter = painterResource(fallbackResId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                alignment = alignment,
                modifier = modifier
            )
        }
    }
}
