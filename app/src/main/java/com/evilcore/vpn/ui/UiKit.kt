package com.evilcore.vpn.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Ui {
    val padScreen = 16.dp
    val padCard = 14.dp
    val gapS = 8.dp
    val gapM = 12.dp
    val gapL = 16.dp
    val radius = 12.dp
    val radiusS = 9.dp
    val buttonH = 42.dp
}

@Composable
fun CardBlock(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(Ui.radius)
    val base = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Surface(
        color = AppPanel,
        shape = shape,
        border = BorderStroke(1.dp, AppBorder),
        modifier = base.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = AppTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(Ui.buttonH),
        shape = RoundedCornerShape(Ui.radiusS),
        colors = ButtonDefaults.buttonColors(containerColor = AppText, contentColor = AppBg)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(Ui.buttonH),
        shape = RoundedCornerShape(Ui.radiusS),
        border = BorderStroke(1.dp, AppBorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText)
    ) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
fun ErrorCard(text: String) {
    Text(
        text,
        color = AppText,
        fontSize = 12.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Ui.radiusS))
            .background(AppSurface)
            .border(1.dp, AppBorderStrong, RoundedCornerShape(Ui.radiusS))
            .padding(10.dp)
    )
}

@Composable
fun EmptyHintCard(title: String, text: String) {
    CardBlock {
        Column(Modifier.padding(Ui.padCard)) {
            Text(title, color = AppText, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(text, color = AppTextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
fun MonoText(text: String, modifier: Modifier = Modifier) {
    Text(text, color = AppTextMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = modifier)
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = AppText, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = AppTextMuted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppBg,
                checkedTrackColor = AppText,
                uncheckedThumbColor = AppTextMuted,
                uncheckedTrackColor = AppSurface
            )
        )
    }
}
