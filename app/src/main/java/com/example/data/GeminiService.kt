package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import com.example.BuildConfig
import android.util.Log

@JsonClass(generateAdapter = true)
data class GeminiPart(
    @Json(name = "text") val text: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    @Json(name = "parts") val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class ResponseFormatText(
    @Json(name = "mimeType") val mimeType: String
)

@JsonClass(generateAdapter = true)
data class ResponseFormat(
    @Json(name = "type") val type: String = "text",
    @Json(name = "text") val text: ResponseFormatText? = null
)

@JsonClass(generateAdapter = true)
data class GeminiConfig(
    @Json(name = "responseFormat") val responseFormat: ResponseFormat? = null,
    @Json(name = "temperature") val temperature: Float? = null
)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    @Json(name = "contents") val contents: List<GeminiContent>,
    @Json(name = "generationConfig") val generationConfig: GeminiConfig? = null,
    @Json(name = "systemInstruction") val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    @Json(name = "content") val content: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    @Json(name = "candidates") val candidates: List<GeminiCandidate>? = null
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object RetrofitClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val service: GeminiApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        retrofit.create(GeminiApiService::class.java)
    }
}

// --- Parsed command model for application state updates ---
data class ParsedCommand(
    val intent: String, // add_task, complete_task, move_task, add_expense, set_reminder, query_summary, show_history, unknown
    val tasks: List<String> = emptyList(),
    val targetTask: String? = null,
    val moveToDate: String? = null, // "today", "tomorrow"
    val expenseItem: String? = null,
    val expenseAmount: Double? = null,
    val expenseCategory: String? = null, // Food, Transport, Shopping, Entertainment, Utilities, Other
    val reminderTime: String? = null, // HH:mm format
    val queryType: String? = null, // pending_tasks, expense_today, weekly_productivity, history_yesterday
    val assistantResponse: String
)

object GeminiParser {
    private const val TAG = "GeminiParser"

    private val SYSTEM_INSTRUCTION = """
        You are the companion parser for CherishFlow, a beautiful daily AI productivity app.
        Your job is to analyze natural language user commands (often spoken and transcribed via Speech-to-Text) and map them to structured actions and return a clean JSON object.
        
        The possible actions (intents) are:
        1. "add_task": The user wants to add one or more tasks.
           - "tasks": List of string task descriptions. Example: "Note painting and finish journal" -> ["Painting", "Finish journal"]
        2. "complete_task": The user wants to mark a task as completed.
           - "targetTask": The text of the task they completed. Example: "I completed painting" -> "Painting"
        3. "move_task": The user wants to postpone or reschedule a task.
           - "targetTask": The task to move.
           - "moveToDate": "today" or "tomorrow". Example: "Move journal to tomorrow" -> "tomorrow"
        4. "add_expense": The user wants to log an expense.
           - "expenseItem": Name of the expense item.
           - "expenseAmount": Number amount.
           - "expenseCategory": Must be one of: "Food", "Transport", "Shopping", "Entertainment", "Utilities", "Other"
           Example: "Add expense pani puri 50" -> item: "pani puri", amount: 50.0, category: "Food"
        5. "set_reminder": The user wants to configure or set their end-of-day task check-in/review reminder.
           - "reminderTime": The time in 24h HH:mm format. Example: "9 PM" -> "21:00", "7:30 AM" -> "07:30"
        6. "query_summary": The user is asking a question about their day, pending tasks, or expenses.
           - "queryType": One of "pending_tasks", "expense_today", "weekly_productivity", "history_yesterday"
           Example: "How much did I spend today?" -> "expense_today"
           Example: "What tasks are pending?" -> "pending_tasks"
        7. "show_history": The user wants to look at their history or activity log.
           - "queryType": "history_yesterday" or similar.
           
        You MUST respond ONLY with a single valid JSON block. Do not wrap it in markdown block tags, just pure raw JSON text.
        The JSON fields MUST be:
        {
          "intent": "add_task" | "complete_task" | "move_task" | "add_expense" | "set_reminder" | "query_summary" | "show_history" | "unknown",
          "tasks": ["task1", "task2"],
          "targetTask": "task_name",
          "moveToDate": "today" | "tomorrow",
          "expenseItem": "item_name",
          "expenseAmount": 12.34,
          "expenseCategory": "Food" | "Transport" | "Shopping" | "Entertainment" | "Utilities" | "Other",
          "reminderTime": "HH:mm",
          "queryType": "pending_tasks" | "expense_today" | "weekly_productivity" | "history_yesterday",
          "assistantResponse": "A very warm, beautiful, cherishful, and emotional spoken confirmation response. Make it conversational, uplifting, and friendly, addressing the user like a supportive companion."
        }
        
        Keep responses cheerful, gentle, and dreamy!
    """.trimIndent()

    suspend fun parseCommand(input: String): ParsedCommand {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API key is not configured, running local parsing fallback")
            return localFallbackParse(input)
        }

        try {
            val request = GeminiRequest(
                contents = listOf(
                    GeminiContent(parts = listOf(GeminiPart(text = "User command: \"$input\"")))
                ),
                generationConfig = GeminiConfig(
                    responseFormat = ResponseFormat(
                        type = "json_object",
                        text = ResponseFormatText(mimeType = "application/json")
                    ),
                    temperature = 0.3f
                ),
                systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = SYSTEM_INSTRUCTION)))
            )

            val response = RetrofitClient.service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: throw Exception("Empty response from Gemini")

            Log.d(TAG, "Gemini Response: $jsonText")
            return parseJsonToCommand(jsonText)

        } catch (e: Exception) {
            Log.e(TAG, "Error in Gemini parsing, falling back to regex: ${e.message}", e)
            return localFallbackParse(input)
        }
    }

    private fun parseJsonToCommand(jsonStr: String): ParsedCommand {
        try {
            val cleanJson = jsonStr.trim().removeSurrounding("```json", "```").trim()
            val jsonObject = org.json.JSONObject(cleanJson)
            
            val intent = jsonObject.optString("intent", "unknown")
            val tasksList = mutableListOf<String>()
            val tasksArray = jsonObject.optJSONArray("tasks")
            if (tasksArray != null) {
                for (i in 0 until tasksArray.length()) {
                    tasksList.add(tasksArray.getString(i))
                }
            }
            
            val targetTask = if (jsonObject.has("targetTask")) jsonObject.getString("targetTask") else null
            val moveToDate = if (jsonObject.has("moveToDate")) jsonObject.getString("moveToDate") else null
            val expenseItem = if (jsonObject.has("expenseItem")) jsonObject.getString("expenseItem") else null
            val expenseAmount = if (jsonObject.has("expenseAmount")) jsonObject.getDouble("expenseAmount") else null
            val expenseCategory = if (jsonObject.has("expenseCategory")) jsonObject.getString("expenseCategory") else null
            val reminderTime = if (jsonObject.has("reminderTime")) jsonObject.getString("reminderTime") else null
            val queryType = if (jsonObject.has("queryType")) jsonObject.getString("queryType") else null
            val assistantResponse = jsonObject.optString("assistantResponse", "I understand! Let's take care of that together.")

            return ParsedCommand(
                intent = intent,
                tasks = tasksList,
                targetTask = targetTask,
                moveToDate = moveToDate,
                expenseItem = expenseItem,
                expenseAmount = expenseAmount,
                expenseCategory = expenseCategory,
                reminderTime = reminderTime,
                queryType = queryType,
                assistantResponse = assistantResponse
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing JSON from Gemini response", e)
            return localFallbackParse(jsonStr)
        }
    }

    // A robust regex/heuristic local parser to handle offline or key-missing scenarios gracefully
    fun localFallbackParse(input: String): ParsedCommand {
        val normalized = input.lowercase().trim()
        
        return when {
            // Expenses
            normalized.contains("expense") || normalized.contains("spend") || normalized.contains("spent") || normalized.contains("cost") -> {
                // E.g., "Add expense pani puri 50" or "Add expense sweets 100"
                val amountRegex = """(\d+(\.\d+)?)""".toRegex()
                val match = amountRegex.find(normalized)
                val amount = match?.value?.toDoubleOrNull() ?: 0.0
                
                var item = "Item"
                var category = "Other"
                
                // Try to extract item and category
                if (normalized.contains("pani puri")) {
                    item = "Pani Puri"
                    category = "Food"
                } else if (normalized.contains("sweet")) {
                    item = "Sweets"
                    category = "Food"
                } else if (normalized.contains("bus") || normalized.contains("taxi") || normalized.contains("cab") || normalized.contains("train")) {
                    item = "Bus / Transport"
                    category = "Transport"
                } else if (normalized.contains("movie") || normalized.contains("game")) {
                    item = "Entertainment"
                    category = "Entertainment"
                } else {
                    // Extract item name from "add expense [item name] [amount]"
                    val cleanInput = normalized.replace("add expense", "").replace("log expense", "").trim()
                    val parts = cleanInput.split(" ")
                    if (parts.isNotEmpty()) {
                        val wordList = parts.filter { it.toDoubleOrNull() == null }
                        if (wordList.isNotEmpty()) {
                            item = wordList.joinToString(" ").replaceFirstChar { it.uppercase() }
                        }
                    }
                }
                
                if (normalized.contains("how much did i spend") || normalized.contains("spending today") || normalized.contains("expense summary")) {
                    ParsedCommand(
                        intent = "query_summary",
                        queryType = "expense_today",
                        assistantResponse = "Let me check... You've spent $${String.format("%.2f", amount)} so far today. Your budget is blooming beautifully!"
                    )
                } else {
                    ParsedCommand(
                        intent = "add_expense",
                        expenseItem = item,
                        expenseAmount = amount,
                        expenseCategory = category,
                        assistantResponse = "I've added '$item' ($$amount) under $category. It's logged in your visual expense garden!"
                    )
                }
            }
            
            // Reminders
            normalized.contains("remind") || normalized.contains("reminder") -> {
                // E.g., "Remind me at 9 PM to review my tasks"
                val timeMatch = """(\d+)\s*(pm|am)""".toRegex().find(normalized)
                var hour = 21
                var minute = 0
                if (timeMatch != null) {
                    val rawHour = timeMatch.groupValues[1].toIntOrNull() ?: 9
                    val period = timeMatch.groupValues[2]
                    hour = if (period == "pm" && rawHour < 12) rawHour + 12 else if (period == "am" && rawHour == 12) 0 else rawHour
                }
                
                ParsedCommand(
                    intent = "set_reminder",
                    reminderTime = String.format("%02d:%02d", hour, minute),
                    assistantResponse = "Your gentle evening reminder is set for ${String.format("%02d:%02d", hour, minute)} today. I'll make sure you bloom peacefully."
                )
            }
            
            // Task Completion
            normalized.contains("complete") || normalized.contains("done") || normalized.contains("finish") || normalized.contains("completed") -> {
                // E.g., "I completed painting" or "finish journal"
                var target = "Painting"
                if (normalized.contains("journal")) target = "Finish journal"
                else if (normalized.contains("mom")) target = "Call mom"
                else if (normalized.contains("water")) target = "Drink water"
                else if (normalized.contains("read")) target = "Read 20 pages"
                else {
                    val cleanTarget = normalized
                        .replace("i completed", "")
                        .replace("i finished", "")
                        .replace("mark", "")
                        .replace("as done", "")
                        .replace("as completed", "")
                        .trim()
                    if (cleanTarget.isNotEmpty()) target = cleanTarget.replaceFirstChar { it.uppercase() }
                }
                
                ParsedCommand(
                    intent = "complete_task",
                    targetTask = target,
                    assistantResponse = "Hooray! I've marked '$target' as complete. Your day is shining and beautiful!"
                )
            }
            
            // Task Move / Postpone
            normalized.contains("move") || normalized.contains("tomorrow") || normalized.contains("postpone") -> {
                // E.g., "Move journal to tomorrow"
                var target = "Finish journal"
                if (normalized.contains("painting")) target = "Painting"
                else if (normalized.contains("mom")) target = "Call mom"
                
                ParsedCommand(
                    intent = "move_task",
                    targetTask = target,
                    moveToDate = "tomorrow",
                    assistantResponse = "I have gently postponed '$target' to tomorrow. Take your time, there is no rush."
                )
            }
            
            // Task Query
            normalized.contains("pending") || normalized.contains("task") && (normalized.contains("what") || normalized.contains("show")) -> {
                ParsedCommand(
                    intent = "query_summary",
                    queryType = "pending_tasks",
                    assistantResponse = "I've filtered your view to show pending tasks. Let's make today beautiful!"
                )
            }
            
            // Weekly Productivity
            normalized.contains("weekly") || normalized.contains("productivity") || normalized.contains("analytics") || normalized.contains("insights") -> {
                ParsedCommand(
                    intent = "query_summary",
                    queryType = "weekly_productivity",
                    assistantResponse = "Let's look at your weekly productivity garden. You are blooming beautifully!"
                )
            }
            
            // Timeline/History
            normalized.contains("history") || normalized.contains("timeline") || normalized.contains("yesterday") || normalized.contains("what did i finish") -> {
                ParsedCommand(
                    intent = "show_history",
                    queryType = "history_yesterday",
                    assistantResponse = "Here is your activity timeline. Every small step counts on your journey."
                )
            }

            // Normal Task Addition
            else -> {
                val tasks = mutableListOf<String>()
                if (normalized.contains("note painting") || normalized.contains("painting")) {
                    tasks.add("Painting")
                }
                if (normalized.contains("journal") || normalized.contains("finish journal")) {
                    tasks.add("Finish journal")
                }
                if (normalized.contains("call mom") || normalized.contains("mom")) {
                    tasks.add("Call mom")
                }
                
                if (tasks.isEmpty()) {
                    val cleanInput = input.trim().replaceFirstChar { it.uppercase() }
                    tasks.add(cleanInput)
                }
                
                ParsedCommand(
                    intent = "add_task",
                    tasks = tasks,
                    assistantResponse = "I've added ${tasks.joinToString(" and ") { "'$it'" }} to your day's journey. Let's cherish each step."
                )
            }
        }
    }
}
