package com.wajahatnaeem.oneplusupdater

import android.content.Context
import com.wajahatnaeem.oneplusupdater.data.OplusClient
import com.wajahatnaeem.oneplusupdater.data.OplusDirectSource
import com.wajahatnaeem.oneplusupdater.data.OplusEarlySource
import com.wajahatnaeem.oneplusupdater.data.OplusV5Client
import com.wajahatnaeem.oneplusupdater.data.OxygenUpdaterSource
import com.wajahatnaeem.oneplusupdater.data.SourceChain
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object ServiceLocator {
    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS) // a stalled download throws -> auto retry
            .retryOnConnectionFailure(true)
            .build()
    }

    val oplusClient by lazy { OplusClient(http) }

    val oplusV5Client by lazy { OplusV5Client(http) }

    val daniel by lazy { com.wajahatnaeem.oneplusupdater.data.DanielCatalog(http) }

    val linkResolver by lazy { com.wajahatnaeem.oneplusupdater.data.LinkResolver(http) }

    val catalog: com.wajahatnaeem.oneplusupdater.data.DeviceCatalog by lazy {
        com.wajahatnaeem.oneplusupdater.data.DeviceCatalog(http)
    }

    /** Early Access + the device's own region gateway + the backup source together, newest verified package wins. No other-region fallback. */
    val chain: SourceChain by lazy {
        SourceChain(
            listOf(
                listOf(OplusEarlySource(oplusV5Client, oplusClient, daniel), OplusDirectSource(oplusClient), OxygenUpdaterSource(http)),
            ),
            linkResolver,
        )
    }
}
