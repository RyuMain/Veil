package com.example.veil.ui.common

import android.content.Context
import androidx.core.content.edit
import com.example.veil.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Developer-only switches. Always off in release builds, and kept in their own prefs file so they never end
 * up in backups or the shared settings.
 */
object DebugFlags {
    private const val PREFS = "veil_debug"
    private const val KEY_GALLERY_PREVIEW = "gallery_preview_all"
    private var galleryPreview: MutableStateFlow<Boolean>? = null

    /** Gallery theme: show a card for every catalog console, even ones with no games. */
    fun galleryPreview(context: Context): StateFlow<Boolean> = galleryPreviewFlow(context)

    fun setGalleryPreview(context: Context, on: Boolean) {
        if (!BuildConfig.DEBUG) return
        prefs(context).edit { putBoolean(KEY_GALLERY_PREVIEW, on) }
        galleryPreviewFlow(context).value = on
    }

    @Synchronized
    private fun galleryPreviewFlow(context: Context): MutableStateFlow<Boolean> = galleryPreview
        ?: MutableStateFlow(BuildConfig.DEBUG && prefs(context).getBoolean(KEY_GALLERY_PREVIEW, false))
            .also { galleryPreview = it }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
