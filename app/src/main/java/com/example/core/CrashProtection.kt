package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

private const val CRASH_TAG = "VanSetuCrash"
private const val EXTRA_TITLE = "extra_crash_title"
private const val EXTRA_THREAD = "extra_crash_thread"
private const val EXTRA_MESSAGE = "extra_crash_message"
private const val EXTRA_STACKTRACE = "extra_crash_stacktrace"

private val FallbackForestDeep = Color(0xFF0B3624)
private val FallbackRoyalGold = Color(0xFFD4AF37)
private val FallbackCream = Color(0xFFF5F1E1)
private val FallbackSosRed = Color(0xFFB91C1C)
private val FallbackWhite = Color(0xFFFFFFFF)
private val FallbackInk = Color(0xFF14241B)

data class StartupCrashInfo(
    val title: String,
    val threadName: String,
    val message: String,
    val stackTrace: String,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    fun toFormattedReport(): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMillis))
        return buildString {
            appendLine("Van Setu Diagnostic Report")
            appendLine("Time: $time")
            appendLine("Title: $title")
            appendLine("Thread: $threadName")
            appendLine("Message: $message")
            appendLine()
            appendLine("Stacktrace:")
            append(stackTrace)
        }
    }
}

object CrashStateHolder {
    private val _crashInfo = MutableStateFlow<StartupCrashInfo?>(null)
    val crashInfo: StateFlow<StartupCrashInfo?> = _crashInfo.asStateFlow()

    @Volatile
    private var handlerInstalled = false

    fun report(
        throwable: Throwable,
        threadName: String = Thread.currentThread().name,
        title: String = "Unexpected Startup Error"
    ): StartupCrashInfo {
        val info = throwable.toCrashInfo(threadName = threadName, title = title)
        Log.e(CRASH_TAG, info.toFormattedReport())
        _crashInfo.value = info
        return info
    }

    fun clear() {
        _crashInfo.value = null
    }

    fun installGlobalExceptionHandler(context: Context) {
        if (handlerInstalled) return
        synchronized(this) {
            if (handlerInstalled) return
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                val info = try {
                    report(
                        throwable = throwable,
                        threadName = thread.name,
                        title = "${throwable::class.java.simpleName} on ${thread.name}"
                    )
                } catch (logErr: Throwable) {
                    Log.e(CRASH_TAG, "Failed to format crash report", logErr)
                    null
                }

                val isMainThread = try {
                    thread == Looper.getMainLooper().thread
                } catch (_: Throwable) {
                    false
                }

                if (isMainThread) {
                    try {
                        val crashIntent = Intent(appContext, CrashReportActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                    Intent.FLAG_ACTIVITY_NO_ANIMATION
                            )
                            putExtra(EXTRA_TITLE, info?.title ?: throwable::class.java.simpleName)
                            putExtra(EXTRA_THREAD, thread.name)
                            putExtra(
                                EXTRA_MESSAGE,
                                info?.message ?: (throwable.localizedMessage ?: throwable.toString())
                            )
                            putExtra(
                                EXTRA_STACKTRACE,
                                info?.stackTrace ?: throwable.stackTraceString()
                            )
                        }
                        appContext.startActivity(crashIntent)
                        try {
                            Thread.sleep(250L)
                        } catch (_: InterruptedException) {
                            // Ignore interruption before terminating crashed main looper process.
                        }
                        exitProcess(1)
                    } catch (launchErr: Throwable) {
                        Log.e(CRASH_TAG, "Failed to launch CrashReportActivity", launchErr)
                        previousHandler?.uncaughtException(thread, throwable)
                    }
                }
                // Background thread errors are logged and surfaced in-app via CrashStateHolder
                // instead of terminating the app process.
            }
            handlerInstalled = true
            Log.d(CRASH_TAG, "Global uncaught exception handler installed.")
        }
    }
}

fun Throwable.stackTraceString(): String {
    val sw = StringWriter()
    val pw = PrintWriter(sw)
    printStackTrace(pw)
    pw.flush()
    return sw.toString()
}

fun Throwable.toCrashInfo(
    threadName: String = Thread.currentThread().name,
    title: String = this::class.java.simpleName
): StartupCrashInfo = StartupCrashInfo(
    title = title,
    threadName = threadName,
    message = localizedMessage?.takeIf { it.isNotBlank() } ?: message?.takeIf { it.isNotBlank() } ?: toString(),
    stackTrace = stackTraceString()
)

class CrashReportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val info = StartupCrashInfo(
            title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Van Setu Startup Error" },
            threadName = intent?.getStringExtra(EXTRA_THREAD).orEmpty().ifBlank { "main" },
            message = intent?.getStringExtra(EXTRA_MESSAGE).orEmpty().ifBlank { "Unknown error occurred." },
            stackTrace = intent?.getStringExtra(EXTRA_STACKTRACE).orEmpty().ifBlank { "No stacktrace available." }
        )

        setContent {
            MaterialTheme {
                CrashFallbackScreen(
                    crashInfo = info,
                    onRetry = {
                        val restartIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        startActivity(restartIntent)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun CrashFallbackScreen(
    crashInfo: StartupCrashInfo,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = FallbackForestDeep
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = FallbackCream),
                border = BorderStroke(2.dp, FallbackRoyalGold)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(FallbackSosRed.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Error",
                                tint = FallbackSosRed,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Van Setu • Diagnostic Mode",
                                color = FallbackForestDeep,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "એપ બંધ થવાને બદલે અહીં એરર વિગતો બતાવવામાં આવી છે",
                                color = FallbackInk.copy(alpha = 0.78f),
                                fontSize = 12.sp
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = FallbackSosRed.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, FallbackSosRed.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${crashInfo.title} (thread: ${crashInfo.threadName})",
                                color = FallbackSosRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            SelectionContainer {
                                Text(
                                    text = crashInfo.message,
                                    color = FallbackInk,
                                    fontSize = 13.sp,
                                    modifier = Modifier.testTag("crash_error_message")
                                )
                            }
                        }
                    }

                    Text(
                        text = "Stacktrace",
                        color = FallbackForestDeep,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF101914),
                        border = BorderStroke(1.dp, FallbackRoyalGold.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(12.dp)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = crashInfo.stackTrace,
                                    color = Color(0xFFE6F0EA),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.testTag("crash_stacktrace_text")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "Van Setu Error Log",
                                            crashInfo.toFormattedReport()
                                        )
                                    )
                                    Toast.makeText(context, "Error log copied", Toast.LENGTH_SHORT).show()
                                } catch (_: Throwable) {
                                    // Ignore clipboard errors inside fallback screen.
                                }
                            },
                            border = BorderStroke(1.5.dp, FallbackForestDeep),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("crash_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy error",
                                tint = FallbackForestDeep,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Error", color = FallbackForestDeep, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FallbackForestDeep,
                                contentColor = FallbackWhite
                            ),
                            border = BorderStroke(1.5.dp, FallbackRoyalGold),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("crash_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Retry",
                                tint = FallbackRoyalGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Retry App", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
