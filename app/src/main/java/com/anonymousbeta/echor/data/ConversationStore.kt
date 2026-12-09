
package com.anonymousbeta.echor.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class StoredChatMessage(
    val id: Long,
    val peerFingerprint: String,
    val content: String,
    val timestamp: Long,
    val outgoing: Boolean
)

data class ConversationPreview(
    val peerFingerprint: String,
    val lastMessage: String,
    val lastMessageTime: Long,
    val messageCount: Int
)

class ConversationStore(context: Context) :
    SQLiteOpenHelper(
        context.applicationContext,
        DATABASE_NAME,
        null,
        DATABASE_VERSION
    ) {

    companion object {
        private const val DATABASE_NAME = "echor_conversations.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_MESSAGES = "messages"

        private const val COLUMN_ID = "id"
        private const val COLUMN_PEER = "peer_fingerprint"
        private const val COLUMN_CONTENT = "content"
        private const val COLUMN_TIMESTAMP = "timestamp"
        private const val COLUMN_OUTGOING = "outgoing"
    }

    override fun onCreate(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE $TABLE_MESSAGES (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_PEER TEXT NOT NULL,
                $COLUMN_CONTENT TEXT NOT NULL,
                $COLUMN_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_OUTGOING INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX idx_messages_peer_timestamp
            ON $TABLE_MESSAGES (
                $COLUMN_PEER,
                $COLUMN_TIMESTAMP
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < newVersion) {
            db.execSQL("DROP TABLE IF EXISTS $TABLE_MESSAGES")
            onCreate(db)
        }
    }

    fun insertMessage(
        peerFingerprint: String,
        content: String,
        timestamp: Long,
        outgoing: Boolean
    ): Long {

        require(peerFingerprint.matches(Regex("^[a-fA-F0-9]{64}$")))
        require(content.isNotEmpty())
        require(content.length <= 1_000_000)

        val values = ContentValues().apply {
            put(COLUMN_PEER, peerFingerprint.lowercase())
            put(COLUMN_CONTENT, content)
            put(COLUMN_TIMESTAMP, timestamp)
            put(COLUMN_OUTGOING, if (outgoing) 1 else 0)
        }

        return writableDatabase.insertOrThrow(
            TABLE_MESSAGES,
            null,
            values
        )
    }

    fun getMessages(
        peerFingerprint: String,
        limit: Int = 200,
        beforeTimestamp: Long? = null
    ): List<StoredChatMessage> {

        require(peerFingerprint.matches(Regex("^[a-fA-F0-9]{64}$")))
        require(limit in 1..1000)

        val conditions = mutableListOf("$COLUMN_PEER = ?")
        val arguments = mutableListOf(peerFingerprint.lowercase())

        if (beforeTimestamp != null) {
            conditions.add("$COLUMN_TIMESTAMP < ?")
            arguments.add(beforeTimestamp.toString())
        }

        val cursor = readableDatabase.query(
            TABLE_MESSAGES,
            arrayOf(
                COLUMN_ID,
                COLUMN_PEER,
                COLUMN_CONTENT,
                COLUMN_TIMESTAMP,
                COLUMN_OUTGOING
            ),
            conditions.joinToString(" AND "),
            arguments.toTypedArray(),
            null,
            null,
            "$COLUMN_TIMESTAMP DESC, $COLUMN_ID DESC",
            limit.toString()
        )

        val messages = mutableListOf<StoredChatMessage>()

        cursor.use {
            while (it.moveToNext()) {
                messages.add(
                    StoredChatMessage(
                        id = it.getLong(0),
                        peerFingerprint = it.getString(1),
                        content = it.getString(2),
                        timestamp = it.getLong(3),
                        outgoing = it.getInt(4) == 1
                    )
                )
            }
        }

        return messages.asReversed()
    }

    fun getConversations(): List<ConversationPreview> {

        val cursor = readableDatabase.rawQuery(
            """
            SELECT
                m.$COLUMN_PEER,
                m.$COLUMN_CONTENT,
                m.$COLUMN_TIMESTAMP,
                (
                    SELECT COUNT(*)
                    FROM $TABLE_MESSAGES AS c
                    WHERE c.$COLUMN_PEER = m.$COLUMN_PEER
                )
            FROM $TABLE_MESSAGES AS m
            INNER JOIN (
                SELECT
                    $COLUMN_PEER,
                    MAX($COLUMN_TIMESTAMP) AS latest
                FROM $TABLE_MESSAGES
                GROUP BY $COLUMN_PEER
            ) AS latest_messages
            ON m.$COLUMN_PEER = latest_messages.$COLUMN_PEER
            AND m.$COLUMN_TIMESTAMP = latest_messages.latest
            GROUP BY m.$COLUMN_PEER
            ORDER BY m.$COLUMN_TIMESTAMP DESC
            """.trimIndent(),
            null
        )

        val conversations = mutableListOf<ConversationPreview>()

        cursor.use {
            while (it.moveToNext()) {
                conversations.add(
                    ConversationPreview(
                        peerFingerprint = it.getString(0),
                        lastMessage = it.getString(1),
                        lastMessageTime = it.getLong(2),
                        messageCount = it.getInt(3)
                    )
                )
            }
        }

        return conversations
    }

    fun deleteConversation(
        peerFingerprint: String
    ): Int {

        require(peerFingerprint.matches(Regex("^[a-fA-F0-9]{64}$")))

        return writableDatabase.delete(
            TABLE_MESSAGES,
            "$COLUMN_PEER = ?",
            arrayOf(peerFingerprint.lowercase())
        )
    }

    fun getTotalMessageCount(): Int {

        val cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_MESSAGES",
            null
        )

        cursor.use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    fun clearAllMessages() {
        writableDatabase.delete(TABLE_MESSAGES, null, null)
    }
}
