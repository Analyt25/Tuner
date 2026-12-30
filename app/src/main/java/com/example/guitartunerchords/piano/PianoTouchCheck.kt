package com.example.guitartunerchords.piano

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.guitartunerchords.R

/** Count contacts delivered to the key bed, not distinct pitches or generated harmony notes. */
internal class PianoTouchCheck {
    var visible by mutableStateOf(false)
        private set
    var interrupted by mutableStateOf(false)
        private set
    var current by mutableIntStateOf(0)
        private set
    var peak by mutableIntStateOf(0)
        private set
    private var warnOnCancel = true

    fun start() {
        peak = current
        interrupted = false
        visible = true
    }

    fun dismiss() {
        visible = false
        warnOnCancel = false
    }

    fun observe(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_CANCEL -> {
                // A vendor gesture can cancel two pointers before delivering the third.
                // CANCEL itself may be synthetic and contain just one pointer.
                if (current >= 2 && (visible || warnOnCancel)) {
                    interrupted = true
                    visible = true
                }
                current = 0
            }
            MotionEvent.ACTION_UP -> current = 0
            MotionEvent.ACTION_POINTER_UP -> current = event.pointerCount - 1
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) interrupted = false
                current = event.pointerCount
                peak = maxOf(peak, current)
            }
        }
    }

    fun release() { current = 0 }
}

@Composable
internal fun TouchCheckBar(check: PianoTouchCheck) {
    if (!check.visible) return
    var help by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val message = if (check.interrupted) stringResource(R.string.piano_touch_cancelled)
        else stringResource(R.string.piano_touch_count, check.current, check.peak)
    Surface(
        color = if (check.interrupted) colors.tertiaryContainer else colors.secondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("touch_check")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).testTag("touch_help")
                    .clickable(onClickLabel = stringResource(R.string.piano_touch_help)) { help = true }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.piano_touch_help), Modifier.size(20.dp))
                Text(message, style = MaterialTheme.typography.labelLarge)
            }
            IconButton(onClick = check::dismiss, modifier = Modifier.testTag("close_touch_check")) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close))
            }
        }
    }
    if (help) TouchHelpDialog { help = false }
}

@Composable
private fun TouchHelpDialog(close: () -> Unit) {
    val context = LocalContext.current
    val realme = Build.BRAND.equals("realme", true) || Build.MANUFACTURER.equals("realme", true)
    var canOpenSettings by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.piano_touch_help)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.piano_touch_explanation))
                Text(stringResource(if (realme) R.string.piano_realme_gestures else R.string.piano_system_gestures))
                Text(stringResource(R.string.piano_touch_retry))
            }
        },
        confirmButton = {
            if (canOpenSettings) {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        close()
                    } catch (_: ActivityNotFoundException) {
                        canOpenSettings = false
                    }
                }) { Text(stringResource(R.string.piano_phone_settings)) }
            }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.close)) } }
    )
}
