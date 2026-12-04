package io.github.ajilis.ccurestore

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import io.github.ajilis.ccurestore.data.CatalogRepository
import io.github.ajilis.ccurestore.data.InstalledAppsRepository
import io.github.ajilis.ccurestore.install.ApkDownloader
import io.github.ajilis.ccurestore.install.ApkInstaller
import io.github.ajilis.ccurestore.install.CatalogFiles
import io.github.ajilis.ccurestore.install.Wallpapers
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class StoreApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.downloader.clearAll()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.httpClient })) }
            .crossfade(true)
            .build()
}

/** Injection de dépendances « à la main » : suffisant pour un projet de cette taille. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "CCureStore/${BuildConfig.VERSION_NAME} (Android)")
                    .build()
            )
        }
        .build()

    val catalogRepository = CatalogRepository(
        http = httpClient,
        cacheFile = File(appContext.filesDir, "catalog.json"),
        url = BuildConfig.CATALOG_URL,
    )
    val installedApps = InstalledAppsRepository(appContext)
    val downloader = ApkDownloader(httpClient, File(appContext.cacheDir, "apks"))
    val installer = ApkInstaller(appContext)
    val catalogFiles = CatalogFiles(appContext, httpClient, BuildConfig.CATALOG_URL)
    val wallpapers = Wallpapers(appContext)
}
