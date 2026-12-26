package com.droply.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droply.app.ui.theme.DroplyAppTheme
import com.droply.app.ui.theme.DroplyTheme

class CrashReportActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TRACE = "extra_trace"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra(EXTRA_TRACE) ?: "Unknown startup error"
        setContent {
            DroplyAppTheme {
                CrashScreen(
                    trace = trace,
                    onRestart = {
                        val launch = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        startActivity(launch)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun CrashScreen(trace: String, onRestart: () -> Unit) {
    val context = LocalContext.current
    val colors = DroplyTheme.colors

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.bgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Droply Startup Error",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.statusError
            )
            Text(
                text = "Something failed while starting Droply. Copy this log and share it so it can be fixed immediately:",
                fontSize = 13.sp,
                color = colors.textSecondary
            )
            Surface(
                color = colors.surfaceCard,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Text(
                    text = trace,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Droply Crash Log", trace))
                        Toast.makeText(context, "Crash log copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Copy Log", color = colors.textPrimary)
                }
                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restart App", color = Color.White)
                }
            }
        }
    }
}
