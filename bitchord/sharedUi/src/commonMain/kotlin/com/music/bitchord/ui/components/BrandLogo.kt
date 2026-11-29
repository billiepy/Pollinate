package com.music.bitchord.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_brand_logo
import org.jetbrains.compose.resources.painterResource

@Composable
fun BrandLogo(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    Icon(
        painter = painterResource(Res.drawable.ic_brand_logo),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier,
    )
}
