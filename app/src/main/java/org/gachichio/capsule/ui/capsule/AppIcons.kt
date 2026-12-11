package org.gachichio.capsule.ui.capsule

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import org.gachichio.capsule.engine.guarded

/**
 * The source app's own icon and name, shown with every mirrored activity so a pill always says where it came
 * from (red team F1: a capsule with no attribution is a phishing surface). Cached; 20 entries of 60 px.
 */
object AppIcons {
    private val icons = LruCache<String, Bitmap>(20)
    private val labels = LruCache<String, String>(40)

    fun get(ctx: Context, pkg: String): Bitmap? {
        if (pkg.isEmpty()) return null
        icons.get(pkg)?.let { return it }
        return guarded("icon") { ctx.packageManager.getApplicationIcon(pkg).toBitmap(60, 60) }?.also { icons.put(pkg, it) }
    }

    fun label(ctx: Context, pkg: String): String? {
        if (pkg.isEmpty()) return null
        labels.get(pkg)?.let { return it }
        return guarded("label") {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().take(24)
        }?.also { labels.put(pkg, it) }
    }
}
