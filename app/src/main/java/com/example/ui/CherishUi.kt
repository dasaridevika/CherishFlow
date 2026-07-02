package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CherishFlowApp(
    viewModel: CherishViewModel,
    modifier: Modifier = Modifier,
    onRequestRecordAudioPermission: () -> Unit = {}
) {
    val currentScreen by viewModel.currentScreen.collectAsState(initial = CherishScreen.HOME)
    val isListening by viewModel.isListening.collectAsState(initial = false)
    val isProcessing by viewModel.isProcessing.collectAsState(initial = false)
    val chatMessages by viewModel.chatMessages.collectAsState(initial = emptyList())
    val recognizedText by viewModel.recognizedText.collectAsState(initial = "")
    val allTasks by viewModel.allTasks.collectAsState(initial = emptyList())
    val allExpenses by viewModel.allExpenses.collectAsState(initial = emptyList())
    val logs by viewModel.timelineLogs.collectAsState(initial = emptyList())
    val reminder by viewModel.reminderSetting.collectAsState(initial = ReminderSetting())
    val stats by viewModel.statsFlow.collectAsState(initial = WeeklyStats())

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPresetVoiceDialog by remember { mutableStateOf(false) }
    
    // Onboarding welcome state - defaults to true so they see Screen 1 first!
    var showWelcomeScreen by rememberSaveable { mutableStateOf(true) }

    // Floating micro-indicator snackbar when dynamic database changes happen
    LaunchedEffect(allTasks.size, allExpenses.size) {
        if (allTasks.isNotEmpty() || allExpenses.isNotEmpty()) {
            // Optional mini subtle visual feedback
        }
    }

    if (showWelcomeScreen) {
        WelcomeOnboardingScreen(onEnter = { showWelcomeScreen = false })
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {}, // Omitted global topBar to render highly-custom screen headers natively in each view
            bottomBar = {
                Column {
                    // Conversational assistant bubble (only shown for chat interactions if needed, else minimized)
                    AnimatedAssistantBubble(
                        chatMessages = chatMessages,
                        isProcessing = isProcessing,
                        isListening = isListening,
                        recognizedText = recognizedText,
                        onPresetTap = { showPresetVoiceDialog = true }
                    )

                    // Handmade, highly visual floating bottom bar matching the screenshot exactly
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(16.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .height(76.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            BottomNavItem(
                                selected = currentScreen == CherishScreen.HOME,
                                onClick = { viewModel.navigateTo(CherishScreen.HOME) },
                                icon = Icons.Rounded.CalendarToday,
                                label = "Today",
                                testTag = "nav_home"
                            )

                            BottomNavItem(
                                selected = currentScreen == CherishScreen.TASKS,
                                onClick = { viewModel.navigateTo(CherishScreen.TASKS) },
                                icon = Icons.Rounded.Checklist,
                                label = "Tasks",
                                testTag = "nav_tasks"
                            )

                            // Central Floating Mic FAB Button
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val infiniteTransition = rememberInfiniteTransition(label = "MicGlow")
                                val pulseScale by infiniteTransition.animateFloat(
                                    initialValue = 1f,
                                    targetValue = 1.3f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1400, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "PulseScale"
                                )
                                val pulseAlpha by infiniteTransition.animateFloat(
                                    initialValue = 0.4f,
                                    targetValue = 0f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1400, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "PulseAlpha"
                                )

                                if (isListening) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
                                            .background(Color(0xFF8E24AA).copy(alpha = pulseAlpha), CircleShape)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .shadow(8.dp, CircleShape)
                                        .background(
                                            brush = Brush.linearGradient(
                                                colors = listOf(Color(0xFFAB47BC), Color(0xFF7B1FA2))
                                            ),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onRequestRecordAudioPermission()
                                            viewModel.startListening()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Mic,
                                        contentDescription = "Voice Assistant",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            BottomNavItem(
                                selected = currentScreen == CherishScreen.EXPENSES,
                                onClick = { viewModel.navigateTo(CherishScreen.EXPENSES) },
                                icon = Icons.Rounded.AccountBalanceWallet,
                                label = "Expenses",
                                testTag = "nav_expenses"
                            )

                            BottomNavItem(
                                selected = currentScreen == CherishScreen.INSIGHTS,
                                onClick = { viewModel.navigateTo(CherishScreen.INSIGHTS) },
                                icon = Icons.Rounded.Leaderboard,
                                label = "Insights",
                                testTag = "nav_insights"
                            )

                            BottomNavItem(
                                selected = currentScreen == CherishScreen.SETTINGS,
                                onClick = { viewModel.navigateTo(CherishScreen.SETTINGS) },
                                icon = Icons.Rounded.MoreHoriz,
                                label = "More",
                                testTag = "nav_settings"
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                PeachAccent.copy(alpha = 0.08f),
                                SoftLavender.copy(alpha = 0.05f),
                                MaterialTheme.colorScheme.background
                            ),
                            radius = 2000f
                        )
                    )
            ) {
                // Render active screen
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) togetherWith
                        fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow))
                    },
                    label = "ScreenTransition"
                ) { target ->
                    when (target) {
                        CherishScreen.HOME -> HomeScreen(viewModel, stats, allTasks, allExpenses)
                        CherishScreen.TASKS -> TasksScreen(viewModel, allTasks)
                        CherishScreen.EXPENSES -> ExpensesScreen(viewModel, allExpenses)
                        CherishScreen.TIMELINE -> TimelineScreen(viewModel, logs)
                        CherishScreen.INSIGHTS -> InsightsScreen(viewModel, stats)
                        CherishScreen.SETTINGS -> SettingsScreen(viewModel, reminder)
                    }
                }
            }
        }

        // Immersive full-screen overlay for active Voice Assistant Listening session
        if (isListening) {
            ListeningOverlay(viewModel = viewModel, onClose = { viewModel.stopListening() })
        }
    }

    // Modal dialogue for Spoken Voice Command presets in emulator environment
    if (showPresetVoiceDialog) {
        AlertDialog(
            onDismissRequest = { showPresetVoiceDialog = false },
            title = {
                Text(
                    "Speakable Voice Presets",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = CoralPrimary
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Tap any phrase to simulate speaking it directly to your companion. This invokes the real Gemini API to parse and execute the command!",
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    val presets = listOf(
                        "Note painting, finish journal, and call mom today" to "Schedule tasks",
                        "I completed painting" to "Complete task",
                        "Move journal to tomorrow" to "Postpone task",
                        "Add expense pani puri 50" to "Log street food",
                        "Add expense sweets 100" to "Log dessert",
                        "How much did I spend today?" to "Query expenditure",
                        "What tasks are pending?" to "Filter pending",
                        "Show my weekly productivity" to "Open analytics",
                        "Remind me at 9 PM to review my tasks" to "Set reminder",
                        "What did I finish yesterday?" to "View logs"
                    )

                    presets.forEach { (phrase, desc) ->
                        Button(
                            onClick = {
                                viewModel.simulateVoiceCommand(phrase)
                                showPresetVoiceDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "\"$phrase\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        desc,
                                        style = MaterialTheme.typography.labelSmall.copy(color = CoralPrimary)
                                    )
                                }
                                Icon(
                                    Icons.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = CoralPrimary,
                                    modifier = Modifier.size(16.dp)
                               )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresetVoiceDialog = false }) {
                    Text("Close", color = CoralPrimary)
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

// --- Screens ---

@Composable
fun HomeScreen(
    viewModel: CherishViewModel,
    stats: WeeklyStats,
    tasks: List<Task>,
    expenses: List<Expense>
) {
    var newTaskText by remember { mutableStateOf("") }
    val todayStart = getStartOfDayTimestamp()
    val todayEnd = todayStart + 24 * 3600 * 1000 - 1
    val todayTasks = tasks.filter { it.dueDate in todayStart..todayEnd }
    val todayExpenses = expenses.filter { it.timestamp in todayStart..todayEnd }
    val reminder by viewModel.reminderSetting.collectAsState(initial = ReminderSetting())

    val affirmations = remember {
        listOf(
            "You are capable of doing beautiful things today.",
            "Every step you take is a seed of tomorrow's blooming garden.",
            "Be gentle with yourself. You are growing and learning every single day.",
            "Your warmth and kindness are precious gifts to the world.",
            "Cherish the little moments of joy and success today.",
            "You are fully equipped to handle whatever comes your way with grace.",
            "Believe in your strength, your vision, and the magic of your dreams.",
            "Peace begins with a single deep breath and a quiet, grateful heart.",
            "Your progress is beautiful, no matter how small it may seem.",
            "A heart full of gratitude always finds reasons to bloom.",
            "You are worthy of love, happiness, and all the good things today brings.",
            "Let your light shine brightly, and nurture the thoughts that lift you up.",
            "Your mind is a garden. Nurture the beautiful thoughts today.",
            "You are doing much better than you give yourself credit for."
        )
    }
    var randomAffirmation by rememberSaveable { mutableStateOf(affirmations.random()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Daily Affirmation Card at the very top of Home Screen (Premium, warm layout)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(20.dp))
                .testTag("daily_affirmation_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
            ),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(CoralPrimary.copy(alpha = 0.4f), SoftLavender.copy(alpha = 0.4f))
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(CoralPrimary.copy(alpha = 0.2f), CoralPrimary.copy(alpha = 0.05f))
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Daily Affirmation Icon",
                        tint = CoralPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Daily Spark",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = CoralPrimary,
                            letterSpacing = 1.2.sp
                        )
                    )
                    Text(
                        text = randomAffirmation,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 18.sp
                        )
                    )
                }
                IconButton(
                    onClick = {
                        var nextAffirmation = affirmations.random()
                        while (nextAffirmation == randomAffirmation && affirmations.size > 1) {
                            nextAffirmation = affirmations.random()
                        }
                        randomAffirmation = nextAffirmation
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), CircleShape)
                        .testTag("refresh_affirmation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "New Affirmation",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Custom Profile greeting row (Jayendra 🌸 style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Good Morning, Jayendra 🌸",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = DarkText
                    )
                )
                Text(
                    text = "Let's make today beautiful.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MutedText,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { /* Soft notify review action */ },
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.6f), CircleShape)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = "Notifications",
                        tint = DarkText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { viewModel.navigateTo(CherishScreen.SETTINGS) },
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.6f), CircleShape)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = DarkText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Row of 4 colorful capsules representing the overview metrics exactly like reference
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pill 1: Tasks
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFECE9))
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${todayTasks.size}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F)
                        )
                    )
                    Text(
                        text = "Tasks",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F)
                        )
                    )
                }
            }

            // Pill 2: Done
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${todayTasks.count { it.isCompleted }}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    )
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    )
                }
            }

            // Pill 3: Spent
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE7F6))
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$${String.format("%.0f", todayExpenses.sumOf { it.amount })}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF5E35B1),
                            fontSize = if (todayExpenses.sumOf { it.amount } >= 1000f) 14.sp else 20.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "Spent",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF5E35B1)
                        )
                    )
                }
            }

            // Pill 4: Reminder Time Review
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (reminder.enabled) "${reminder.hour}:${String.format("%02d", reminder.minute)}" else "Off",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100),
                            fontSize = if (reminder.enabled) 14.sp else 20.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "Review",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100)
                        )
                    )
                }
            }
        }

        // Beautiful Interactive Mood Selector Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(20.dp))
                .testTag("mood_selector_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(SoftLavender.copy(alpha = 0.4f), CoralPrimary.copy(alpha = 0.2f))
                )
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(SoftLavender.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Face,
                            contentDescription = "Mood",
                            tint = SoftLavender,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "How are you feeling right now?",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            color = DarkText
                        )
                    )
                }

                // Emojis/buttons for feelings
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val moods = listOf(
                        Pair("😊", "Joyful"),
                        Pair("😌", "Calm"),
                        Pair("😔", "Pensive"),
                        Pair("🤯", "Stressed"),
                        Pair("⚡", "Energetic"),
                        Pair("😴", "Sleepy")
                    )

                    moods.forEach { (emoji, label) ->
                        val moodDetails = getMoodDetails(label)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(moodDetails.backgroundColor, CircleShape)
                                    .border(1.5.dp, moodDetails.color.copy(alpha = 0.4f), CircleShape)
                                    .clickable {
                                        viewModel.logMood(emoji, label)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = emoji,
                                    fontSize = 22.sp
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MutedText,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }
        }

        // Quick Task Adder text field
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newTaskText,
                    onValueChange = { newTaskText = it },
                    placeholder = { Text("What needs attention today?") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_task_input"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoralPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                        focusedLabelColor = CoralPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newTaskText.isNotBlank()) {
                            viewModel.addTask(newTaskText)
                            newTaskText = ""
                        }
                    })
                )
                IconButton(
                    onClick = {
                        if (newTaskText.isNotBlank()) {
                            viewModel.addTask(newTaskText)
                            newTaskText = ""
                        }
                    },
                    modifier = Modifier
                        .background(CoralPrimary, CircleShape)
                        .size(44.dp)
                        .testTag("quick_task_submit_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add", tint = Color.White)
                }
            }
        }

        // Section Title: Daily Journey
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Today's Flow",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            TextButton(onClick = { viewModel.navigateTo(CherishScreen.TASKS) }) {
                Text("See all", color = CoralPrimary)
            }
        }

        if (todayTasks.isEmpty()) {
            EmptyBloomingState(
                text = "Your day is waiting to bloom.",
                subtext = "Tap the mic below or type a note to plan your beautiful day."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                todayTasks.forEach { task ->
                    AestheticTaskCard(task = task, onToggle = { viewModel.toggleTaskCompletion(task) }, onPostpone = { viewModel.moveTaskToTomorrow(task) })
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Section Title: Expenses
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Recent Expenses",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            TextButton(onClick = { viewModel.navigateTo(CherishScreen.EXPENSES) }) {
                Text("Manage", color = CoralPrimary)
            }
        }

        if (todayExpenses.isEmpty()) {
            EmptyBloomingState(
                text = "No financial tracking logged yet.",
                subtext = "Say \"Add expense sweets 100\" to log visually."
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                todayExpenses.take(5).forEach { expense ->
                    AestheticExpenseChip(expense = expense)
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp)) // Padding from bottom bubble
    }
}

@Composable
fun TasksScreen(viewModel: CherishViewModel, tasks: List<Task>) {
    var filterTab by remember { mutableStateOf(0) } // 0 = Today, 1 = Tomorrow, 2 = Completed
    var newTaskText by remember { mutableStateOf("") }

    val todayStart = getStartOfDayTimestamp()
    val todayEnd = todayStart + 24 * 3600 * 1000 - 1
    val tomorrowStart = getStartOfDayTimestamp(1)
    val tomorrowEnd = tomorrowStart + 24 * 3600 * 1000 - 1

    val filteredTasks = when (filterTab) {
        0 -> tasks.filter { it.dueDate in todayStart..todayEnd && !it.isCompleted }
        1 -> tasks.filter { it.dueDate in tomorrowStart..tomorrowEnd && !it.isCompleted }
        else -> tasks.filter { it.isCompleted }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Task Garden",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )

        // Filters tab row
        TabRow(
            selectedTabIndex = filterTab,
            containerColor = Color.Transparent,
            contentColor = CoralPrimary
        ) {
            Tab(selected = filterTab == 0, onClick = { filterTab = 0 }) {
                Text("Today", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
            }
            Tab(selected = filterTab == 1, onClick = { filterTab = 1 }) {
                Text("Tomorrow", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
            }
            Tab(selected = filterTab == 2, onClick = { filterTab = 2 }) {
                Text("Completed", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
            }
        }

        // Quick task insert bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newTaskText,
                onValueChange = { newTaskText = it },
                placeholder = { Text(if (filterTab == 1) "Add task for tomorrow" else "Add task for today") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("task_screen_input"),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CoralPrimary),
                shape = RoundedCornerShape(12.dp)
            )
            IconButton(
                onClick = {
                    if (newTaskText.isNotBlank()) {
                        viewModel.addTask(newTaskText, isTomorrow = filterTab == 1)
                        newTaskText = ""
                    }
                },
                modifier = Modifier
                    .background(CoralPrimary, CircleShape)
                    .size(44.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add", tint = Color.White)
            }
        }

        if (filteredTasks.isEmpty()) {
            EmptyBloomingState(
                text = "This corner of your garden is empty.",
                subtext = "Plant tasks and watch your daily bloom expand."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredTasks, key = { it.id }) { task ->
                    AestheticTaskCard(
                        task = task,
                        onToggle = { viewModel.toggleTaskCompletion(task) },
                        onPostpone = { viewModel.moveTaskToTomorrow(task) },
                        onDelete = { viewModel.deleteTask(task.id) }
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun ExpensesScreen(viewModel: CherishViewModel, expenses: List<Expense>) {
    var expItem by remember { mutableStateOf("") }
    var expAmount by remember { mutableStateOf("") }
    var expCategory by remember { mutableStateOf("Food") }
    val categories = listOf("Food", "Transport", "Shopping", "Entertainment", "Utilities", "Other")

    val todayStart = getStartOfDayTimestamp()
    val todayExpenses = expenses.filter { it.timestamp >= todayStart }
    val totalToday = todayExpenses.sumOf { it.amount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Expense Journal",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )

        // Balanced dashboard card showing spend overview
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRoundRect(
                            brush = Brush.linearGradient(listOf(CoralPrimary.copy(alpha = 0.15f), SkyBlue.copy(alpha = 0.1f))),
                            cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                        )
                    }
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Today's Spend",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            "$${String.format("%.2f", totalToday)}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(CoralPrimary.copy(alpha = 0.2f), CircleShape)
                            .size(50.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Paid, contentDescription = null, tint = CoralPrimary, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        // Add expense manually form
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Log New Expense",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = expItem,
                        onValueChange = { expItem = it },
                        placeholder = { Text("Item (e.g. pani puri)") },
                        modifier = Modifier.weight(1.5f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CoralPrimary)
                    )
                    OutlinedTextField(
                        value = expAmount,
                        onValueChange = { expAmount = it },
                        placeholder = { Text("Cost") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CoralPrimary)
                    )
                }

                // Category row selection chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Category", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = expCategory == cat
                            FilterChip(
                                selected = selected,
                                onClick = { expCategory = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoralPrimary.copy(alpha = 0.2f),
                                    selectedLabelColor = CoralPrimary
                                )
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val amountVal = expAmount.toDoubleOrNull()
                        if (expItem.isNotBlank() && amountVal != null && amountVal > 0.0) {
                            viewModel.addExpense(expItem, amountVal, expCategory)
                            expItem = ""
                            expAmount = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Add Expense", fontWeight = FontWeight.Bold)
                }
            }
        }

        Text(
            "Logged Items",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )

        if (expenses.isEmpty()) {
            EmptyBloomingState(
                text = "No financial notes recorded.",
                subtext = "Expenses logged via voice or text will bloom here."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(expenses, key = { it.id }) { expense ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(getCategoryColor(expense.category).copy(alpha = 0.15f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    getCategoryIcon(expense.category),
                                    contentDescription = null,
                                    tint = getCategoryColor(expense.category),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(expense.item, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(expense.category, style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "$${String.format("%.2f", expense.amount)}",
                                fontWeight = FontWeight.Bold,
                                color = CoralPrimary
                            )
                            IconButton(onClick = { viewModel.deleteExpense(expense.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun TimelineScreen(viewModel: CherishViewModel, logs: List<TimelineLog>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Your Timeline",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )

        if (logs.isEmpty()) {
            EmptyBloomingState(
                text = "Your timeline is clean and pristine.",
                subtext = "Every action and achievement you log will paint this canvas."
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(logs, key = { it.id }) { log ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                // Subtle visual side line to represent continuous flow
                                drawLine(
                                    color = SoftLavender.copy(alpha = 0.4f),
                                    start = Offset(24.dp.toPx(), 0f),
                                    end = Offset(24.dp.toPx(), size.height),
                                    strokeWidth = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                )
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left Node dot
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (log.actionType == "MOOD") {
                                val mood = getMoodDetails(log.description)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(mood.backgroundColor, CircleShape)
                                        .border(1.5.dp, mood.color, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(mood.emoji, fontSize = 16.sp)
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(getLogTypeColor(log.actionType).copy(alpha = 0.15f), CircleShape)
                                        .border(1.5.dp, getLogTypeColor(log.actionType), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        getLogTypeIcon(log.actionType),
                                        contentDescription = null,
                                        tint = getLogTypeColor(log.actionType),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Right Card content
                        val isMood = log.actionType == "MOOD"
                        val moodDetails = if (isMood) getMoodDetails(log.description) else null
                        
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp, end = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMood && moodDetails != null) {
                                    moodDetails.backgroundColor.copy(alpha = 0.9f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = if (isMood && moodDetails != null) {
                                BorderStroke(1.dp, moodDetails.color.copy(alpha = 0.25f))
                            } else {
                                null
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isMood && moodDetails != null) {
                                        // Colorful Mood Tag Badge
                                        Box(
                                            modifier = Modifier
                                                .background(moodDetails.color.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(moodDetails.emoji, fontSize = 10.sp)
                                                Text(
                                                    text = moodDetails.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = moodDetails.color,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            getLogTypeLabel(log.actionType),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = getLogTypeColor(log.actionType),
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    val timeString = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(log.timestamp))
                                    Text(
                                        timeString,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isMood && moodDetails != null) {
                                                moodDetails.color
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isMood && moodDetails != null) {
                                        "Feeling ${moodDetails.label.lowercase()} right now"
                                    } else {
                                        log.description
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isMood && moodDetails != null) {
                                            moodDetails.color
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun InsightsScreen(viewModel: CherishViewModel, stats: WeeklyStats) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Weekly Analytics",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )

        // concentric ring display showing task completion metrics
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Productivity Bloom Ratio",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Box(
                    modifier = Modifier.size(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 14.dp.toPx()
                        // Gray track
                        drawCircle(
                            color = SoftLavender.copy(alpha = 0.15f),
                            radius = size.minDimension / 2 - stroke / 2,
                            style = Stroke(width = stroke)
                        )
                        // Gradient sweep arc
                        drawArc(
                            brush = Brush.sweepGradient(listOf(CoralPrimary, SoftLavender, SkyBlue, CoralPrimary)),
                            startAngle = -90f,
                            sweepAngle = (stats.completionPercentage / 100f) * 360f,
                            useCenter = false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${stats.completionPercentage}%",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            "Completed",
                            style = MaterialTheme.typography.labelSmall.copy(color = MutedText)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${stats.totalTasksCompleted}",
                            fontWeight = FontWeight.Bold,
                            color = CoralPrimary,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text("Finished", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${stats.totalTasksAdded}",
                            fontWeight = FontWeight.Bold,
                            color = SoftLavender,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text("Planted", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stats.mostProductiveDay,
                            fontWeight = FontWeight.Bold,
                            color = SkyBlue,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Best Day", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                    }
                }
            }
        }

        // Custom designed bar chart for daily task distribution
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "7-Day Activity Pattern",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    stats.dailyTasks.forEach { dayStat ->
                        val ratio = if (dayStat.total > 0) dayStat.completed.toFloat() / dayStat.total else 0f
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(110.dp)
                                    .background(SoftLavender.copy(alpha = 0.1f), RoundedCornerShape(9.dp))
                                    .clip(RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(ratio.coerceAtLeast(0.08f))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(CoralPrimary, PeachAccent)
                                            ),
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                )
                            }
                            Text(dayStat.day, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                        }
                    }
                }
            }
        }

        // Financial Grouping Insight card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Category Allocation",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                if (stats.categoryBreakdown.isEmpty()) {
                    Text("No expenses registered in the analytics cycle.", style = MaterialTheme.typography.bodySmall.copy(color = MutedText))
                } else {
                    stats.categoryBreakdown.forEach { (cat, amount) ->
                        val ratio = if (stats.totalExpenses > 0) amount / stats.totalExpenses else 0.0
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cat, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                Text("$${String.format("%.2f", amount)} (${(ratio * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium.copy(color = CoralPrimary))
                            }
                            LinearProgressIndicator(
                                progress = { ratio.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = getCategoryColor(cat),
                                trackColor = SoftLavender.copy(alpha = 0.15f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun SettingsScreen(viewModel: CherishViewModel, reminder: ReminderSetting) {
    var checkInTime by remember { mutableStateOf(String.format("%02d:%02d", reminder.hour, reminder.minute)) }
    var reminderEnabled by remember { mutableStateOf(reminder.enabled) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Settings & Rhythm",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Active Companion Check-In", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        Text("Receive a warm reminder to review tasks.", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = {
                            reminderEnabled = it
                            viewModel.updateReminder(reminder.hour, reminder.minute, it)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CoralPrimary, checkedTrackColor = CoralPrimary.copy(alpha = 0.4f))
                    )
                }

                Divider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Time of Review", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = checkInTime,
                            onValueChange = { checkInTime = it },
                            placeholder = { Text("E.g. 21:00") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CoralPrimary)
                        )
                        Button(
                            onClick = {
                                val parts = checkInTime.split(":")
                                if (parts.size == 2) {
                                    val h = parts[0].toIntOrNull() ?: reminder.hour
                                    val m = parts[1].toIntOrNull() ?: reminder.minute
                                    viewModel.updateReminder(h, m, reminderEnabled)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
                        ) {
                            Text("Save Time")
                        }
                    }
                }
            }
        }

        // About block with warm illustration or info
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "About CherishFlow",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    "CherishFlow is handcrafted as an emotional productivity assistant. By listening carefully to your voice and formatting tasks or financial insights with visual cards, CherishFlow wants to make your life feel structured, colorful, and peaceful.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Designed with love. Powered by Google AI Studio.",
                    style = MaterialTheme.typography.labelSmall.copy(color = CoralPrimary, fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}

// --- Supporting Aesthetic Components ---

// --- Task visual mapper for handcrafted artistic cards ---
data class TaskVisuals(
    val icon: ImageVector,
    val backgroundColor: Color,
    val iconColor: Color,
    val categoryTag: String
)

fun getTaskVisuals(title: String): TaskVisuals {
    val lower = title.lowercase()
    return when {
        lower.contains("paint") || lower.contains("art") || lower.contains("draw") || lower.contains("creative") || lower.contains("watercolor") -> {
            TaskVisuals(Icons.Rounded.Palette, Color(0xFFFFEBEE), Color(0xFFD32F2F), "Creative")
        }
        lower.contains("journal") || lower.contains("diary") || lower.contains("write") || lower.contains("note") -> {
            TaskVisuals(Icons.Rounded.MenuBook, Color(0xFFEDE7F6), Color(0xFF5E35B1), "Reflection")
        }
        lower.contains("call") || lower.contains("mom") || lower.contains("dad") || lower.contains("friend") || lower.contains("phone") -> {
            TaskVisuals(Icons.Rounded.Phone, Color(0xFFFFF3E0), Color(0xFFE65100), "Connection")
        }
        lower.contains("water") || lower.contains("drink") || lower.contains("hydrate") || lower.contains("health") -> {
            TaskVisuals(Icons.Rounded.WaterDrop, Color(0xFFE1F5FE), Color(0xFF0288D1), "Health")
        }
        lower.contains("read") || lower.contains("book") || lower.contains("pages") || lower.contains("study") -> {
            TaskVisuals(Icons.Rounded.Book, Color(0xFFE8F5E9), Color(0xFF2E7D32), "Learning")
        }
        lower.contains("walk") || lower.contains("run") || lower.contains("gym") || lower.contains("sport") || lower.contains("exercise") -> {
            TaskVisuals(Icons.Rounded.DirectionsRun, Color(0xFFF1F8E9), Color(0xFF558B2F), "Energy")
        }
        else -> {
            TaskVisuals(Icons.Rounded.Eco, Color(0xFFF9FBE7), Color(0xFF827717), "Flow")
        }
    }
}

@Composable
fun AestheticTaskCard(
    task: Task,
    onToggle: () -> Unit,
    onPostpone: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val visuals = remember(task.text) { getTaskVisuals(task.text) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (task.isCompleted) 1.dp else 6.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .testTag("task_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (task.isCompleted) {
                Color.White.copy(alpha = 0.5f)
            } else {
                visuals.backgroundColor.copy(alpha = 0.95f)
            }
        ),
        border = if (task.isCompleted) null else BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    visuals.iconColor.copy(alpha = 0.3f),
                    visuals.iconColor.copy(alpha = 0.05f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Left visual highlight border
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(6.dp)
                    .height(72.dp)
                    .background(
                        color = if (task.isCompleted) MutedText.copy(alpha = 0.3f) else visuals.iconColor,
                        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Checkbox
                    IconButton(
                        onClick = onToggle,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Toggle Complete",
                            tint = if (task.isCompleted) visuals.iconColor.copy(alpha = 0.5f) else visuals.iconColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    // Handcrafted styled icon representation
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(visuals.iconColor.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = visuals.icon,
                            contentDescription = visuals.categoryTag,
                            tint = if (task.isCompleted) visuals.iconColor.copy(alpha = 0.5f) else visuals.iconColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = task.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (task.isCompleted) DarkText.copy(alpha = 0.4f) else DarkText,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            )
                        )
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Category Tag badge
                            Box(
                                modifier = Modifier
                                    .background(visuals.iconColor.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    visuals.categoryTag,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = visuals.iconColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                )
                            }
                            
                            val timeString = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(task.createdTime))
                            Text(
                                "Planted at $timeString",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MutedText,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!task.isCompleted) {
                        IconButton(
                            onClick = onPostpone,
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color.White.copy(alpha = 0.8f), CircleShape)
                        ) {
                            Icon(
                                Icons.Rounded.ArrowForward,
                                contentDescription = "Postpone to Tomorrow",
                                tint = CoralPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color.White.copy(alpha = 0.8f), CircleShape)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = Color(0xFFC62828),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AestheticExpenseChip(expense: Expense) {
    Card(
        modifier = Modifier
            .width(130.dp)
            .shadow(1.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(getCategoryColor(expense.category).copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    expense.category,
                    style = MaterialTheme.typography.labelSmall.copy(color = getCategoryColor(expense.category), fontWeight = FontWeight.Bold)
                )
            }
            Text(
                expense.item,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                "$${String.format("%.2f", expense.amount)}",
                style = MaterialTheme.typography.titleMedium.copy(color = CoralPrimary, fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun AnimatedAssistantBubble(
    chatMessages: List<ChatMessage>,
    isProcessing: Boolean,
    isListening: Boolean,
    recognizedText: String,
    onPresetTap: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val latestMessage = chatMessages.lastOrNull()

    // Auto expand panel when listening or processing
    LaunchedEffect(isListening, isProcessing, recognizedText) {
        if (isListening || isProcessing || recognizedText.isNotEmpty()) {
            expanded = true
        }
    }

    if (latestMessage != null) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .shadow(8.dp, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
            ),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        CoralPrimary.copy(alpha = 0.35f),
                        SoftLavender.copy(alpha = 0.35f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header of Assistant Bubble
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(CoralPrimary.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = CoralPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            "Voice Assistant",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = CoralPrimary,
                                letterSpacing = 0.5.sp
                            )
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = onPresetTap,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = CoralPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Preset Prompts",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = CoralPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        IconButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Toggle Assistant View",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                if (expanded) {
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Main speech transcripts or responses
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        chatMessages.takeLast(3).forEach { msg ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            color = if (msg.isUser) {
                                                CoralPrimary.copy(alpha = 0.15f)
                                            } else {
                                                SoftLavender.copy(alpha = 0.15f)
                                            },
                                            shape = RoundedCornerShape(
                                                topStart = 16.dp,
                                                topEnd = 16.dp,
                                                bottomStart = if (msg.isUser) 16.dp else 4.dp,
                                                bottomEnd = if (msg.isUser) 4.dp else 16.dp
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (msg.isUser) CoralPrimary.copy(alpha = 0.25f) else SoftLavender.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(
                                                topStart = 16.dp,
                                                topEnd = 16.dp,
                                                bottomStart = if (msg.isUser) 16.dp else 4.dp,
                                                bottomEnd = if (msg.isUser) 4.dp else 16.dp
                                            )
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        msg.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontStyle = if (msg.isUser) FontStyle.Normal else FontStyle.Italic,
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = 20.sp
                                        )
                                    )
                                }
                            }
                        }

                        // Real-time voice listening transcript bubble (Premium style)
                        if (isListening && recognizedText.isNotEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            color = CoralPrimary.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = CoralPrimary.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        recognizedText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic wave animation or spinner during action processing
                    if (isListening || isProcessing) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isListening) {
                                ListeningWaves()
                            } else if (isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = CoralPrimary,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    "Consulting companion...",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ListeningWaves() {
    val infiniteTransition = rememberInfiniteTransition(label = "Waves")
    val h1 by infiniteTransition.animateFloat(
        initialValue = 10f,
        targetValue = 35f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 12f,
        targetValue = 48f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 8f,
        targetValue = 55f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h3"
    )
    val h4 by infiniteTransition.animateFloat(
        initialValue = 14f,
        targetValue = 42f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h4"
    )
    val h5 by infiniteTransition.animateFloat(
        initialValue = 10f,
        targetValue = 30f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h5"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(CoralPrimary.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(h1.dp)
                .background(
                    Brush.verticalGradient(listOf(CoralPrimary, SoftLavender)),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(h2.dp)
                .background(
                    Brush.verticalGradient(listOf(SoftLavender, SkyBlue)),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(h3.dp)
                .background(
                    Brush.verticalGradient(listOf(CoralPrimary, SkyBlue)),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(h4.dp)
                .background(
                    Brush.verticalGradient(listOf(SkyBlue, SoftLavender)),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(h5.dp)
                .background(
                    Brush.verticalGradient(listOf(SoftLavender, CoralPrimary)),
                    CircleShape
                )
        )
    }
}

@Composable
fun EmptyBloomingState(text: String, subtext: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(CoralPrimary.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.LocalFlorist,
                contentDescription = null,
                tint = CoralPrimary,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif),
            textAlign = TextAlign.Center
        )
        Text(
            subtext,
            style = MaterialTheme.typography.bodySmall.copy(color = MutedText),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

// --- Dynamic Color & Icon Helpers ---

fun getCategoryColor(category: String): Color {
    return when (category) {
        "Food" -> CoralPrimary
        "Transport" -> SkyBlue
        "Shopping" -> SoftLavender
        "Entertainment" -> CreamyYellow
        "Utilities" -> MintGreen
        else -> PeachAccent
    }
}

fun getCategoryIcon(category: String): ImageVector {
    return when (category) {
        "Food" -> Icons.Rounded.Restaurant
        "Transport" -> Icons.Rounded.DirectionsBus
        "Shopping" -> Icons.Rounded.ShoppingBag
        "Entertainment" -> Icons.Rounded.Movie
        "Utilities" -> Icons.Rounded.Power
        else -> Icons.Rounded.Label
    }
}

// --- Mood Data & Helpers ---
data class MoodType(
    val emoji: String,
    val label: String,
    val color: Color,
    val backgroundColor: Color
)

fun getMoodDetails(description: String): MoodType {
    val lower = description.lowercase()
    return when {
        lower.contains("😊") || lower.contains("happy") || lower.contains("joyful") -> 
            MoodType("😊", "Joyful", Color(0xFFFBC02D), Color(0xFFFFF9C4))
        lower.contains("😌") || lower.contains("calm") || lower.contains("peaceful") -> 
            MoodType("😌", "Peaceful", Color(0xFF388E3C), Color(0xFFE8F5E9))
        lower.contains("😔") || lower.contains("sad") || lower.contains("pensive") -> 
            MoodType("😔", "Pensive", Color(0xFF1976D2), Color(0xFFE3F2FD))
        lower.contains("🤯") || lower.contains("stressed") || lower.contains("overwhelmed") -> 
            MoodType("🤯", "Overwhelmed", Color(0xFFD32F2F), Color(0xFFFFEBEE))
        lower.contains("⚡") || lower.contains("energetic") || lower.contains("motivated") -> 
            MoodType("⚡", "Energetic", Color(0xFFF57C00), Color(0xFFFFF3E0))
        lower.contains("😴") || lower.contains("tired") || lower.contains("sleepy") -> 
            MoodType("😴", "Sleepy", Color(0xFF7B1FA2), Color(0xFFF3E5F5))
        else -> 
            MoodType("😊", "Feeling", Color(0xFFE91E63), Color(0xFFFCE4EC))
    }
}

fun getLogTypeColor(type: String): Color {
    return when (type) {
        "ADD_TASK" -> SoftLavender
        "COMPLETE_TASK" -> MintGreen
        "ADD_EXPENSE" -> CoralPrimary
        "MOVE_TASK" -> SkyBlue
        "SET_REMINDER" -> CreamyYellow
        "MOOD" -> Color(0xFFAB47BC)
        else -> PeachAccent
    }
}

fun getLogTypeIcon(type: String): ImageVector {
    return when (type) {
        "ADD_TASK" -> Icons.Rounded.NoteAdd
        "COMPLETE_TASK" -> Icons.Rounded.CheckCircle
        "ADD_EXPENSE" -> Icons.Rounded.Paid
        "MOVE_TASK" -> Icons.Rounded.Schedule
        "SET_REMINDER" -> Icons.Rounded.NotificationsActive
        "MOOD" -> Icons.Rounded.Face
        else -> Icons.Rounded.Tag
    }
}

fun getLogTypeLabel(type: String): String {
    return when (type) {
        "ADD_TASK" -> "Task Planted"
        "COMPLETE_TASK" -> "Task Bloomed"
        "ADD_EXPENSE" -> "Expense Logged"
        "MOVE_TASK" -> "Flow Rescheduled"
        "SET_REMINDER" -> "Companion Timer"
        "MOOD" -> "Mood Reflection"
        else -> "Companion Note"
    }
}

// --- Dynamic Visual Components ---

@Composable
fun RowScope.BottomNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    testTag: String
) {
    val contentColor = if (selected) CoralPrimary else MutedText
    Column(
        modifier = Modifier
            .weight(1f)
            .clickable(
                onClick = onClick,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                fontSize = 10.sp
            )
        )
    }
}

@Composable
fun WelcomeOnboardingScreen(onEnter: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFECE9),
                        Color(0xFFFFF7F5),
                        Color(0xFFF2EAF9)
                    )
                )
            )
            .padding(24.dp)
    ) {
        // Decorative background stars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val random = java.util.Random(42)
            for (i in 1..20) {
                val x = random.nextFloat() * size.width
                val y = random.nextFloat() * size.height
                val radius = random.nextFloat() * 4.dp.toPx() + 2.dp.toPx()
                val alpha = random.nextFloat() * 0.5f + 0.2f
                drawCircle(
                    color = CoralPrimary.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(x, y)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Branding Section
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "CherishFlow",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            color = DarkText
                        )
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = CoralPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Your day, your voice, your flow.",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontStyle = FontStyle.Italic,
                        color = MutedText
                    )
                )
            }

            // Glowing Centerpiece Graphic
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .shadow(16.dp, CircleShape)
                    .background(Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .background(
                            Brush.sweepGradient(
                                colors = listOf(
                                    PeachAccent.copy(alpha = 0.4f),
                                    SoftLavender.copy(alpha = 0.4f),
                                    SkyBlue.copy(alpha = 0.4f),
                                    PeachAccent.copy(alpha = 0.4f)
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .background(Color.White, CircleShape)
                            .shadow(4.dp, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = CoralPrimary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Uplifting Companion",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = DarkText
                                )
                            )
                        }
                    }
                }
            }

            // Onboarding Bottom Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "CherishFlow is your handcrafted daily companion. Tap the purple microphone, speak naturally, and watch your daily tasks, budget, and insights blossom.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = DarkText,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center
                    )
                )

                Button(
                    onClick = onEnter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralPrimary
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Begin Your Flow",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                        Icon(
                            Icons.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ListeningOverlay(
    viewModel: CherishViewModel,
    onClose: () -> Unit
) {
    val recognizedText by viewModel.recognizedText.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val newlyAddedTasks by viewModel.newlyAddedTasks.collectAsState()
    val newlyAddedExpense by viewModel.newlyAddedExpense.collectAsState()

    val infiniteTransition = rememberInfiniteTransition(label = "PulsingOverlay")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFF7F5),
                        Color(0xFFFFECE9),
                        Color(0xFFF2EAF9)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onClose() }
                ) {
                    Icon(
                        Icons.Rounded.ArrowBackIosNew,
                        contentDescription = "Back",
                        tint = CoralPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Listening...",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = CoralPrimary
                        )
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.background(Color.White.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = DarkText)
                }
            }

            // Visual pulsing area
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                Spacer(modifier = Modifier.height(40.dp))
                
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(160.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
                            .background(CoralPrimary.copy(alpha = 0.15f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .shadow(8.dp, CircleShape)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFFAB47BC), Color(0xFF7B1FA2))
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = "Microphone",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                ListeningWaves()

                Text(
                    if (isProcessing) "Refining plan..." else "I'm listening...",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = DarkText
                    )
                )

                Text(
                    "Speak naturally 💗",
                    style = MaterialTheme.typography.labelMedium.copy(color = MutedText)
                )
            }

            // Action details & recognition bubble
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.9f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Your voice notes",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = CoralPrimary
                            )
                        )

                        Text(
                            if (recognizedText.isBlank()) {
                                "Try saying: \"Paint watercolor for 30 mins, write in journal, and call mom today\""
                            } else {
                                recognizedText
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (recognizedText.isBlank()) MutedText else DarkText,
                                fontStyle = if (recognizedText.isBlank()) FontStyle.Italic else FontStyle.Normal
                            ),
                            minLines = 2
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isProcessing || newlyAddedTasks.isNotEmpty() || newlyAddedExpense != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isProcessing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = CoralPrimary
                                    )
                                    Text(
                                        "Consulting companion...",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF2E7D32),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "Blooming Success!",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2E7D32)
                                        )
                                    )
                                }
                            }

                            if (newlyAddedTasks.isNotEmpty()) {
                                Text(
                                    "Added tasks to Today's Flow:",
                                    style = MaterialTheme.typography.labelSmall.copy(color = MutedText)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    newlyAddedTasks.forEach { taskTitle ->
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = BubbleUser)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Eco,
                                                    contentDescription = null,
                                                    tint = CoralPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    taskTitle,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = DarkText
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (newlyAddedExpense != null) {
                                Text(
                                    "Logged financial note:",
                                    style = MaterialTheme.typography.labelSmall.copy(color = MutedText)
                                )
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = BubbleAssistant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = Color(0xFF8E24AA),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            "${newlyAddedExpense?.item} - $${String.format("%.2f", newlyAddedExpense?.amount)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = DarkText
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onClose,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, CoralPrimary),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Stop Listening", color = CoralPrimary)
                    }

                    Button(
                        onClick = {
                            viewModel.simulateVoiceCommand("Note painting, finish my journal, and call mom today")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Simulate Speak", color = Color.White)
                    }
                }
            }
        }
    }
}
