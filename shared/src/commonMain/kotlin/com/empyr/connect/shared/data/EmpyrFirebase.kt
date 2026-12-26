package com.empyr.connect.shared.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.app
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.firestore

/**
 * Shared Firebase access. All native clients must use the existing named
 * Firestore database; never fall back to "(default)".
 *
 * Platform entry points must initialize the existing Firebase app before
 * requesting this instance.
 */
object EmpyrFirebase {
    const val DATABASE_ID =
        "ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da"

    fun firestore(): FirebaseFirestore =
        Firebase.firestore(Firebase.app, DATABASE_ID)
}
