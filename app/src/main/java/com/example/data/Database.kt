package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- Entities ---

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val text: String,
    val createdTime: Long = System.currentTimeMillis(),
    val completedTime: Long? = null,
    val isCompleted: Boolean = false,
    val dueDate: Long = getStartOfDayTimestamp() // Midnight timestamp of due date
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val item: String,
    val amount: Double,
    val category: String, // e.g. Food, Transport, Shopping, Entertainment, Utilities, Other
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "timeline_logs")
data class TimelineLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: String, // ADD_TASK, COMPLETE_TASK, ADD_EXPENSE, MOVE_TASK, SET_REMINDER
    val description: String
)

@Entity(tableName = "reminder_settings")
data class ReminderSetting(
    @PrimaryKey val id: Int = 1,
    val hour: Int = 21, // 9 PM
    val minute: Int = 0,
    val enabled: Boolean = true,
    val reminderText: String = "Review your tasks for today!"
)

// --- Helper for Midnight Timestamp ---
fun getStartOfDayTimestamp(offsetDays: Int = 0): Long {
    val calendar = java.util.Calendar.getInstance()
    calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
    calendar.set(java.util.Calendar.MINUTE, 0)
    calendar.set(java.util.Calendar.SECOND, 0)
    calendar.set(java.util.Calendar.MILLISECOND, 0)
    if (offsetDays != 0) {
        calendar.add(java.util.Calendar.DAY_OF_YEAR, offsetDays)
    }
    return calendar.timeInMillis
}

// --- DAOs ---

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdTime DESC")
    fun getAllTasksFlow(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE dueDate = :dayTimestamp ORDER BY createdTime DESC")
    fun getTasksForDayFlow(dayTimestamp: Long): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 ORDER BY createdTime DESC")
    fun getPendingTasksFlow(): Flow<List<Task>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task): Long

    @Update
    suspend fun updateTask(task: Task)

    @Query("SELECT * FROM tasks WHERE text LIKE :textLimit LIMIT 1")
    suspend fun findTaskByText(textLimit: String): Task?

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Int)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY timestamp DESC")
    fun getAllExpensesFlow(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getExpensesForRangeFlow(startTime: Long, endTime: Long): Flow<List<Expense>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Int)
}

@Dao
interface TimelineLogDao {
    @Query("SELECT * FROM timeline_logs ORDER BY timestamp DESC")
    fun getAllLogsFlow(): Flow<List<TimelineLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: TimelineLog): Long

    @Query("DELETE FROM timeline_logs")
    suspend fun clearAllLogs()
}

@Dao
interface ReminderSettingDao {
    @Query("SELECT * FROM reminder_settings WHERE id = 1 LIMIT 1")
    fun getReminderSettingFlow(): Flow<ReminderSetting?>

    @Query("SELECT * FROM reminder_settings WHERE id = 1 LIMIT 1")
    suspend fun getReminderSetting(): ReminderSetting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReminderSetting(setting: ReminderSetting)
}

// --- Database ---

@Database(
    entities = [Task::class, Expense::class, TimelineLog::class, ReminderSetting::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun timelineLogDao(): TimelineLogDao
    abstract fun reminderSettingDao(): ReminderSettingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cherishflow_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// --- Repository ---

class AppRepository(private val db: AppDatabase) {
    val taskDao = db.taskDao()
    val expenseDao = db.expenseDao()
    val timelineLogDao = db.timelineLogDao()
    val reminderSettingDao = db.reminderSettingDao()

    // Task operations
    fun getAllTasks() = taskDao.getAllTasksFlow()
    fun getTasksForDay(dayTimestamp: Long) = taskDao.getTasksForDayFlow(dayTimestamp)
    fun getPendingTasks() = taskDao.getPendingTasksFlow()

    suspend fun insertTask(task: Task): Long {
        val id = taskDao.insertTask(task)
        insertLog("ADD_TASK", "Added task: '${task.text}'")
        return id
    }

    suspend fun completeTask(task: Task) {
        val updatedTask = task.copy(isCompleted = true, completedTime = System.currentTimeMillis())
        taskDao.updateTask(updatedTask)
        insertLog("COMPLETE_TASK", "Completed task: '${task.text}'")
    }

    suspend fun uncompleteTask(task: Task) {
        val updatedTask = task.copy(isCompleted = false, completedTime = null)
        taskDao.updateTask(updatedTask)
        insertLog("COMPLETE_TASK", "Reopened task: '${task.text}'")
    }

    suspend fun moveTask(task: Task, targetDueDate: Long, label: String) {
        val updatedTask = task.copy(dueDate = targetDueDate)
        taskDao.updateTask(updatedTask)
        insertLog("MOVE_TASK", "Moved task '${task.text}' to $label")
    }

    suspend fun findTaskByText(text: String): Task? {
        return taskDao.findTaskByText("%$text%")
    }

    suspend fun deleteTask(id: Int) {
        taskDao.deleteTaskById(id)
    }

    // Expense operations
    fun getAllExpenses() = expenseDao.getAllExpensesFlow()
    fun getExpensesForRange(start: Long, end: Long) = expenseDao.getExpensesForRangeFlow(start, end)

    suspend fun insertExpense(expense: Expense): Long {
        val id = expenseDao.insertExpense(expense)
        insertLog("ADD_EXPENSE", "Logged expense: '${expense.item}' of $${String.format("%.2f", expense.amount)} in ${expense.category}")
        return id
    }

    suspend fun deleteExpense(id: Int) {
        expenseDao.deleteExpenseById(id)
    }

    // Timeline Log operations
    fun getAllLogs() = timelineLogDao.getAllLogsFlow()

    suspend fun insertLog(actionType: String, description: String) {
        timelineLogDao.insertLog(TimelineLog(actionType = actionType, description = description))
    }

    // Reminder operations
    fun getReminderSetting() = reminderSettingDao.getReminderSettingFlow()
    suspend fun saveReminderSetting(setting: ReminderSetting) {
        reminderSettingDao.saveReminderSetting(setting)
        insertLog("SET_REMINDER", "Updated reminder check-in setting to ${String.format("%02d:%02d", setting.hour, setting.minute)}")
    }
}
