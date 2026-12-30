package com.example.guitartunerchords.piano

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.guitartunerchords.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Each preview strikes the whole voicing, including any notes shared with the last one. */
@Composable
internal fun rememberPianoPreview(a4: Double): (Set<Int>) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember(context) {
        PianoPlayer(context) {
            Toast.makeText(context, R.string.piano_output_error, Toast.LENGTH_SHORT).show()
        }
    }
    var release by remember(player) { mutableStateOf<Job?>(null) }
    DisposableEffect(player) { onDispose { player.close() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        release?.cancel()
        player.stopAll()
    }
    return { notes ->
        release?.cancel()
        player.setKeys(emptySet(), a4)
        player.setKeys(notes, a4)
        release = scope.launch {
            delay(1_500)
            player.setKeys(emptySet(), a4)
        }
    }
}
