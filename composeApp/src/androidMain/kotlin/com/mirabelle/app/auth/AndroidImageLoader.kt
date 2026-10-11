package com.mirabelle.app.auth

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.CachePolicy
import com.mirabelle.shared.di.provideHttpClient

fun initializeAndroidImageLoader(context: Context) {
    SingletonImageLoader.setSafe {
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(httpClient = { provideHttpClient() })) }
            // Tenant URLs share an origin and path. Never reuse private media across accounts.
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }
}
