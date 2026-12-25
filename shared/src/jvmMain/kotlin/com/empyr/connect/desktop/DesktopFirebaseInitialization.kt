package com.empyr.connect.desktop

import android.app.Application
import com.github.javakeyring.Keyring
import com.google.firebase.FirebasePlatform
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.FirebaseOptions
import dev.gitlive.firebase.initialize
import java.util.Properties

/**
 * Desktop Firebase configuration is generated at build time from the
 * existing Firebase project configuration. The properties file contains
 * public Firebase client configuration, never a service-account key.
 */
fun initializeDesktopFirebase() {
    val properties = Properties()
    val stream = object {}.javaClass.classLoader
        ?.getResourceAsStream("firebase-desktop.properties")
        ?: error("Missing Firebase desktop configuration. Build with the existing GOOGLE_SERVICES_JSON configuration.")

    stream.use(properties::load)

    FirebasePlatform.initializeFirebasePlatform(object : FirebasePlatform() {
        private val lock = Any()
        private val fallback = mutableMapOf<String, String>()
        private val keyring = runCatching { Keyring.create() }.getOrNull()
        private val service = "EMPYR CONNECT Firebase"

        override fun store(key: String, value: String) {
            synchronized(lock) {
                val ring = keyring
                if (ring == null) {
                    fallback[key] = value
                } else {
                    runCatching { ring.setPassword(service, key, value) }
                        .onFailure { fallback[key] = value }
                }
            }
        }

        override fun retrieve(key: String): String? = synchronized(lock) {
            if (keyring == null) fallback[key]
            else keyring?.let { runCatching { it.getPassword(service, key) }.getOrNull() } ?: fallback[key]
        }

        override fun clear(key: String) = synchronized(lock) {
            if (keyring == null) fallback.remove(key)
            else keyring?.let { runCatching { it.deletePassword(service, key) } }
            Unit
        }

        override fun log(msg: String) {
            println("[EMPYR CONNECT Firebase] $msg")
        }
    })

    val context = Application()
    if (Firebase.apps(context).isNotEmpty()) return

    Firebase.initialize(
        context = context,
        options = FirebaseOptions(
            applicationId = properties.getProperty("applicationId"),
            apiKey = properties.getProperty("apiKey"),
            projectId = properties.getProperty("projectId"),
            storageBucket = properties.getProperty("storageBucket"),
        ),
    )
}
