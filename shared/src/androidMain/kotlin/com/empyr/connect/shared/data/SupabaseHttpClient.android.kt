package com.empyr.connect.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

internal actual fun createEmpyrHttpClient(): HttpClient = HttpClient(OkHttp)
