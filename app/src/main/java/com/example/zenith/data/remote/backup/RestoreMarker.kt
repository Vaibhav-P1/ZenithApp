package com.example.zenith.data.remote.backup

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

// "This account's cloud backup was merged on THIS install." Kept outside the Room database on
// purpose: if Android's own backup brings the database to a new phone, sync_state.backupRestored
// comes with it but this marker does not, so the cloud merge still runs there.
interface RestoreMarker {
    fun isSet(uid: String): Boolean
    fun set(uid: String)
    fun clear(uid: String)
}

class InMemoryRestoreMarker : RestoreMarker {
    private val done = mutableSetOf<String>()
    override fun isSet(uid: String) = uid in done
    override fun set(uid: String) { done += uid }
    override fun clear(uid: String) { done -= uid }
}

// Files in noBackupFilesDir are never included in Android's backup or device-to-device transfer.
// The name is a hash, so the account id is not written to disk in the clear.
@Singleton
class FileRestoreMarker @Inject constructor(
    @ApplicationContext private val context: Context
) : RestoreMarker {

    private fun fileFor(uid: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(24)
        return File(context.noBackupFilesDir, "backup_restored_$hash")
    }

    override fun isSet(uid: String): Boolean = fileFor(uid).exists()

    override fun set(uid: String) {
        runCatching { fileFor(uid).writeText("1") }
    }

    override fun clear(uid: String) {
        runCatching { fileFor(uid).delete() }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RestoreMarkerModule {
    @Binds
    abstract fun bindRestoreMarker(impl: FileRestoreMarker): RestoreMarker
}
