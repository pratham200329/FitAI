// FILE: app/src/main/java/com/fitai/util/PasswordHasher.kt
package com.fitai.util

import java.security.MessageDigest

object PasswordHasher {
    fun hash(password: String): String {
        val bytes = password.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.fold("") { str, it -> str + "%02x".format(it) }
    }
}
