package com.example.householdmanager

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HouseholdDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext = context.applicationContext
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USERS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                score INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_CHORE_TEMPLATES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL UNIQUE,
                responsibleUserId INTEGER,
                isDedicated INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(responsibleUserId) REFERENCES $TABLE_USERS(id)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_DAILY_CHORES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                templateId INTEGER NOT NULL,
                choreDate TEXT NOT NULL,
                assignedUserId INTEGER,
                completedByUserId INTEGER,
                isDone INTEGER NOT NULL DEFAULT 0,
                penaltyApplied INTEGER NOT NULL DEFAULT 0,
                penaltyUserId INTEGER,
                penaltyRecovered INTEGER NOT NULL DEFAULT 0,
                extraBonusApplied INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(templateId) REFERENCES $TABLE_CHORE_TEMPLATES(id),
                FOREIGN KEY(assignedUserId) REFERENCES $TABLE_USERS(id),
                FOREIGN KEY(completedByUserId) REFERENCES $TABLE_USERS(id),
                FOREIGN KEY(penaltyUserId) REFERENCES $TABLE_USERS(id),
                UNIQUE(templateId, choreDate)
            )
            """.trimIndent()
        )

        val userIds = seedUsers(db)
        seedChoreTemplates(db, userIds)
        ensureDailyChoresForDate(db, todayString())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("PRAGMA foreign_keys=OFF")
        try {
            db.execSQL("DROP TABLE IF EXISTS $TABLE_DAILY_CHORES")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_CHORE_TEMPLATES")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
            onCreate(db)
        } finally {
            db.execSQL("PRAGMA foreign_keys=ON")
        }
    }

    fun syncHouseholdState() {
        val now = Calendar.getInstance()
        resetMonthlyDataIfNeeded(now)
        val today = formatDate(now)
        ensureDailyChoresForDate(writableDatabase, today)
        if (now.get(Calendar.HOUR_OF_DAY) >= SETTLEMENT_HOUR) {
            processNightlySettlement(writableDatabase, today)
        }
    }

    fun getUsersOrderedByScore(): List<User> {
        val users = mutableListOf<User>()
        readableDatabase.rawQuery(
            """
            SELECT id, name, score
            FROM $TABLE_USERS
            ORDER BY score DESC, name ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                users.add(
                    User(
                        id = cursor.getLong(0),
                        name = cursor.getString(1),
                        score = cursor.getInt(2)
                    )
                )
            }
        }
        return users
    }

    fun getTodayPendingChores(): List<Chore> = getChoresForDate(todayString(), isDone = false)

    fun getTodayCompletedChores(): List<Chore> = getChoresForDate(todayString(), isDone = true)

    fun addSharedChoreTemplate(title: String): Boolean {
        syncHouseholdState()
        val values = ContentValues().apply {
            put("title", title)
            putNull("responsibleUserId")
            put("isDedicated", 0)
        }
        val templateId = writableDatabase.insert(TABLE_CHORE_TEMPLATES, null, values)
        if (templateId == -1L) {
            return false
        }

        val today = todayString()
        val dailyValues = ContentValues().apply {
            put("templateId", templateId)
            put("choreDate", today)
            putNull("assignedUserId")
            put("isDone", 0)
            put("penaltyApplied", 0)
            put("penaltyRecovered", 0)
            put("extraBonusApplied", 0)
        }
        writableDatabase.insert(TABLE_DAILY_CHORES, null, dailyValues)
        return true
    }

    fun getCompletedChoreReport(date: String): String {
        syncHouseholdState()
        val names = getUsersOrderedByScore().map { it.name }
        val completedMap = linkedMapOf<String, MutableList<String>>()
        names.forEach { completedMap[it] = mutableListOf() }

        readableDatabase.rawQuery(
            """
            SELECT u.name, ct.title
            FROM $TABLE_DAILY_CHORES dc
            INNER JOIN $TABLE_CHORE_TEMPLATES ct ON ct.id = dc.templateId
            INNER JOIN $TABLE_USERS u ON u.id = dc.completedByUserId
            WHERE dc.choreDate = ? AND dc.isDone = 1
            ORDER BY u.name ASC, ct.title ASC
            """.trimIndent(),
            arrayOf(date)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val userName = cursor.getString(0)
                val choreTitle = cursor.getString(1)
                completedMap.getOrPut(userName) { mutableListOf() }.add(choreTitle)
            }
        }

        return buildString {
            append(date)
            append("\n\n")
            completedMap.forEach { (name, chores) ->
                append(name)
                append("：")
                append(if (chores.isEmpty()) "沒有完成紀錄" else chores.joinToString("、"))
                append("\n")
            }
        }.trim()
    }

    fun claimChore(choreId: Long, userId: Long): Boolean {
        syncHouseholdState()
        val values = ContentValues().apply {
            put("assignedUserId", userId)
        }
        val updatedRows = writableDatabase.update(
            TABLE_DAILY_CHORES,
            values,
            "id = ? AND isDone = 0",
            arrayOf(choreId.toString())
        )
        return updatedRows > 0
    }

    fun markChoreDone(choreId: Long, userId: Long): Boolean {
        syncHouseholdState()
        val now = Calendar.getInstance()
        val today = formatDate(now)
        var completed = false

        writableDatabase.beginTransaction()
        try {
            val context = getCompletionContext(writableDatabase, choreId)
            if (context != null && !context.isDone && context.assignedUserId == userId) {
                val choreValues = ContentValues().apply {
                    put("isDone", 1)
                    put("completedByUserId", userId)
                }

                val isAfterSettlementToday =
                    context.choreDate == today && now.get(Calendar.HOUR_OF_DAY) >= SETTLEMENT_HOUR

                if (isAfterSettlementToday && context.penaltyApplied && !context.penaltyRecovered && context.penaltyUserId == userId) {
                    choreValues.put("penaltyRecovered", 1)
                }
                if (isAfterSettlementToday && context.isDedicated && context.originalOwnerUserId != null && context.originalOwnerUserId != userId) {
                    choreValues.put("extraBonusApplied", 1)
                }

                val updatedRows = writableDatabase.update(
                    TABLE_DAILY_CHORES,
                    choreValues,
                    "id = ? AND assignedUserId = ? AND isDone = 0",
                    arrayOf(choreId.toString(), userId.toString())
                )

                if (updatedRows > 0) {
                    var delta = COMPLETE_REWARD_SCORE
                    if (isAfterSettlementToday && context.penaltyApplied && !context.penaltyRecovered && context.penaltyUserId == userId) {
                        delta += MISSED_CHORE_PENALTY
                    }
                    if (isAfterSettlementToday && context.isDedicated && context.originalOwnerUserId != null && context.originalOwnerUserId != userId) {
                        delta += DEDICATED_HELP_BONUS_AFTER_22
                    }
                    updateUserScore(writableDatabase, userId, delta)
                    completed = true
                }
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }

        return completed
    }

    fun adjustUserScore(userId: Long, delta: Int) {
        updateUserScore(writableDatabase, userId, delta)
    }

    private fun getChoresForDate(date: String, isDone: Boolean): List<Chore> {
        val chores = mutableListOf<Chore>()
        readableDatabase.rawQuery(
            """
            SELECT dc.id,
                   ct.title,
                   dc.choreDate,
                   ct.responsibleUserId,
                   owner.name,
                   dc.assignedUserId,
                   assignee.name,
                   ct.isDedicated,
                   dc.isDone,
                   dc.penaltyApplied,
                   dc.penaltyUserId
            FROM $TABLE_DAILY_CHORES dc
            INNER JOIN $TABLE_CHORE_TEMPLATES ct ON ct.id = dc.templateId
            LEFT JOIN $TABLE_USERS owner ON owner.id = ct.responsibleUserId
            LEFT JOIN $TABLE_USERS assignee ON assignee.id = dc.assignedUserId
            WHERE dc.choreDate = ? AND dc.isDone = ?
            ORDER BY CASE WHEN dc.assignedUserId IS NULL THEN 1 ELSE 0 END, ct.title COLLATE NOCASE ASC
            """.trimIndent(),
            arrayOf(date, if (isDone) "1" else "0")
        ).use { cursor ->
            while (cursor.moveToNext()) {
                chores.add(
                    Chore(
                        id = cursor.getLong(0),
                        title = cursor.getString(1),
                        choreDate = cursor.getString(2),
                        originalOwnerUserId = if (cursor.isNull(3)) null else cursor.getLong(3),
                        originalOwnerUserName = cursor.getString(4),
                        assignedUserId = if (cursor.isNull(5)) null else cursor.getLong(5),
                        assignedUserName = cursor.getString(6),
                        isDedicated = cursor.getInt(7) == 1,
                        isDone = cursor.getInt(8) == 1,
                        penaltyApplied = cursor.getInt(9) == 1,
                        penaltyUserId = if (cursor.isNull(10)) null else cursor.getLong(10)
                    )
                )
            }
        }
        return chores
    }

    private fun ensureDailyChoresForDate(db: SQLiteDatabase, date: String) {
        db.rawQuery(
            """
            SELECT ct.id, ct.responsibleUserId, ct.isDedicated
            FROM $TABLE_CHORE_TEMPLATES ct
            LEFT JOIN $TABLE_DAILY_CHORES dc
                ON dc.templateId = ct.id AND dc.choreDate = ?
            WHERE dc.id IS NULL
            """.trimIndent(),
            arrayOf(date)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val templateId = cursor.getLong(0)
                val responsibleUserId = if (cursor.isNull(1)) null else cursor.getLong(1)
                val isDedicated = cursor.getInt(2) == 1
                val values = ContentValues().apply {
                    put("templateId", templateId)
                    put("choreDate", date)
                    if (isDedicated && responsibleUserId != null) {
                        put("assignedUserId", responsibleUserId)
                    } else {
                        putNull("assignedUserId")
                    }
                    put("isDone", 0)
                    put("penaltyApplied", 0)
                    put("penaltyRecovered", 0)
                    put("extraBonusApplied", 0)
                }
                db.insert(TABLE_DAILY_CHORES, null, values)
            }
        }
    }

    private fun processNightlySettlement(db: SQLiteDatabase, date: String) {
        val penaltyTargets = mutableListOf<Pair<Long, Long>>()

        db.rawQuery(
            """
            SELECT dc.id, ct.responsibleUserId, ct.isDedicated, dc.assignedUserId
            FROM $TABLE_DAILY_CHORES dc
            INNER JOIN $TABLE_CHORE_TEMPLATES ct ON ct.id = dc.templateId
            WHERE dc.choreDate = ? AND dc.isDone = 0 AND dc.penaltyApplied = 0
            """.trimIndent(),
            arrayOf(date)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val dailyChoreId = cursor.getLong(0)
                val originalOwnerId = if (cursor.isNull(1)) null else cursor.getLong(1)
                val isDedicated = cursor.getInt(2) == 1
                val assignedUserId = if (cursor.isNull(3)) null else cursor.getLong(3)

                val penaltyUserId = when {
                    !isDedicated -> null
                    assignedUserId != null -> assignedUserId
                    else -> originalOwnerId
                }

                val values = ContentValues().apply {
                    put("penaltyApplied", 1)
                    if (penaltyUserId == null) {
                        putNull("penaltyUserId")
                    } else {
                        put("penaltyUserId", penaltyUserId)
                    }
                }
                db.update(TABLE_DAILY_CHORES, values, "id = ?", arrayOf(dailyChoreId.toString()))

                if (penaltyUserId != null) {
                    penaltyTargets.add(dailyChoreId to penaltyUserId)
                }
            }
        }

        penaltyTargets.forEach { (_, userId) ->
            updateUserScore(db, userId, -MISSED_CHORE_PENALTY)
        }
    }

    private fun getCompletionContext(db: SQLiteDatabase, choreId: Long): CompletionContext? {
        db.rawQuery(
            """
            SELECT dc.choreDate,
                   dc.assignedUserId,
                   dc.isDone,
                   dc.penaltyApplied,
                   dc.penaltyUserId,
                   dc.penaltyRecovered,
                   ct.responsibleUserId,
                   ct.isDedicated
            FROM $TABLE_DAILY_CHORES dc
            INNER JOIN $TABLE_CHORE_TEMPLATES ct ON ct.id = dc.templateId
            WHERE dc.id = ?
            """.trimIndent(),
            arrayOf(choreId.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) {
                CompletionContext(
                    choreDate = cursor.getString(0),
                    assignedUserId = if (cursor.isNull(1)) null else cursor.getLong(1),
                    isDone = cursor.getInt(2) == 1,
                    penaltyApplied = cursor.getInt(3) == 1,
                    penaltyUserId = if (cursor.isNull(4)) null else cursor.getLong(4),
                    penaltyRecovered = cursor.getInt(5) == 1,
                    originalOwnerUserId = if (cursor.isNull(6)) null else cursor.getLong(6),
                    isDedicated = cursor.getInt(7) == 1
                )
            } else {
                null
            }
        }
    }

    private fun resetMonthlyDataIfNeeded(now: Calendar) {
        if (now.get(Calendar.DAY_OF_MONTH) != RESET_DAY_OF_MONTH) {
            return
        }

        val resetKey = "${now.get(Calendar.YEAR)}-${now.get(Calendar.MONTH) + 1}"
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_RESET_MONTH, null) == resetKey) {
            return
        }

        writableDatabase.beginTransaction()
        try {
            writableDatabase.execSQL("UPDATE $TABLE_USERS SET score = 0")
            writableDatabase.delete(TABLE_DAILY_CHORES, null, null)
            ensureDailyChoresForDate(writableDatabase, formatDate(now))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }

        prefs.edit().putString(KEY_LAST_RESET_MONTH, resetKey).apply()
    }

    private fun seedUsers(db: SQLiteDatabase): Map<String, Long> {
        val userIds = linkedMapOf<String, Long>()
        DEFAULT_USERS.forEach { userName ->
            val values = ContentValues().apply {
                put("name", userName)
                put("score", 100)
            }
            val insertedId = db.insert(TABLE_USERS, null, values)
            userIds[userName] = insertedId
        }
        return userIds
    }

    private fun seedChoreTemplates(db: SQLiteDatabase, userIds: Map<String, Long>) {
        INITIAL_TEMPLATES.forEach { template ->
            val values = ContentValues().apply {
                put("title", template.title)
                put("isDedicated", if (template.responsibleUserName == null) 0 else 1)
                if (template.responsibleUserName == null) {
                    putNull("responsibleUserId")
                } else {
                    put("responsibleUserId", userIds[template.responsibleUserName])
                }
            }
            db.insert(TABLE_CHORE_TEMPLATES, null, values)
        }
    }

    private fun updateUserScore(db: SQLiteDatabase, userId: Long, delta: Int) {
        db.execSQL(
            """
            UPDATE $TABLE_USERS
            SET score = score + ?
            WHERE id = ?
            """.trimIndent(),
            arrayOf(delta, userId)
        )
    }

    private fun todayString(): String = formatDate(Calendar.getInstance())

    private fun formatDate(calendar: Calendar): String = dateFormatter.format(calendar.time)

    private data class InitialTemplate(
        val title: String,
        val responsibleUserName: String?
    )

    private data class CompletionContext(
        val choreDate: String,
        val assignedUserId: Long?,
        val isDone: Boolean,
        val penaltyApplied: Boolean,
        val penaltyUserId: Long?,
        val penaltyRecovered: Boolean,
        val originalOwnerUserId: Long?,
        val isDedicated: Boolean
    )

    companion object {
        private const val DATABASE_NAME = "household.db"
        private const val DATABASE_VERSION = 3
        private const val TABLE_USERS = "Users"
        private const val TABLE_CHORE_TEMPLATES = "ChoreTemplates"
        private const val TABLE_DAILY_CHORES = "DailyChores"
        private const val PREFS_NAME = "household_prefs"
        private const val KEY_LAST_RESET_MONTH = "last_reset_month"
        private const val RESET_DAY_OF_MONTH = 30
        private const val SETTLEMENT_HOUR = 22
        const val MISSED_CHORE_PENALTY = 10
        const val COMPLETE_REWARD_SCORE = 10
        const val DEDICATED_HELP_BONUS_AFTER_22 = 5

        private val DEFAULT_USERS = listOf("小明", "小華", "媽媽", "爸爸")
        private val INITIAL_TEMPLATES = listOf(
            InitialTemplate("掃地", "小明"),
            InitialTemplate("洗碗", "小華"),
            InitialTemplate("曬衣服", "媽媽"),
            InitialTemplate("倒垃圾", "爸爸"),
            InitialTemplate("拖地", null),
            InitialTemplate("擦桌子", null),
            InitialTemplate("整理客廳", null),
            InitialTemplate("清洗浴室", null),
            InitialTemplate("摺衣服", null),
            InitialTemplate("整理鞋櫃", null)
        )
    }
}