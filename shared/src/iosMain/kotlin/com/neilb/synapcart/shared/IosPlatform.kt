package com.neilb.synapcart.shared

import com.neilb.synapcart.data.repository.PlatformHooks
import com.neilb.synapcart.util.SESSION_DATASTORE_FILE
import com.neilb.synapcart.util.SecureTokenStore
import com.neilb.synapcart.util.createSessionDataStore
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

/** Swift implements this to unregister the FCM token on logout and react to the profile language. */
interface IosHooks {
    fun beforeSignOut(completion: () -> Unit)
    fun onProfileLoaded(language: String?)
    fun currentLanguage(): String?
}

private class IosHooksAdapter(private val hooks: IosHooks?) : PlatformHooks {
    override suspend fun beforeSignOut() {
        val h = hooks ?: return
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            h.beforeSignOut { if (cont.isActive) cont.resumeWith(Result.success(Unit)) }
        }
    }

    override suspend fun onProfileLoaded(language: String?) {
        hooks?.onProfileLoaded(language)
    }

    override fun currentLanguage(): String? = hooks?.currentLanguage()
}

/**
 * Folder for the session store (the login token itself is in the Keychain). It is excluded from iCloud and computer
 * backups, as the privacy policy promises. The flag is on the folder because DataStore replaces the
 * file on every write, which would drop a flag set on the file itself.
 */
@OptIn(ExperimentalForeignApi::class)
private fun sessionDirectory(): String {
    val files = NSFileManager.defaultManager
    val support = files.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null
    )
    val directory: NSURL = requireNotNull(support?.URLByAppendingPathComponent("session", isDirectory = true)) {
        "No Application Support directory"
    }
    files.createDirectoryAtURL(directory, withIntermediateDirectories = true, attributes = null, error = null)
    directory.setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
    return requireNotNull(directory.path)
}

/**
 * Entry point for Swift: `let client = IosPlatformKt.createSynapCartClient(baseUrl: ..., hooks: ..., tokenStore: ..., logRequests: ...)`.
 * Call once per process (DataStore allows one instance per file).
 */
fun createSynapCartClient(baseUrl: String, hooks: IosHooks?, tokenStore: SecureTokenStore, logRequests: Boolean): SynapCartClient {
    val store = createSessionDataStore("${sessionDirectory()}/$SESSION_DATASTORE_FILE")
    return SynapCartClient(SynapCart(baseUrl, store, IosHooksAdapter(hooks), logRequests = logRequests, secureStore = tokenStore))
}
