package com.empyr.connect.desktop

import android.app.Application
import com.google.firebase.FirebasePlatform
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.FirebaseOptions
import dev.gitlive.firebase.initialize
import java.io.File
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
        private val storeFile = File(
            System.getProperty("user.home"),
            ".empyr-connect/firebase-store.properties"
        )
        private val lock = Any()

        private fun loadValues(): Properties = Properties().also { values ->
            if (storeFile.isFile) storeFile.inputStream().use(values::load)
        }

        private fun saveValues(values: Properties) {
            storeFile.parentFile?.mkdirs()
            storeFile.outputStream().use { values.store(it, "EMPYR CONNECT Firebase session storage") }
        }

        override fun store(key: String, value: String) = synchronized(lock) {
            val values = loadValues()
            values.setProperty(key, value)
            saveValues(values)
        }

        override fun retrieve(key: String): String? = synchronized(lock) {
            loadValues().getProperty(key)
        }

        override fun clear(key: String) = synchronized(lock) {
            val values = loadValues()
            values.remove(key)
            saveValues(values)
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
