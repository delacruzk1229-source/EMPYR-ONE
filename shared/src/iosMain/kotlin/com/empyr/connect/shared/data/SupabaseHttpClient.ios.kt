package com.empyr.connect.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

internal actual fun createEmpyrHttpClient(): HttpClient = HttpClient(Darwin)
