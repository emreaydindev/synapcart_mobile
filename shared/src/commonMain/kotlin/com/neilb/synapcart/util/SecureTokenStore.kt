package com.neilb.synapcart.util

/**
 * Encrypted storage for the login token: the Keychain on iOS (implemented in Swift). Android passes
 * none, because its preferences file is already in private storage and left out of backups.
 */
interface SecureTokenStore {
    fun read(): String?

    /** False when the token couldn't be stored; the session then falls back to the preferences file. */
    fun write(token: String): Boolean

    fun delete()
}
