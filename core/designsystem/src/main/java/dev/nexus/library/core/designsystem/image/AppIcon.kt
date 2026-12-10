package dev.nexus.library.core.designsystem.image

import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options

/** Modelo para Coil: `AsyncImage(model = AppIcon("com.foo"))` dibuja el ícono de esa app instalada. */
data class AppIcon(val packageName: String)

class AppIconFetcher(
    private val data: AppIcon,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val drawable = options.context.packageManager.getApplicationIcon(data.packageName)
        return ImageFetchResult(image = drawable.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<AppIcon> {
        override fun create(data: AppIcon, options: Options, imageLoader: ImageLoader): Fetcher =
            AppIconFetcher(data, options)
    }
}

class AppIconKeyer : Keyer<AppIcon> {
    override fun key(data: AppIcon, options: Options): String = "app-icon:${data.packageName}"
}
