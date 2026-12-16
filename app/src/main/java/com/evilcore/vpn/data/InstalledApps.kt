package com.evilcore.vpn.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

fun loadInstalledApps(context: Context): List<InstalledAppInfo> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
    }
    return resolved
        .mapNotNull { it.activityInfo?.packageName ?: it.activityInfo?.applicationInfo?.packageName }
        .distinct()
        .mapNotNull { pkg ->
            val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            InstalledAppInfo(label = label, packageName = pkg)
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
}

fun loadAppIconBitmap(context: Context, packageName: String, sizeDp: Int = 40): ImageBitmap? {
    val pm = context.packageManager
    val drawable = runCatching { pm.getApplicationIcon(packageName) }.getOrNull() ?: return null
    return drawableToImageBitmap(drawable, sizeDp)
}

private fun drawableToImageBitmap(drawable: Drawable, sizeDp: Int): ImageBitmap {
    if (drawable is BitmapDrawable) {
        val bmp = drawable.bitmap
        if (bmp != null) return bmp.asImageBitmap()
    }
    val density = android.content.res.Resources.getSystem().displayMetrics.density
    val sizePx = (sizeDp * density).toInt().coerceAtLeast(24)
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}
