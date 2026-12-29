package com.example.notifications

data class EmpyrNotificationRoute(
    val route: String,
    val targetId: String
) {
    companion object {
        const val EXTRA_ROUTE = "com.example.empyr.EXTRA_NOTIFICATION_ROUTE"
        const val EXTRA_TARGET_ID = "com.example.empyr.EXTRA_NOTIFICATION_TARGET_ID"
    }
}
