package de.healthbuddy.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

private val dFmt = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN)

/** Womit die aktuelle Messung verglichen wird. */
enum class CompareWith(val label: String) { FIRST("Start"), MONTH("vor 30 Tagen"), PREVIOUS("letzte") }

@Composable
fun BodyScreen(vm: MainViewModel, onPhotoCamera: () -> Unit = {}, onPhotoGallery: () -> Unit = {}) {
    var compare by rememberSaveable { mutableStateOf(CompareWith.FIRST) }
    var measuring by remember { mutableStateOf(false) }
    var part by remember { mutableStateOf<BodyPart?>(null) }
    var editing by remember { mutableStateOf<BodyMeasurement?>(null) }
    BodyContent(
        measurements = vm.body,
        compare = compare,
        onCompare = { compare = it },
        onMeasure = { measuring = true },
        onDelete = { vm.deleteBody(it) },
        direction = vm.prefs.direction,
        showPrevious = vm.prefs.showPreviousOutline,
        composition = vm.composition,
        photos = photoItems(vm),
        onPhotoCamera = onPhotoCamera, onPhotoGallery = onPhotoGallery, onComparePhotos = { vm.openDetail("photos") },
        onPart = { part = it }, onEdit = { editing = it },
    )
    part?.let { p ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { part = null }) {
            GirthWindow(p, vm.body, onClose = { part = null }, onMeasure = { part = null; measuring = true })
        }
    }
    editing?.let { m ->
        MeasureDialog(
            last = m, title = "Messung vom ${m.date.format(dFmt)}",
            onDismiss = { editing = null },
            onSave = { vm.updateBody(m, it); editing = null },
        )
    }
    if (measuring) {
        MeasureDialog(
            last = vm.body.lastOrNull(),
            onDismiss = { measuring = false },
            onSave = { vm.addBody(it); measuring = false },
        )
    }
}

private fun pickReference(list: List<BodyMeasurement>, mode: CompareWith): BodyMeasurement? {
    if (list.size < 2) return null
    val current = list.last()
    val earlier = list.dropLast(1)
    return when (mode) {
        CompareWith.FIRST -> earlier.first()
        CompareWith.PREVIOUS -> earlier.last()
        // nur Messungen mit echtem Abstand (sonst "vor 30 Tagen" = vorgestern)
        CompareWith.MONTH -> earlier.filter { ChronoUnit.DAYS.between(it.date, current.date) >= 21 }.minByOrNull {
            kotlin.math.abs(ChronoUnit.DAYS.between(it.date, current.date) - 30)
        } ?: earlier.first()
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun BodyContent(
    measurements: List<BodyMeasurement>,
    compare: CompareWith,
    onCompare: (CompareWith) -> Unit,
    onMeasure: () -> Unit,
    onDelete: (Long) -> Unit,
    direction: de.healthbuddy.app.goal.GoalDirection = de.healthbuddy.app.goal.GoalDirection.LOSE,
    showPrevious: Boolean = true,
    composition: de.healthbuddy.app.analysis.CompositionReport? = null,
    photos: List<PhotoItem>? = null,
    onPhotoCamera: () -> Unit = {},
    onPhotoGallery: () -> Unit = {},
    onComparePhotos: () -> Unit = {},
    onPart: (BodyPart) -> Unit = {},
    onEdit: (BodyMeasurement) -> Unit = {},
) {
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val current = measurements.lastOrNull()
    val reference = pickReference(measurements, compare)

    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item { Text("Körper", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }

        item {
            SectionCard("Dein Avatar", Icons.Default.Accessibility, Palette.Voice) {
                if (current == null) {
                    Text("Miss deine Umfänge mit einem Maßband, dann entsteht hier deine Figur. Bei jeder neuen Messung siehst du dahinter, wie es vorher war.")
                    Spacer(Modifier.height(8.dp))
                    BodyAvatar(current = emptyMap(), previous = null, onPart = onPart)
                } else {
                    Text(
                        if (reference == null) "Stand ${current.date.format(dFmt)}"
                        else "Farbig: ${current.date.format(dFmt)}  ·  dahinter: ${reference.date.format(dFmt)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    BodyAvatar(current = current.values, previous = reference?.values, direction = direction, showPrevious = showPrevious, onPart = onPart)
                    if (measurements.size >= 2) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Vergleich:", style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterVertically))
                            CompareWith.entries.forEach { c ->
                                FilterChip(selected = c == compare, onClick = { onCompare(c) }, label = { Text(c.label) })
                            }
                        }
                    }
                    reference?.let { ref ->
                        val gain = direction == de.healthbuddy.app.goal.GoalDirection.GAIN
                        // beim Zunehmen zählt Zuwachs an Brust, Arm und Beinen, beim Abnehmen weniger Umfang
                        val parts = if (gain) listOf(BodyPart.CHEST, BodyPart.UPPER_ARM, BodyPart.THIGH, BodyPart.CALF)
                        else BodyPart.entries.filter { it != BodyPart.UPPER_ARM }
                        val total = parts.sumOf { p ->
                            val a = current.values[p]
                            val b = ref.values[p]
                            if (a != null && b != null) a - b else 0.0
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when {
                                gain && total > 0 -> String.format(Locale.GERMANY, "Zusammen %.1f cm mehr an Brust, Arm und Beinen. Stark! 💪", total)
                                !gain && total < 0 -> String.format(Locale.GERMANY, "Zusammen %.1f cm weniger Umfang. Stark! 💪", -total)
                                else -> String.format(Locale.GERMANY, "Zusammen %+.1f cm. Umfänge ändern sich langsam, bleib dran.", total)
                            },
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                // „Messungen“ ist immer die letzte Karte
                                .clickable(onClickLabel = "Alle Messungen ansehen") { scope.launch { list.animateScrollToItem((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) } }
                                .padding(vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = onMeasure, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Straighten, contentDescription = null)
                    Text("  Neu messen")
                }
            }
        }

        photos?.let { shots -> item { ProgressPhotoCard(shots, java.time.LocalDate.now(), onPhotoCamera, onPhotoGallery, onComparePhotos) } }

        item { CompositionCard(composition) }

        if (measurements.isNotEmpty()) {
            item {
                SectionCard("Messungen", Icons.Default.History, Palette.Weight) {
                    measurements.reversed().forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .clickable(onClickLabel = "Messung korrigieren") { onEdit(m) }.padding(vertical = 6.dp),
                            ) {
                                Text(m.date.format(dFmt), fontWeight = FontWeight.SemiBold)
                                Text(
                                    BodyPart.entries.mapNotNull { p -> m.values[p]?.let { "${p.label} " + String.format(Locale.GERMANY, "%.1f", it) } }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            IconButton(onClick = { onDelete(m.id) }) { Icon(Icons.Default.Delete, contentDescription = "Löschen") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasureDialog(last: BodyMeasurement?, onDismiss: () -> Unit, title: String = "Umfänge messen (cm)", onSave: (Map<BodyPart, Double>) -> Unit) {
    val fields = remember {
        mutableStateMapOf<BodyPart, String>().apply {
            BodyPart.entries.forEach { p -> put(p, last?.values?.get(p)?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "") }
        }
    }
    val parsed = fields.mapNotNull { (p, v) -> v.toNumber()?.takeIf { it in 10.0..250.0 }?.let { p to it } }.toMap()
    // Tippfehler nicht still überspringen: Feld rot und Speichern aus
    val bad = fields.filter { (p, v) -> v.isNotBlank() && p !in parsed }.keys
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Maßband waagerecht, eng anliegend aber nicht einschnüren. Leere Felder werden übersprungen.", style = MaterialTheme.typography.bodySmall)
                BodyPart.entries.forEach { p ->
                    OutlinedTextField(
                        value = fields[p] ?: "",
                        onValueChange = { fields[p] = it },
                        label = { Text(p.label) },
                        isError = p in bad,
                        supportingText = { Text(if (p in bad) "Bitte 10 bis 250 cm" else p.hint) },
                        keyboardOptions = numberKeyboard,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = parsed.isNotEmpty() && bad.isEmpty(), onClick = { onSave(parsed) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
