package com.himu.ai.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.himu.ai.R
import com.himu.ai.ui.theme.HimuGradient
import com.himu.ai.viewmodel.ChatViewModel

/** Replaceable avatar: swap res/drawable/yesmin_avatar.xml with your own image of the same name. */
@Composable
fun YesminAvatar(size: Dp, pulse: Boolean = false, modifier: Modifier = Modifier) {
    val scale = if (pulse) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(1f, 1.08f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s").value
    } else 1f
    Box(modifier.size(size).scale(scale).background(HimuGradient, CircleShape).padding(size / 28)) {
        Image(painterResource(R.drawable.yesmin_avatar), "Yesmin", Modifier.fillMaxSize().clip(CircleShape))
    }
}

@Composable
fun GradientCircleButton(label: String, size: Dp = 46.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(HimuGradient).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White) }
}

@Composable
fun SoftCircleButton(label: String, size: Dp = 46.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label) }
}

@Composable
fun TypingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, delayMillis = i * 150), RepeatMode.Reverse), label = "a$i")
            Box(Modifier.size(8.dp).alpha(a).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun TextEntryDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(v, { v = it }, modifier = Modifier.fillMaxWidth(), maxLines = 5) },
        confirmButton = { TextButton({ if (v.isNotBlank()) onConfirm(v) }) { Text("সংরক্ষণ") } },
        dismissButton = { TextButton(onDismiss) { Text("বাতিল") } }
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onYes) { Text("হ্যাঁ") } },
        dismissButton = { TextButton(onNo) { Text("না") } }
    )
}

/** Confirmation for sensitive local actions (open website / phone settings). */
@Composable
fun PendingActionDialog(vm: ChatViewModel) {
    val ui by vm.ui.collectAsState()
    ui.pending?.let { a ->
        ConfirmDialog("নিশ্চিত করো", "${a.describe()}?", vm::confirmPending, vm::cancelPending)
    }
}

@Composable
fun rememberMicAction(onGranted: () -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) onGranted() else Toast.makeText(ctx, "🎤 মাইক্রোফোনের অনুমতি দেওয়া হয়নি। ফোনের Settings থেকে অনুমতি দাও।", Toast.LENGTH_LONG).show()
    }
    return {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) onGranted()
        else launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}
