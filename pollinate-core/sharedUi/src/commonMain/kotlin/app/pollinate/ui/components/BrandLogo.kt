package app.pollinate.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.pollinate.sharedui.resources.Res
import app.pollinate.sharedui.resources.ic_brand_logo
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
