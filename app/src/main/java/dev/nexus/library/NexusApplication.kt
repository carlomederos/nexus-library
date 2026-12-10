package dev.nexus.library

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import dev.nexus.library.core.designsystem.image.AppIconFetcher
import dev.nexus.library.core.designsystem.image.AppIconKeyer
import dev.nexus.library.widget.WidgetRefresher
import javax.inject.Inject

@HiltAndroidApp
class NexusApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var widgetRefresher: WidgetRefresher

    override fun onCreate() {
        super.onCreate()
        widgetRefresher.start()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(AppIconFetcher.Factory())
                add(AppIconKeyer())
            }
            .crossfade(true)
            .build()
}
