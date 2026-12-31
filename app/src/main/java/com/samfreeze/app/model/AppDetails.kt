package com.samfreeze.app.model

import android.Manifest.permission as P

/** What an app can reach, in words a person would use. */
enum class Access(val sensitive: Boolean, vararg permissions: String) {
    LOCATION(true, P.ACCESS_FINE_LOCATION, P.ACCESS_COARSE_LOCATION),
    CAMERA(true, P.CAMERA),
    MICROPHONE(true, P.RECORD_AUDIO),
    CONTACTS(true, P.READ_CONTACTS, P.WRITE_CONTACTS),
    PHONE(true, P.CALL_PHONE, P.READ_PHONE_STATE, P.READ_PHONE_NUMBERS, P.ANSWER_PHONE_CALLS),
    CALL_LOGS(true, P.READ_CALL_LOG, P.WRITE_CALL_LOG),
    MESSAGES(true, P.READ_SMS, P.SEND_SMS, P.RECEIVE_SMS),
    CALENDAR(true, P.READ_CALENDAR, P.WRITE_CALENDAR),
    FILES(
        true, P.READ_EXTERNAL_STORAGE, P.WRITE_EXTERNAL_STORAGE, P.READ_MEDIA_IMAGES,
        P.READ_MEDIA_VIDEO, P.READ_MEDIA_AUDIO
    ),
    NEARBY(true, P.BLUETOOTH_SCAN, P.BLUETOOTH_CONNECT, P.NEARBY_WIFI_DEVICES),
    HEALTH(true, P.BODY_SENSORS, P.ACTIVITY_RECOGNITION),
    NOTIFICATIONS(true, P.POST_NOTIFICATIONS),

    INTERNET(false, P.INTERNET),
    START_AT_BOOT(false, P.RECEIVE_BOOT_COMPLETED),
    OVERLAY(false, P.SYSTEM_ALERT_WINDOW),
    INSTALL_APPS(false, P.INSTALL_PACKAGES, P.DELETE_PACKAGES),
    CHANGE_SETTINGS(false, P.WRITE_SECURE_SETTINGS, P.WRITE_SETTINGS),
    SEE_USAGE(false, P.PACKAGE_USAGE_STATS);

    val permissions: Set<String> = permissions.toSet()
}

/** Which part of the phone's software an app came with. */
enum class Origin { SYSTEM, SYSTEM_PRIVILEGED, PRODUCT, VENDOR, REGION, UPDATED_SYSTEM, INSTALLED }

/** The slower facts about one app, read when its page is opened. */
data class AppDetails(
    /** What the app says about itself. Few apps fill this in. */
    val ownDescription: String?,
    val granted: List<Access>,
    val denied: List<Access>,
    /** Every permission the app asks for, and whether it has it. */
    val permissions: List<Pair<String, Boolean>>,
    val origin: Origin,
    /** Runs with the same identity as Android itself. */
    val partOfSystem: Boolean,
    /** Name of the store or app that installed it. */
    val installer: String?,
    val updatedAt: Long,
    val targetSdk: Int,
    val screens: Int,
    val services: Int
)
