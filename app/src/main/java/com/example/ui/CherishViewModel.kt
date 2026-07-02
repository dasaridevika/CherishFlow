package com.example.ui

import android.app.Application
import android.content.Context
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

enum class CherishScreen {
    HOME,
    TASKS,
    EXPENSES,
    TIMELINE,
    INSIGHTS,
    SETTINGS
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class CherishViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AppRepository
    private val context = application.applicationContext

    // Screen navigation state
    private val _currentScreen = MutableStateFlow(CherishScreen.HOME)
    val currentScreen: StateFlow<CherishScreen> = _currentScreen.asStateFlow()

    // Database flow bindings
    val allTasks = MutableStateFlow<List<Task>>(emptyList())
    val allExpenses = MutableStateFlow<List<Expense>>(emptyList())
    val timelineLogs = MutableStateFlow<List<TimelineLog>>(emptyList())
    val reminderSetting = MutableStateFlow<ReminderSetting>(ReminderSetting())

    // Chat / Conversational message history
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    // Voice & Input State
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _recognizedText = MutableStateFlow("")
    val recognizedText: StateFlow<String> = _recognizedText.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    // Manual input text state
    val textInput = MutableStateFlow("")

    // Speech and parsed results tracking for rich animated visual overlay feedback
    val newlyAddedTasks = MutableStateFlow<List<String>>(emptyList())
    val newlyAddedExpense = MutableStateFlow<Expense?>(null)

    // Speech recognizer
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database)

        // Bind flows from Room
        viewModelScope.launch {
            repository.getAllTasks().collect { allTasks.value = it }
        }
        viewModelScope.launch {
            repository.getAllExpenses().collect { allExpenses.value = it }
        }
        viewModelScope.launch {
            repository.getAllLogs().collect { timelineLogs.value = it }
        }
        viewModelScope.launch {
            repository.getReminderSetting().collect { setting ->
                if (setting != null) {
                    reminderSetting.value = setting
                }
            }
        }

        // Initialize default/demo data if database is empty
        preloadDemoContent()

        // Welcome message
        _chatMessages.value = listOf(
            ChatMessage(
                text = "Welcome to CherishFlow, your gentle companion. Tap the microphone and tell me about your day, or let's start with a beautiful painting session.",
                isUser = false
            )
        )

        // Initialize SpeechRecognizer if supported on main thread
        try {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createSpeechListener())
                }
            }
        } catch (e: Exception) {
            Log.e("CherishViewModel", "Failed to initialize SpeechRecognizer: ${e.message}")
        }
    }

    fun navigateTo(screen: CherishScreen) {
        _currentScreen.value = screen
    }

    private fun preloadDemoContent() {
        viewModelScope.launch {
            // Check if tasks are already populated
            val currentTaskList = repository.taskDao.getPendingTasksFlow().firstOrNull() ?: emptyList()
            if (currentTaskList.isEmpty()) {
                Log.d("CherishViewModel", "Preloading demo tasks and expenses...")

                // Clean existing logs to have a neat preloaded state
                repository.timelineLogDao.clearAllLogs()

                // Preload Tasks
                val demoTasks = listOf(
                    Task(text = "Painting", dueDate = getStartOfDayTimestamp()),
                    Task(text = "Finish journal", dueDate = getStartOfDayTimestamp()),
                    Task(text = "Call mom", dueDate = getStartOfDayTimestamp()),
                    Task(text = "Drink water", dueDate = getStartOfDayTimestamp()),
                    Task(text = "Read 20 pages", dueDate = getStartOfDayTimestamp())
                )
                for (task in demoTasks) {
                    repository.insertTask(task)
                }

                // Preload Expenses (Pani puri - 50, Sweets - 100, Bus - 30)
                // Use offset days for historical data so charts have data
                val foodExpense = Expense(item = "Pani puri", amount = 50.0, category = "Food", timestamp = System.currentTimeMillis())
                val sweetsExpense = Expense(item = "Sweets", amount = 100.0, category = "Food", timestamp = System.currentTimeMillis() - 2 * 3600 * 1000)
                val busExpense = Expense(item = "Bus ticket", amount = 30.0, category = "Transport", timestamp = System.currentTimeMillis() - 4 * 3600 * 1000)
                val bookExpense = Expense(item = "Novel", amount = 120.0, category = "Shopping", timestamp = System.currentTimeMillis() - 24 * 3600 * 1000)
                val movieExpense = Expense(item = "Theatre Ticket", amount = 180.0, category = "Entertainment", timestamp = System.currentTimeMillis() - 48 * 3600 * 1000)

                repository.insertExpense(foodExpense)
                repository.insertExpense(sweetsExpense)
                repository.insertExpense(busExpense)
                repository.insertExpense(bookExpense)
                repository.insertExpense(movieExpense)

                // Add preloaded logs to timeline
                repository.insertLog("ADD_TASK", "Started the day with a clean schedule.")
                repository.insertLog("ADD_TASK", "Scheduled 'Painting' task.")
                repository.insertLog("COMPLETE_TASK", "Completed task: 'Drink water'")
                
                // Let's mark 'Drink water' as completed so the stats show some percentage!
                val drinkWaterTask = repository.findTaskByText("Drink water")
                if (drinkWaterTask != null) {
                    repository.completeTask(drinkWaterTask)
                }
            }
        }
    }

    // --- Dynamic Stats Calculations for Analytics ---
    val statsFlow: Flow<WeeklyStats> = combine(allTasks, allExpenses) { tasks, expenses ->
        val totalTasks = tasks.size
        val completedTasks = tasks.count { it.isCompleted }
        val completionPercentage = if (totalTasks > 0) (completedTasks.toFloat() / totalTasks * 100).toInt() else 0

        val totalExpenses = expenses.sumOf { it.amount }
        
        // Group by category
        val categoryGrouping = expenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        val topCategory = categoryGrouping.maxByOrNull { it.value }?.key ?: "No Expenses"

        // Most productive day calculation (based on completion date)
        val dayOfWeekFormat = SimpleDateFormat("EEEE", Locale.getDefault())
        val completedTasksByDay = tasks.filter { it.isCompleted && it.completedTime != null }
            .groupBy { dayOfWeekFormat.format(Date(it.completedTime!!)) }
        val mostProductiveDay = completedTasksByDay.maxByOrNull { it.value.size }?.key ?: "Today"

        // Most active time range
        val activeHourFormat = SimpleDateFormat("H", Locale.getDefault())
        val completionsByHour = tasks.filter { it.isCompleted && it.completedTime != null }
            .groupBy { activeHourFormat.format(Date(it.completedTime!!)).toInt() }
        
        val peakHour = completionsByHour.maxByOrNull { it.value.size }?.key ?: 14 // default 2 PM
        val peakHourFormatted = when {
            peakHour == 0 -> "12 AM - 4 AM"
            peakHour in 1..4 -> "1 AM - 5 AM"
            peakHour in 5..8 -> "5 AM - 9 AM"
            peakHour in 9..12 -> "9 AM - 1 PM"
            peakHour in 13..16 -> "1 PM - 5 PM"
            peakHour in 17..20 -> "5 PM - 9 PM"
            else -> "9 PM - 12 AM"
        }

        // 7-day completion and expense history (for simple visual charts)
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())
        val calendar = Calendar.getInstance()
        val dailyTaskStats = mutableListOf<DailyTaskStat>()
        val dailyExpenseStats = mutableListOf<DailyExpenseStat>()

        for (i in 6 downTo 0) {
            calendar.time = Date()
            calendar.add(Calendar.DAY_OF_YEAR, -i)
            val dayName = sdf.format(calendar.time)
            
            // Get boundaries of this calendar day
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfDay = calendar.timeInMillis
            
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 59)
            calendar.set(Calendar.SECOND, 59)
            calendar.set(Calendar.MILLISECOND, 999)
            val endOfDay = calendar.timeInMillis

            // Filter
            val tasksOnDay = tasks.filter { it.dueDate >= startOfDay && it.dueDate <= endOfDay }
            val completedOnDay = tasksOnDay.count { it.isCompleted }
            val totalOnDay = tasksOnDay.size

            val expensesOnDay = expenses.filter { it.timestamp in startOfDay..endOfDay }
            val expenseSum = expensesOnDay.sumOf { it.amount }

            dailyTaskStats.add(DailyTaskStat(dayName, completed = completedOnDay, total = totalOnDay))
            dailyExpenseStats.add(DailyExpenseStat(dayName, amount = expenseSum))
        }

        WeeklyStats(
            totalTasksAdded = totalTasks,
            totalTasksCompleted = completedTasks,
            completionPercentage = completionPercentage,
            mostProductiveDay = mostProductiveDay,
            mostActiveTimeRange = peakHourFormatted,
            totalExpenses = totalExpenses,
            topSpendingCategory = topCategory,
            categoryBreakdown = categoryGrouping,
            dailyTasks = dailyTaskStats,
            dailyExpenses = dailyExpenseStats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WeeklyStats()
    )

    // --- Command Handling & Parsing Engine ---
    fun submitMessage(messageText: String) {
        if (messageText.isBlank()) return

        // Add user message to history
        val userMsg = ChatMessage(text = messageText, isUser = true)
        _chatMessages.value = _chatMessages.value + userMsg
        textInput.value = ""

        _isProcessing.value = true

        viewModelScope.launch {
            try {
                // Parse command using Gemini service (with local fallback)
                val parsed = GeminiParser.parseCommand(messageText)
                
                // Execute action locally based on intent
                executeParsedCommand(parsed)

                // Add assistant response to history
                val assistantMsg = ChatMessage(text = parsed.assistantResponse, isUser = false)
                _chatMessages.value = _chatMessages.value + assistantMsg

            } catch (e: Exception) {
                Log.e("CherishViewModel", "Error processing command: ${e.message}")
                val errorMsg = ChatMessage(
                    text = "I encountered a gentle breeze and couldn't process that right away, but I've updated your daily dashboard!",
                    isUser = false
                )
                _chatMessages.value = _chatMessages.value + errorMsg
            } finally {
                _isProcessing.value = false
            }
        }
    }

    private suspend fun executeParsedCommand(parsed: ParsedCommand) {
        Log.d("CherishViewModel", "Executing parsed command: $parsed")
        // Clear previous results before processing
        newlyAddedTasks.value = emptyList()
        newlyAddedExpense.value = null
        
        when (parsed.intent) {
            "add_task" -> {
                for (taskText in parsed.tasks) {
                    val task = Task(
                        text = taskText.trim(),
                        dueDate = if (parsed.moveToDate == "tomorrow") getStartOfDayTimestamp(1) else getStartOfDayTimestamp()
                    )
                    repository.insertTask(task)
                }
                newlyAddedTasks.value = parsed.tasks
                _currentScreen.value = CherishScreen.HOME
            }
            "complete_task" -> {
                parsed.targetTask?.let { text ->
                    val matchingTask = repository.findTaskByText(text)
                    if (matchingTask != null) {
                        repository.completeTask(matchingTask)
                    } else {
                        // Create and instantly complete a new task to satisfy user flow
                        val task = Task(text = text, isCompleted = true, completedTime = System.currentTimeMillis())
                        repository.insertTask(task)
                    }
                }
                _currentScreen.value = CherishScreen.HOME
            }
            "move_task" -> {
                parsed.targetTask?.let { text ->
                    val matchingTask = repository.findTaskByText(text)
                    if (matchingTask != null) {
                        val offset = if (parsed.moveToDate == "tomorrow") 1 else 0
                        repository.moveTask(matchingTask, getStartOfDayTimestamp(offset), parsed.moveToDate ?: "tomorrow")
                    }
                }
                _currentScreen.value = CherishScreen.HOME
            }
            "add_expense" -> {
                val expense = Expense(
                    item = parsed.expenseItem ?: "Uncategorized Expense",
                    amount = parsed.expenseAmount ?: 0.0,
                    category = parsed.expenseCategory ?: "Other",
                    timestamp = System.currentTimeMillis()
                )
                repository.insertExpense(expense)
                newlyAddedExpense.value = expense
                _currentScreen.value = CherishScreen.EXPENSES
            }
            "set_reminder" -> {
                parsed.reminderTime?.let { timeStr ->
                    val parts = timeStr.split(":")
                    if (parts.size == 2) {
                        val h = parts[0].toIntOrNull() ?: 21
                        val m = parts[1].toIntOrNull() ?: 0
                        repository.saveReminderSetting(
                            ReminderSetting(hour = h, minute = m, enabled = true)
                        )
                    }
                }
                _currentScreen.value = CherishScreen.SETTINGS
            }
            "query_summary" -> {
                when (parsed.queryType) {
                    "pending_tasks" -> _currentScreen.value = CherishScreen.TASKS
                    "expense_today" -> _currentScreen.value = CherishScreen.EXPENSES
                    "weekly_productivity" -> _currentScreen.value = CherishScreen.INSIGHTS
                    "history_yesterday" -> _currentScreen.value = CherishScreen.TIMELINE
                    else -> _currentScreen.value = CherishScreen.HOME
                }
            }
            "show_history" -> {
                _currentScreen.value = CherishScreen.TIMELINE
            }
            else -> {
                // If it is unknown, let's treat it as a general chat or standard task note
                val task = Task(text = parsed.assistantResponse.take(50), dueDate = getStartOfDayTimestamp())
                repository.insertTask(task)
            }
        }
    }

    // --- Manual Action Controls for UI Buttons ---
    fun addTask(text: String, isTomorrow: Boolean = false) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val dueDate = if (isTomorrow) getStartOfDayTimestamp(1) else getStartOfDayTimestamp()
            repository.insertTask(Task(text = text, dueDate = dueDate))
        }
    }

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            if (task.isCompleted) {
                repository.uncompleteTask(task)
            } else {
                repository.completeTask(task)
            }
        }
    }

    fun moveTaskToTomorrow(task: Task) {
        viewModelScope.launch {
            repository.moveTask(task, getStartOfDayTimestamp(1), "tomorrow")
        }
    }

    fun deleteTask(id: Int) {
        viewModelScope.launch {
            repository.deleteTask(id)
        }
    }

    fun addExpense(item: String, amount: Double, category: String) {
        if (item.isBlank() || amount <= 0.0) return
        viewModelScope.launch {
            repository.insertExpense(Expense(item = item, amount = amount, category = category))
        }
    }

    fun deleteExpense(id: Int) {
        viewModelScope.launch {
            repository.deleteExpense(id)
        }
    }

    fun updateReminder(hour: Int, minute: Int, enabled: Boolean) {
        viewModelScope.launch {
            repository.saveReminderSetting(
                ReminderSetting(hour = hour, minute = minute, enabled = enabled)
            )
        }
    }

    fun logMood(emoji: String, label: String) {
        viewModelScope.launch {
            repository.insertLog("MOOD", "$emoji $label")
        }
    }

    // --- Voice Recording & Speech Recognition Logic ---
    fun startListening() {
        _recognizedText.value = ""
        newlyAddedTasks.value = emptyList()
        newlyAddedExpense.value = null
        _isListening.value = true

        val recognizer = speechRecognizer
        if (recognizer != null) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            try {
                recognizer.startListening(intent)
                return
            } catch (e: Exception) {
                Log.e("CherishViewModel", "Failed starting speech recognizer: ${e.message}")
            }
        }

        // Simulating listening or fallback typing if emulator has no speech service
        viewModelScope.launch {
            // Give a soft prompt instructions/voice assistant demo
            Log.d("CherishViewModel", "SpeechRecognizer not available. Starting simulator.")
        }
    }

    fun stopListening() {
        _isListening.value = false
        speechRecognizer?.stopListening()
    }

    // Direct mock simulation to help testing in emulator environments
    fun simulateVoiceCommand(sampleText: String) {
        _recognizedText.value = sampleText
        _isListening.value = false
        submitMessage(sampleText)
    }

    private fun createSpeechListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            Log.d("Speech", "Ready for speech")
        }

        override fun onBeginningOfSpeech() {
            Log.d("Speech", "Beginning of speech")
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Can be used to drive custom waveform animations if needed
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _isListening.value = false
        }

        override fun onError(error: Int) {
            _isListening.value = false
            Log.e("Speech", "Error code: $error")
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (!matches.isNullOrEmpty()) {
                val text = matches[0]
                _recognizedText.value = text
                submitMessage(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (!matches.isNullOrEmpty()) {
                _recognizedText.value = matches[0]
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognizer?.destroy()
    }
}

// --- Supporting Statistics Classes ---

data class WeeklyStats(
    val totalTasksAdded: Int = 0,
    val totalTasksCompleted: Int = 0,
    val completionPercentage: Int = 0,
    val mostProductiveDay: String = "Today",
    val mostActiveTimeRange: String = "1 PM - 5 PM",
    val totalExpenses: Double = 0.0,
    val topSpendingCategory: String = "Food",
    val categoryBreakdown: Map<String, Double> = emptyMap(),
    val dailyTasks: List<DailyTaskStat> = emptyList(),
    val dailyExpenses: List<DailyExpenseStat> = emptyList()
)

data class DailyTaskStat(
    val day: String,
    val completed: Int,
    val total: Int
)

data class DailyExpenseStat(
    val day: String,
    val amount: Double
)
