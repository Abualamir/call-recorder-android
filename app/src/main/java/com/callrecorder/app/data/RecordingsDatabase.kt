package com.callrecorder.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class RecordingsDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val _recordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    val recordings: StateFlow<List<RecordingItem>> = _recordings.asStateFlow()

    init {
        refresh()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_RECORDINGS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_DISPLAY_NAME TEXT NOT NULL,
                $COL_PHONE_NUMBER TEXT NOT NULL,
                $COL_CALL_TYPE TEXT NOT NULL,
                $COL_FILE_PATH TEXT NOT NULL,
                $COL_TIMESTAMP INTEGER NOT NULL,
                $COL_DURATION INTEGER NOT NULL,
                $COL_FILE_SIZE INTEGER NOT NULL,
                $COL_IS_FAVORITE INTEGER NOT NULL DEFAULT 0,
                $COL_NOTES TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX idx_recordings_timestamp ON $TABLE_RECORDINGS($COL_TIMESTAMP DESC)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Reserved for future schema migrations
    }

    @Synchronized
    fun refresh() {
        val list = mutableListOf<RecordingItem>()
        val db = readableDatabase
        db.query(
            TABLE_RECORDINGS,
            null,
            null,
            null,
            null,
            null,
            "$COL_TIMESTAMP DESC"
        ).use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow(COL_ID)
            val idxName = cursor.getColumnIndexOrThrow(COL_DISPLAY_NAME)
            val idxPhone = cursor.getColumnIndexOrThrow(COL_PHONE_NUMBER)
            val idxType = cursor.getColumnIndexOrThrow(COL_CALL_TYPE)
            val idxPath = cursor.getColumnIndexOrThrow(COL_FILE_PATH)
            val idxTime = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
            val idxDur = cursor.getColumnIndexOrThrow(COL_DURATION)
            val idxSize = cursor.getColumnIndexOrThrow(COL_FILE_SIZE)
            val idxFav = cursor.getColumnIndexOrThrow(COL_IS_FAVORITE)
            val idxNotes = cursor.getColumnIndexOrThrow(COL_NOTES)

            while (cursor.moveToNext()) {
                val path = cursor.getString(idxPath)
                if (File(path).exists()) {
                    list.add(
                        RecordingItem(
                            id = cursor.getLong(idxId),
                            displayName = cursor.getString(idxName),
                            phoneNumber = cursor.getString(idxPhone),
                            callType = CallType.fromCode(cursor.getString(idxType)),
                            filePath = path,
                            timestampMillis = cursor.getLong(idxTime),
                            durationMillis = cursor.getLong(idxDur),
                            fileSizeBytes = cursor.getLong(idxSize),
                            isFavorite = cursor.getInt(idxFav) == 1,
                            notes = cursor.getString(idxNotes)
                        )
                    )
                }
            }
        }
        _recordings.value = list
    }

    @Synchronized
    fun insert(item: RecordingItem): Long {
        val values = ContentValues().apply {
            put(COL_DISPLAY_NAME, item.displayName)
            put(COL_PHONE_NUMBER, item.phoneNumber)
            put(COL_CALL_TYPE, item.callType.code)
            put(COL_FILE_PATH, item.filePath)
            put(COL_TIMESTAMP, item.timestampMillis)
            put(COL_DURATION, item.durationMillis)
            put(COL_FILE_SIZE, item.fileSizeBytes)
            put(COL_IS_FAVORITE, if (item.isFavorite) 1 else 0)
            put(COL_NOTES, item.notes)
        }
        val id = writableDatabase.insert(TABLE_RECORDINGS, null, values)
        refresh()
        return id
    }

    @Synchronized
    fun toggleFavorite(id: Long, favorite: Boolean) {
        val values = ContentValues().apply {
            put(COL_IS_FAVORITE, if (favorite) 1 else 0)
        }
        writableDatabase.update(TABLE_RECORDINGS, values, "$COL_ID = ?", arrayOf(id.toString()))
        refresh()
    }

    @Synchronized
    fun updateDisplayNameAndNotes(id: Long, displayName: String, notes: String) {
        val values = ContentValues().apply {
            put(COL_DISPLAY_NAME, displayName.trim())
            put(COL_NOTES, notes.trim())
        }
        writableDatabase.update(TABLE_RECORDINGS, values, "$COL_ID = ?", arrayOf(id.toString()))
        refresh()
    }

    @Synchronized
    fun delete(item: RecordingItem) {
        runCatching { File(item.filePath).delete() }
        writableDatabase.delete(TABLE_RECORDINGS, "$COL_ID = ?", arrayOf(item.id.toString()))
        refresh()
    }

    @Synchronized
    fun purgeOlderThanDays(days: Int): Int {
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        val toDelete = _recordings.value.filter { !it.isFavorite && it.timestampMillis < cutoff }
        toDelete.forEach { item ->
            runCatching { File(item.filePath).delete() }
            writableDatabase.delete(TABLE_RECORDINGS, "$COL_ID = ?", arrayOf(item.id.toString()))
        }
        if (toDelete.isNotEmpty()) {
            refresh()
        }
        return toDelete.size
    }

    companion object {
        private const val DB_NAME = "call_recordings.db"
        private const val DB_VERSION = 1
        private const val TABLE_RECORDINGS = "recordings"

        private const val COL_ID = "id"
        private const val COL_DISPLAY_NAME = "display_name"
        private const val COL_PHONE_NUMBER = "phone_number"
        private const val COL_CALL_TYPE = "call_type"
        private const val COL_FILE_PATH = "file_path"
        private const val COL_TIMESTAMP = "timestamp_millis"
        private const val COL_DURATION = "duration_millis"
        private const val COL_FILE_SIZE = "file_size_bytes"
        private const val COL_IS_FAVORITE = "is_favorite"
        private const val COL_NOTES = "notes"
    }
}
