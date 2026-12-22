package io.github.salihcimen.kite

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import io.github.salihcimen.kite.data.Remote
import okio.Path.Companion.toOkioPath

class App : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        io.github.salihcimen.kite.data.I18n.init(this)
        Remote.init(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: android.app.Activity) { started++ }
            override fun onActivityStopped(a: android.app.Activity) { started = (started - 1).coerceAtLeast(0) }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
    }

    companion object {
        @Volatile private var started = 0
        /** Whether the app is on screen (to hold back notifications) */
        val foreground get() = started > 0
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        // older versions may have left broken (zero-filled) images from the bridge in the cache
        runCatching { cacheDir.resolve("img").takeIf { it.exists() }?.deleteRecursively() }
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { Remote.http })); add(coil3.svg.SvgDecoder.Factory()) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.3).build() }
            .diskCache { DiskCache.Builder().directory(cacheDir.resolve("img2").toOkioPath()).maxSizeBytes(300L * 1024 * 1024).build() }
            .crossfade(220)
            .build()
    }
}

object BuildConfigCompat {
    val version: String
        get() = runCatching { Remote.app.packageManager.getPackageInfo(Remote.app.packageName, 0).versionName }.getOrNull() ?: ""
}
