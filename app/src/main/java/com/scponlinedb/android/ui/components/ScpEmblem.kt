package com.scponlinedb.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.R
import com.scponlinedb.android.ui.theme.LocalScpPalette

/**
 * Renders the canonical SCP Foundation emblem cropped from the user-supplied artwork
 * (CC BY-SA 3.0 derivative), dynamically tinted for Light and Dark terminal themes.
 */
@Composable
fun ScpEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    inkColor: Color = LocalScpPalette.current.inkPrimary
) {
    Image(
        painter = painterResource(id = R.drawable.ic_scp_emblem),
        contentDescription = "SCP Foundation Emblem",
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(inkColor),
        modifier = modifier.size(size)
    )
}
