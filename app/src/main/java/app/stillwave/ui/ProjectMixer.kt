package app.stillwave.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.stillwave.data.MultitrackProject
import app.stillwave.data.MultitrackTrack
import app.stillwave.data.timestamp
import kotlin.math.roundToInt

@Composable
internal fun ProjectMixer(project: MultitrackProject, playing: Boolean, recording: Boolean, play: () -> Unit,
    setLaneGain: (String, Double) -> Unit, update: (String, (MultitrackTrack) -> MultitrackTrack) -> Unit, dismiss: () -> Unit) {
    var expandedId by rememberSaveable(project.id) { mutableStateOf<String?>(null) }
    val lanes = remember(project.tracks, project.laneOrder) { project.lanes.values.toList() }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mixer", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(play, enabled = lanes.isNotEmpty()) {
                        Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            if (playing) "Pause project" else "Play project")
                    }
                    IconButton(dismiss) { Icon(Icons.Outlined.Close, "Close mixer") }
                }
                LazyColumn(Modifier.fillMaxSize().testTag("mixer-levels")) {
                    lanes.forEachIndexed { laneIndex, clips ->
                        val laneId = clips.first().laneId
                        item(key = "lane-$laneId") {
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Track ${laneIndex + 1}" + if (clips.size > 1)
                                            " · ${clips.size} clips" else "",
                                            style = MaterialTheme.typography.labelSmall, color = Muted)
                                        Text(clips.first().title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconToggleButton(checked = expandedId == laneId,
                                        onCheckedChange = { expandedId = if (it) laneId else null }) {
                                        Icon(Icons.Outlined.Tune, "Clip options for track ${laneIndex + 1}")
                                    }
                                }
                                MixLevel("lane-volume-$laneId", "Volume for track ${laneIndex + 1}", project.laneGain(laneId)) {
                                    setLaneGain(laneId, it)
                                }
                                HorizontalDivider()
                            }
                        }
                        if (expandedId == laneId) itemsIndexed(clips, key = { _, clip -> "clip-${clip.id}" }) { index, clip ->
                            Column(Modifier.fillMaxWidth().padding(start = 16.dp, bottom = 12.dp)) {
                                Text("Clip ${index + 1} · ${clip.title}", style = MaterialTheme.typography.titleSmall)
                                Text("Start ${timestamp(clip.offsetMs)}", style = MaterialTheme.typography.labelSmall, color = Muted)
                                ClipVolume(clip) { gain -> update(clip.id) { it.copy(gain = gain) } }
                                ClipMixOptions(clip, recording) { update(clip.id, it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClipVolume(clip: MultitrackTrack, save: (Double) -> Unit) {
    MixLevel("volume-${clip.id}", "Volume for ${clip.title}", clip.gain, save)
}

@Composable
private fun MixLevel(id: String, label: String, gain: Double, save: (Double) -> Unit) {
    var dragging by remember(id) { mutableStateOf<Float?>(null) }
    val level = dragging ?: gain.toFloat()
    val percent = (level * 100).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$percent%", Modifier.width(52.dp), style = MaterialTheme.typography.labelMedium)
        Slider(level, { dragging = it }, valueRange = 0f..2f, onValueChangeFinished = {
            dragging?.let { save(it.toDouble()) }
            dragging = null
        },
            modifier = Modifier.weight(1f).testTag(id).semantics {
                contentDescription = label
                stateDescription = "$percent percent"
            })
    }
}

@Composable
internal fun ClipMixOptions(clip: MultitrackTrack, recording: Boolean, update: ((MultitrackTrack) -> MultitrackTrack) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(clip.muted, { update { it.copy(muted = !it.muted) } }, label = { Text("Mute clip") })
        FilterChip(clip.solo, { update { it.copy(solo = !it.solo) } }, label = { Text("Solo clip") })
        FilterChip(clip.loop, { update { it.copy(loop = !it.loop) } }, enabled = !recording, label = { Text("Repeat clip") })
    }
    Text("Mute silences this clip. Solo plays only the clips you solo, unless muted. Repeat plays this section over and over across the project.",
        style = MaterialTheme.typography.bodySmall, color = Muted)
}
