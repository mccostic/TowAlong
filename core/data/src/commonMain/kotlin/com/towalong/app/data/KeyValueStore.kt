package com.towalong.app.data

/** Where small choices are remembered on the device. */
interface KeyValueStore {
    operator fun get(key: String): String?

    operator fun set(key: String, value: String)
}
