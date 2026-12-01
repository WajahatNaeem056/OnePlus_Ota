package com.wajahatnaeem.oneplusota

import android.content.Context
import com.wajahatnaeem.oneplusota.data.OplusClient
import com.wajahatnaeem.oneplusota.data.OplusDirectSource
import com.wajahatnaeem.oneplusota.data.OplusEarlySource
import com.wajahatnaeem.oneplusota.data.OplusV6Client
import com.wajahatnaeem.oneplusota.data.OxygenUpdaterSource
import com.wajahatnaeem.oneplusota.data.SourceChain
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

    val oplusV6Client by lazy { OplusV6Client(http) }

    val daniel by lazy { com.wajahatnaeem.oneplusota.data.DanielCatalog(http) }

    val linkResolver by lazy { com.wajahatnaeem.oneplusota.data.LinkResolver(http) }

    val catalog: com.wajahatnaeem.oneplusota.data.DeviceCatalog by lazy {
        com.wajahatnaeem.oneplusota.data.DeviceCatalog(http)
    }

    /** Early Access + the device's own region gateway + the backup source together, newest verified package wins. No other-region fallback. */
    val chain: SourceChain by lazy {
        SourceChain(
            listOf(
                listOf(OplusEarlySource(oplusV6Client, oplusClient, daniel), OplusDirectSource(oplusClient), OxygenUpdaterSource(http)),
            ),
            linkResolver,
        )
    }
}
