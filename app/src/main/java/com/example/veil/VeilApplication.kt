package com.example.veil

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.example.veil.data.work.createWorkNotificationChannel
import com.example.veil.di.AppContainer

class VeilApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createWorkNotificationChannel(this)
    }

    /**
     * Image pipeline tuned for big libraries: a generous memory cache (25% of app heap) so scrolling
     * back through thousands of covers doesn't re-decode, and a disk cache for any remote previews.
     * Local artwork is already on disk, so it skips the network layer entirely.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.http })) }
            .crossfade(180)
            .build()
}
