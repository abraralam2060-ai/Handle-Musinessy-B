package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupFileInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val formattedDate: String
)

object BackupManager {

    private const val MAX_DAILY_BACKUPS = 30
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    private fun backupDir(context: Context): File {
        val dir = File(context.filesDir, "backups")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun ensureDailyBackup(context: Context): BackupFileInfo? = withContext(Dispatchers.IO) {
        val todayTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val dir = backupDir(context)
        val existingToday = dir.listFiles()?.any { it.name.contains("auto_$todayTag") } == true
        if (existingToday) return@withContext null
        createBackup(context, prefix = "auto_$todayTag")
    }

    suspend fun createBackup(context: Context, prefix: String = "manual"): BackupFileInfo? =
        withContext(Dispatchers.IO) {
            try {
                // Force WAL checkpoint by closing/flushing cleanly or copying database file after checkpoint
                val db = AppDatabase.getInstance(context)
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()

                val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
                if (!dbFile.exists()) return@withContext null

                val dir = backupDir(context)
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val outFile = File(dir, "ird_billing_${prefix}_$ts.db")
                dbFile.copyTo(outFile, overwrite = true)

                pruneOldAutoBackups(dir)
                toInfo(outFile)
            } catch (e: Exception) {
                null
            }
        }

    private fun pruneOldAutoBackups(dir: File) {
        val autos = dir.listFiles { f -> f.isFile && f.name.contains("_auto_") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (autos.size > MAX_DAILY_BACKUPS) {
            autos.drop(MAX_DAILY_BACKUPS).forEach { it.delete() }
        }
    }

    suspend fun listBackups(context: Context): List<BackupFileInfo> = withContext(Dispatchers.IO) {
        backupDir(context).listFiles { f -> f.isFile && f.name.endsWith(".db") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { toInfo(it) }
            ?: emptyList()
    }

    suspend fun restoreFromBackupFile(context: Context, sourceFile: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                if (!isValidSqliteFile(sourceFile)) {
                    return@withContext Result.failure(IllegalArgumentException("Not a valid Handle my Business SQLite database backup."))
                }
                // Safety backup first
                createBackup(context, prefix = "pre_restore")

                AppDatabase.closeInstance()
                val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
                File(dbFile.path + "-wal").delete()
                File(dbFile.path + "-shm").delete()
                sourceFile.copyTo(dbFile, overwrite = true)
                AppDatabase.getInstance(context)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun restoreFromUri(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val tempFile = File(context.cacheDir, "restore_candidate.db")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))
            val res = restoreFromBackupFile(context, tempFile)
            tempFile.delete()
            res
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareBackup(context: Context, info: BackupFileInfo) {
        val file = File(info.filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Handle my Business SQLite Backup - ${info.fileName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share SQLite Backup"))
    }

    private fun isValidSqliteFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100) return false
        val header = ByteArray(16)
        FileInputStream(file).use { fis ->
            if (fis.read(header) < 16) return false
        }
        return header.contentEquals(SQLITE_MAGIC)
    }

    private fun toInfo(file: File): BackupFileInfo {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        return BackupFileInfo(
            fileName = file.name,
            filePath = file.absolutePath,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
            formattedDate = fmt.format(Date(file.lastModified()))
        )
    }
}
