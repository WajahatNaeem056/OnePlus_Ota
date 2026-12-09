package com.oneplus13rgroup.oneplusupdater

import android.content.Context
import com.oneplus13rgroup.oneplusupdater.data.OplusClient
import com.oneplus13rgroup.oneplusupdater.data.OplusDirectSource
import com.oneplus13rgroup.oneplusupdater.data.OplusEarlySource
import com.oneplus13rgroup.oneplusupdater.data.OplusV6Client
import com.oneplus13rgroup.oneplusupdater.data.OxygenUpdaterSource
import com.oneplus13rgroup.oneplusupdater.data.SourceChain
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

    /** OTA queries only: each request is bounded as a whole. Downloads keep using [http]. */
    private val apiHttp: OkHttpClient by lazy { http.newBuilder().callTimeout(15, TimeUnit.SECONDS).build() }

    val oplusClient by lazy { OplusClient(apiHttp) }

    val oplusV6Client by lazy { OplusV6Client(apiHttp) }

    val daniel by lazy { com.oneplus13rgroup.oneplusupdater.data.DanielCatalog(apiHttp) }

    val linkResolver by lazy { com.oneplus13rgroup.oneplusupdater.data.LinkResolver(http) }

    val catalog: com.oneplus13rgroup.oneplusupdater.data.DeviceCatalog by lazy {
        com.oneplus13rgroup.oneplusupdater.data.DeviceCatalog(http)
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
