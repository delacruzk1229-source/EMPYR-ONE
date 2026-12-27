package com.empyr.connect.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

internal actual fun createEmpyrHttpClient(): HttpClient = HttpClient(CIO)
