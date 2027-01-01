package io.github.invisibleting.denia

import android.app.Application
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.memory.MemoryCache

/** Pide a Coil la miniatura que Android ya tiene guardada (rápida, funciona también con MKV y AVI). */
data class Miniatura(val medio: Medio, val lado: Int = 320)

private class MiniaturaFetcher(private val m: Miniatura, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val ctx = options.context
        val bmp = ctx.contentResolver.loadThumbnail(m.medio.uri, Size(m.lado, m.lado), null)
        return DrawableResult(BitmapDrawable(ctx.resources, bmp), isSampled = true, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<Miniatura> {
        override fun create(data: Miniatura, options: Options, imageLoader: ImageLoader): Fetcher = MiniaturaFetcher(data, options)
    }
}

private class MiniaturaKeyer : Keyer<Miniatura> {
    override fun key(data: Miniatura, options: Options) = "mini:${data.medio.id}:${data.medio.modificado}:${data.lado}"
}

class DeniaApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        // El fondo se prepara desde ya para que la entrada y la portada lo tengan listo.
        FondoDenia.iniciar(this)
        Thread { FondoDenia.cargar(this) }.start()
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(MiniaturaKeyer())
            add(MiniaturaFetcher.Factory())
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.25).build() }
        .crossfade(120)
        .build()
}
