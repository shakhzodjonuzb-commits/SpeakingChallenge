package com.shakhzodjon.speakingchallenge

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private val Night = Color(0xFF111225)
private val Panel = Color(0xFF1C1F39)
private val PanelAlt = Color(0xFF262A49)
private val Purple = Color(0xFF887BFF)
private val Mint = Color(0xFF5DE0B1)
private val TextMain = Color(0xFFF5F5FF)
private val TextMuted = Color(0xFFAAAFCB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(17, 18, 37)
        window.navigationBarColor = android.graphics.Color.rgb(17, 18, 37)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Purple,
                secondary = Mint,
                background = Night,
                surface = Panel,
                onPrimary = Color.White,
                onBackground = TextMain,
                onSurface = TextMain
            )) {
                SpeakingScreen()
            }
        }
    }
}

private data class ScreenState(
    val status: String = "Ready when you are",
    val mood: String = "idle",
    val userCaption: String = "Your words will appear here.",
    val aiCaption: String = "Tap Start Session and let's practice English.",
    val model: String = "Not connected",
    val error: String? = null,
    val connected: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeakingScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val screenState = remember { mutableStateOf(ScreenState()) }
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf("Free Speaking") }
    var selectedLevel by remember { mutableStateOf("B1") }
    var message by remember { mutableStateOf("") }
    var showHelp by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    val voiceClient = remember {
        LiveVoiceClient(
            apiKey = context.getString(R.string.gemini_api_key),
            onStatus = { status, mood ->
                screenState.value = screenState.value.copy(status = status, mood = mood)
            },
            onConnected = { model ->
                screenState.value = screenState.value.copy(
                    connected = true,
                    status = "Listening — speak naturally",
                    mood = "listening",
                    model = model,
                    error = null
                )
            },
            onCaption = { who, text ->
                screenState.value = if (who == "user") {
                    screenState.value.copy(userCaption = text, mood = "listening")
                } else {
                    screenState.value.copy(aiCaption = text, mood = "speaking")
                }
            },
            onError = { error ->
                screenState.value = screenState.value.copy(
                    connected = false,
                    status = "Connection issue",
                    mood = "thinking",
                    error = error
                )
            }
        )
    }

    DisposableEffect(voiceClient) {
        onDispose { voiceClient.close() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            screenState.value = screenState.value.copy(status = "Connecting to your coach…", error = null)
            voiceClient.connect(selectedMode, selectedLevel)
        } else {
            screenState.value = screenState.value.copy(
                status = "Microphone permission is required",
                error = "Allow microphone access in Android app permissions to start speaking practice."
            )
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Panel,
                drawerContentColor = TextMain
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("SpeakingChallenge", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Your English practice room", color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(24.dp))
                    NavigationDrawerItem(
                        label = { Text("Help") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showHelp = true
                        }
                    )
                    NavigationDrawerItem(
                        label = { Text("About") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAbout = true
                        }
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = Night,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("SpeakingChallenge", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("PRACTICE • IMPROVE • REPEAT", color = TextMuted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Open menu", tint = TextMain)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Night)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(screenState.value.status, screenState.value.connected)
                    Text(
                        text = if (screenState.value.connected) screenState.value.model else "GEMINI LIVE",
                        color = TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.height(22.dp))
                CoachFace(mood = screenState.value.mood)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when (screenState.value.mood) {
                        "listening" -> "I'M LISTENING 👂"
                        "speaking" -> "YOUR COACH IS TALKING"
                        "thinking" -> "LET ME THINK…"
                        else -> "READY TO PRACTICE?"
                    },
                    color = TextMain,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.3.sp
                )
                Text(
                    "A strict, playful English coach — not a general chatbot.",
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(Modifier.height(24.dp))
                SectionLabel("CHOOSE YOUR PRACTICE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("Free Speaking", "Multilevel", "IELTS").forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (selectedMode == "Multilevel") {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("A1", "A2", "B1", "B2", "C1").forEach { level ->
                            FilterChip(
                                selected = selectedLevel == level,
                                onClick = { selectedLevel = level },
                                label = { Text(level, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (screenState.value.connected) {
                                voiceClient.close()
                                screenState.value = screenState.value.copy(
                                    connected = false,
                                    status = "Session ended",
                                    mood = "idle",
                                    model = "Not connected"
                                )
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    screenState.value = screenState.value.copy(status = "Connecting to your coach…", error = null)
                                    voiceClient.connect(selectedMode, selectedLevel)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (screenState.value.connected) Color(0xFFB94C67) else Purple
                        )
                    ) {
                        Icon(
                            if (screenState.value.connected) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (screenState.value.connected) "End session" else "Start session", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(20.dp))
                CaptionCard(
                    title = "YOU SAID",
                    caption = screenState.value.userCaption,
                    accent = Mint
                )
                Spacer(Modifier.height(10.dp))
                CaptionCard(
                    title = "AI COACH",
                    caption = screenState.value.aiCaption,
                    accent = Purple
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Panel)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = message,
                        onValueChange = { message = it },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 14.sp),
                        decorationBox = { inner ->
                            Box {
                                if (message.isBlank()) Text("Type a speaking-related message…", color = TextMuted, fontSize = 13.sp)
                                inner()
                            }
                        }
                    )
                    IconButton(
                        onClick = {
                            val text = message.trim()
                            if (text.isNotEmpty() && screenState.value.connected) {
                                voiceClient.sendText(text)
                                message = ""
                            }
                        },
                        enabled = screenState.value.connected && message.isNotBlank()
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send text", tint = Mint)
                    }
                }

                if (screenState.value.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2435)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            screenState.value.error.orEmpty(),
                            color = Color(0xFFFFCAD6),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    "Keep it English. Keep it moving. ✨",
                    color = TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 18.dp)
                )
            }
        }
    }

    if (showHelp) {
        InfoDialog(
            title = "Help",
            body = "1. Add your Gemini API key in app/src/main/res/values/strings.xml.\n\n2. Allow microphone access.\n\n3. Choose Free Speaking, Multilevel, or IELTS.\n\n4. Tap Start Session and speak naturally. Captions show both sides of the conversation.\n\nThe app can always be closed normally from Android."
        ) { showHelp = false }
    }
    if (showAbout) {
        InfoDialog(
            title = "About SpeakingChallenge",
            body = "An English speaking practice app with a focused AI coach, real-time voice, captions, and model fallback.\n\n© 2026 Shakhzodjon Khudayberdiyev"
        ) { showAbout = false }
    }
}

@Composable
private fun CoachFace(mood: String) {
    val target = when (mood) {
        "listening" -> Color(0xFF278FBD)
        "speaking" -> Color(0xFF35A77F)
        "thinking" -> Color(0xFF9A68D5)
        else -> Color(0xFF6659D9)
    }
    val faceColor by animateColorAsState(targetValue = target, label = "face-color")
    Box(
        modifier = Modifier
            .size(154.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(faceColor, faceColor.copy(alpha = 0.58f)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when (mood) {
                    "listening" -> "◕‿◕"
                    "speaking" -> "ᗒᗨᗕ"
                    "thinking" -> "ಠ_ಠ"
                    else -> "◉‿◉"
                },
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold
            )
            Text("AI COACH", color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun StatusPill(text: String, connected: Boolean) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (connected) Color(0xFF183D39) else Panel)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (connected) Mint else Color(0xFF8589A8)))
        Spacer(Modifier.width(7.dp))
        Text(text, color = if (connected) Mint else TextMuted, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp)
    )
}

@Composable
private fun CaptionCard(title: String, caption: String, accent: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(7.dp))
            Text(caption, color = TextMain, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = TextMuted, lineHeight = 20.sp) },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Got it") }
        },
        containerColor = Panel,
        titleContentColor = TextMain
    )
}

private class LiveVoiceClient(
    private val apiKey: String,
    private val onStatus: (String, String) -> Unit,
    private val onConnected: (String) -> Unit,
    private val onCaption: (String, String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val httpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val recorderExecutor = Executors.newSingleThreadExecutor()
    private val playbackExecutor = Executors.newSingleThreadExecutor()
    private val recording = AtomicBoolean(false)
    private val models = listOf(
        "gemini-3.8-live",
        "gemini-3.1-flash-live-preview",
        "gemini-2.5-flash-native-audio-preview-12-2025"
    )
    @Volatile private var modelIndex = 0
    @Volatile private var sessionReady = false
    @Volatile private var selectedMode = "Free Speaking"
    @Volatile private var selectedLevel = "B1"
    @Volatile private var socket: WebSocket? = null
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var audioTrack: AudioTrack? = null

    fun connect(mode: String, level: String) {
        if (apiKey.isBlank() || apiKey == "PASTE_YOUR_GEMINI_API_KEY_HERE") {
            postError("Gemini API key missing. Add it to strings.xml first.")
            return
        }
        selectedMode = mode
        selectedLevel = level
        modelIndex = 0
        sessionReady = false
        stopAudio()
        socket?.cancel()
        connectModel()
    }

    private fun connectModel() {
        if (modelIndex >= models.size) {
            postError("All configured Gemini Live models failed to connect. Check API key, model access, quota and internet.")
            return
        }
        val model = models[modelIndex]
        mainHandler.post { onStatus("Connecting: $model", "thinking") }
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()
        val attemptIndex = modelIndex
        socket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket !== socket) return
                mainHandler.postDelayed({
                    if (!sessionReady && modelIndex == attemptIndex && webSocket === socket) {
                        retryNextModel("Model setup timed out")
                    }
                }, 12_000)
                val prompt = buildCoachPrompt(selectedMode, selectedLevel)
                val setup = JSONObject()
                    .put("model", "models/$model")
                    .put("responseModalities", org.json.JSONArray().put("AUDIO"))
                    .put("inputAudioTranscription", JSONObject())
                    .put("outputAudioTranscription", JSONObject())
                    .put("systemInstruction", JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt))))
                webSocket.send(JSONObject().put("setup", setup).toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== socket) return
                try {
                    val json = JSONObject(text)
                    if (json.has("error")) {
                        if (!sessionReady) retryNextModel("${json.optJSONObject("error")?.optString("message") ?: "Model rejected setup"}")
                        else postError(json.optJSONObject("error")?.optString("message") ?: "Gemini error")
                        return
                    }
                    if (json.has("setupComplete")) {
                        sessionReady = true
                        mainHandler.post { onConnected(model) }
                        startRecording()
                    }
                    val server = json.optJSONObject("serverContent") ?: return
                    server.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                        mainHandler.post { onCaption("user", it) }
                    }
                    server.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                        mainHandler.post { onCaption("ai", it) }
                    }
                    val parts = server.optJSONObject("modelTurn")?.optJSONArray("parts")
                    if (parts != null) for (i in 0 until parts.length()) {
                        val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                        val data = inline?.optString("data")
                        if (!data.isNullOrBlank()) playAudio(data)
                    }
                    if (server.optBoolean("turnComplete")) mainHandler.post { onStatus("Your turn is complete", "idle") }
                } catch (error: Exception) {
                    postError("Could not parse Gemini response: ${error.localizedMessage}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== socket) return
                if (!sessionReady) retryNextModel(t.localizedMessage ?: "Connection failed")
                else {
                    stopAudio()
                    postError("Gemini connection lost: ${t.localizedMessage ?: "network error"}")
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== socket) return
                if (!sessionReady && modelIndex < models.lastIndex) retryNextModel("$code $reason")
                else {
                    stopAudio()
                    mainHandler.post { onStatus("Session ended", "idle") }
                }
            }
        })
    }

    private fun retryNextModel(reason: String) {
        if (sessionReady) return
        modelIndex++
        socket?.cancel()
        mainHandler.post { onStatus("Trying backup model… ($reason)", "thinking") }
        connectModel()
    }

    private fun buildCoachPrompt(mode: String, level: String): String {
        val modeRules = when (mode) {
            "Multilevel" -> "Adapt speaking questions to CEFR level $level, gradually adjusting difficulty based on the learner's answers."
            "IELTS" -> "Use IELTS-style speaking practice (Parts 1, 2 and 3), but remain a speaking coach rather than an official examiner."
            else -> "Lead natural everyday English conversations and keep the learner talking."
        }
        return "You are SpeakingChallenge, a strict, funny bilingual English speaking coach. $modeRules " +
            "Stay focused on English speaking, vocabulary, grammar, fluency and pronunciation. If the user goes off-topic, briefly redirect to speaking practice. " +
            "Speak mainly English with short Uzbek explanations when useful. Ask one question at a time and wait for the answer. " +
            "Correct mistakes clearly, give a better example, then ask the learner to try again. Be energetic and teasing, never degrading, threatening or humiliating. " +
            "Do not claim to provide an official IELTS score. Keep spoken replies concise."
    }

    fun sendText(text: String) {
        if (text.isBlank()) return
        socket?.send(JSONObject().put("realtimeInput", JSONObject().put("text", text)).toString())
    }

    private fun startRecording() {
        if (!recording.compareAndSet(false, true)) return
        recorderExecutor.execute {
            try {
                val sampleRate = 16_000
                val minBuffer = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) throw IOException("AudioRecord is not supported on this device.")
                val bufferSize = maxOf(minBuffer * 2, 4096)
                val recorder = AudioRecord.Builder()
                    .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .build()
                audioRecord = recorder
                recorder.startRecording()
                val buffer = ByteArray(2048)
                while (recording.get()) {
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        val chunk = if (count == buffer.size) buffer.copyOf() else buffer.copyOf(count)
                        val audio = JSONObject()
                            .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
                            .put("mimeType", "audio/pcm;rate=16000")
                        socket?.send(JSONObject().put("realtimeInput", JSONObject().put("audio", audio)).toString())
                    }
                }
                recorder.stop()
                recorder.release()
                audioRecord = null
            } catch (error: Exception) {
                stopAudio()
                postError("Microphone error: ${error.localizedMessage}")
            }
        }
    }

    private fun playAudio(encoded: String) {
        playbackExecutor.execute {
            try {
                val pcm = Base64.decode(encoded, Base64.DEFAULT)
                val track = audioTrack ?: createAudioTrack().also { audioTrack = it }
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
                track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            } catch (error: Exception) {
                postError("Audio playback error: ${error.localizedMessage}")
            }
        }
    }

    private fun createAudioTrack(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            24_000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24_000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuffer * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun stopAudio() {
        recording.set(false)
        try {
            audioRecord?.let {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) it.stop()
                it.release()
            }
        } catch (_: Exception) { }
        audioRecord = null
        try {
            audioTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) it.pause()
                it.flush()
                it.release()
            }
        } catch (_: Exception) { }
        audioTrack = null
    }

    fun close() {
        sessionReady = false
        stopAudio()
        socket?.close(1000, "User ended session")
        socket = null
    }

    private fun postError(message: String) {
        mainHandler.post { onError(message) }
    }
}
