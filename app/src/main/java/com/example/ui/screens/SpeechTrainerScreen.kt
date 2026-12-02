package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalStrings
import com.example.core.util.StudioFormatters
import com.example.domain.SpeechCategory
import com.example.domain.SpeechExercise
import com.example.domain.SpeechTrainerCatalog
import com.example.ui.components.SpeechExerciseVisualStage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.viewmodel.SpeechTrainerUiState
import com.example.ui.viewmodel.SpeechTrainerViewModel

/**
 * Adaptive Broadcast Speech & Articulation Trainer:
 * - Compact Phone (e.g. Galaxy S26 Ultra): Clean vertical exercise catalog -> full-screen interactive trainer.
 * - Medium Foldable / Landscape: 2-column exercise grid -> interactive trainer.
 * - Expanded Tablet (e.g. Galaxy Tab S11): Canonical Two-Pane List-Detail layout showing catalog + live visual trainer side-by-side!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechTrainerScreen(
    viewModel: SpeechTrainerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val s = LocalStrings.current
    val adaptive = LocalAdaptiveLayout.current

    val allExercises = remember(s.language) { SpeechTrainerCatalog.exercisesFor(s.language) }
    val filteredExercises = remember(allExercises, state.selectedCategory) {
        state.selectedCategory?.let { cat -> allExercises.filter { it.category == cat } } ?: allExercises
    }
    val activeExercise = remember(allExercises, state.activeExerciseId, adaptive.isTwoPaneSupported) {
        allExercises.firstOrNull { it.id == state.activeExerciseId }
            ?: if (adaptive.isTwoPaneSupported) allExercises.firstOrNull() else null
    }

    // On Compact/Medium screens, show dedicated full-screen interactive exercise trainer when selected
    if (!adaptive.isTwoPaneSupported && state.activeExerciseId != null && activeExercise != null) {
        BackHandler { viewModel.closeActiveExercise() }
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = viewModel::closeActiveExercise,
                            modifier = Modifier.testTag("trainer_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = activeExercise.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.isGuidedWarmup) {
                                Text(
                                    text = "${s.trainerQuickWarmupTitle} · ${state.warmupStepIndex + 1}/${SpeechTrainerCatalog.quickWarmupOrder.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioPrimaryBlue
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        ) { padding ->
            ExerciseDetailPane(
                exercise = activeExercise,
                state = state,
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(s.trainerTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            s.trainerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (prefs.completedWarmupCount > 0) {
                        Surface(
                            color = StudioEmerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, null, tint = StudioEmerald, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${prefs.completedWarmupCount}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        if (adaptive.isTwoPaneSupported) {
            // Canonical Tablet List-Detail Layout (Galaxy Tab S11 / Expanded >= 840dp)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                ) {
                    item(key = "warmup_hero") {
                        WarmupHeroCard(
                            completedCount = prefs.completedWarmupCount,
                            onStart = { viewModel.startGuidedWarmup(s.language) }
                        )
                    }
                    if (state.warmupCompletedBanner) {
                        item(key = "warmup_done") {
                            WarmupCompletedCard(onDismiss = viewModel::dismissWarmupCompleteBanner)
                        }
                    }
                    item(key = "categories") {
                        CategoryFilterStrip(
                            selected = state.selectedCategory,
                            onSelect = viewModel::selectCategory
                        )
                    }
                    items(filteredExercises, key = { it.id }) { ex ->
                        ExerciseCatalogCard(
                            exercise = ex,
                            isSelected = activeExercise?.id == ex.id,
                            isDoneToday = ex.id in state.completedExerciseIdsToday,
                            onClick = { viewModel.openExercise(ex) }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Box(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                ) {
                    if (activeExercise != null) {
                        ExerciseDetailPane(
                            exercise = activeExercise,
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        } else {
            // Compact Phone (1 col) & Medium Foldable/Landscape (2 cols) Adaptive Grid
            val columns = adaptive.gridColumns.coerceAtMost(2)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(
                        horizontal = adaptive.horizontalPadding,
                        vertical = 12.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = adaptive.contentMaxWidth)
                ) {
                    item(key = "warmup_hero", span = { GridItemSpan(maxLineSpan) }) {
                        WarmupHeroCard(
                            completedCount = prefs.completedWarmupCount,
                            onStart = { viewModel.startGuidedWarmup(s.language) }
                        )
                    }
                    if (state.warmupCompletedBanner) {
                        item(key = "warmup_done", span = { GridItemSpan(maxLineSpan) }) {
                            WarmupCompletedCard(onDismiss = viewModel::dismissWarmupCompleteBanner)
                        }
                    }
                    item(key = "categories", span = { GridItemSpan(maxLineSpan) }) {
                        CategoryFilterStrip(
                            selected = state.selectedCategory,
                            onSelect = viewModel::selectCategory
                        )
                    }
                    items(filteredExercises, key = { it.id }) { ex ->
                        ExerciseCatalogCard(
                            exercise = ex,
                            isSelected = false,
                            isDoneToday = ex.id in state.completedExerciseIdsToday,
                            onClick = { viewModel.openExercise(ex) }
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmupHeroCard(
    completedCount: Int,
    onStart: () -> Unit
) {
    val s = LocalStrings.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, StudioPrimaryBlue.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.trainerQuickWarmupTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioPrimaryBlue,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (completedCount > 0) {
                    Text(
                        text = "${s.trainerCompletedBadge}: $completedCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioEmerald
                    )
                }
            }
            Text(
                text = s.trainerQuickWarmupDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trainer_start_warmup_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.trainerStartWarmupBtn)
            }
        }
    }
}

@Composable
private fun WarmupCompletedCard(onDismiss: () -> Unit) {
    val s = LocalStrings.current
    Surface(
        color = StudioEmerald.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onDismiss)
            .testTag("trainer_warmup_done_banner")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.CheckCircle, null, tint = StudioEmerald, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(s.trainerWarmupCompleteTitle, style = MaterialTheme.typography.titleSmall, color = StudioEmerald)
                Text(s.trainerWarmupCompleteDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun CategoryFilterStrip(
    selected: SpeechCategory?,
    onSelect: (SpeechCategory?) -> Unit
) {
    val s = LocalStrings.current
    val chips = listOf(
        null to s.trainerCatAll,
        SpeechCategory.ARTICULATION to s.trainerCatArticulation,
        SpeechCategory.BREATHING to s.trainerCatBreathing,
        SpeechCategory.RESONANCE to s.trainerCatResonance,
        SpeechCategory.DICTION to s.trainerCatDiction
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(chips) { (cat, label) ->
            FilterChip(
                selected = selected == cat,
                onClick = { onSelect(cat) },
                label = { Text(label, maxLines = 1, softWrap = false) }
            )
        }
    }
}

@Composable
private fun ExerciseCatalogCard(
    exercise: SpeechExercise,
    isSelected: Boolean,
    isDoneToday: Boolean,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) StudioSurfaceElevated else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) StudioPrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("trainer_exercise_${exercise.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = exercise.illustrationRes),
                contentDescription = exercise.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(92.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioBg)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = categoryLabel(exercise.category, s).uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = StudioPrimaryBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "· ${StudioFormatters.formatSecondsMmSs(exercise.durationSec)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isDoneToday) {
                        Icon(Icons.Default.CheckCircle, null, tint = StudioEmerald, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = exercise.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = exercise.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ExerciseDetailPane(
    exercise: SpeechExercise,
    state: SpeechTrainerUiState,
    viewModel: SpeechTrainerViewModel,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val totalMs = exercise.durationSec * 1000L
    val remainingSec = ((totalMs - state.elapsedMs).coerceAtLeast(0L) + 999L).toInt() / 1000
    val overallProgress = (state.elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val phase = viewModel.currentPhaseFor(exercise)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Visual Diagram + Live Animated Phase Pacer
        SpeechExerciseVisualStage(
            exercise = exercise,
            phase = phase,
            isRunning = state.isRunning,
            overallProgress = overallProgress
        )

        // 2. Timer Readout & Guided Transport Controls
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.isExerciseFinished) s.trainerExerciseDone else exercise.targetArea,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.isExerciseFinished) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = StudioFormatters.formatSecondsMmSs(remainingSec),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isRunning) StudioPrimaryBlue else MaterialTheme.colorScheme.onSurface
                    )
                }

                LinearProgressIndicator(
                    progress = { overallProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Reset
                    TrainerRoundButton(
                        icon = Icons.Default.Replay,
                        label = s.trainerResetExercise,
                        onClick = viewModel::resetExercise,
                        tag = "trainer_reset_btn"
                    )
                    // Hero Play / Pause
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(if (state.isRunning) StudioSurfaceElevated else StudioPrimaryBlue)
                                .then(
                                    if (state.isRunning) Modifier.border(2.dp, StudioPrimaryBlue, CircleShape)
                                    else Modifier
                                )
                                .clickable { viewModel.togglePlayPause(exercise) }
                                .testTag("trainer_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isRunning) s.trainerPauseExercise else s.trainerStartExercise,
                                tint = if (state.isRunning) StudioTextPrimary else Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = if (state.isRunning) s.trainerPauseExercise else s.trainerStartExercise,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioTextSecondary
                        )
                    }
                    // Next (in Warm-Up sequence) or Done
                    TrainerRoundButton(
                        icon = if (state.isGuidedWarmup) Icons.Default.SkipNext else Icons.Default.CheckCircle,
                        label = if (state.isGuidedWarmup) s.trainerNextExercise else s.confirm,
                        tint = if (state.isGuidedWarmup) StudioEmerald else StudioPrimaryBlue,
                        onClick = {
                            if (state.isGuidedWarmup) {
                                viewModel.advanceGuidedWarmup(s.language)
                            } else {
                                viewModel.closeActiveExercise()
                            }
                        },
                        tag = "trainer_next_or_done_btn"
                    )
                }
            }
        }

        // 3. Practice Lines (for Cork Speaking & Tongue Twisters) in crisp teleprompter-grade readability
        if (exercise.practiceLines.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0E0E10)),
                border = BorderStroke(1.dp, StudioPrimaryBlue.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = s.trainerPracticeLinesTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioPrimaryBlue
                    )
                    exercise.practiceLines.forEach { line ->
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFFF3F4F6),
                            lineHeight = 26.sp
                        )
                    }
                }
            }
        }

        // 4. Step-by-step How-To Instructions
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.trainerHowToTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                exercise.steps.forEachIndexed { idx, step ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            color = StudioPrimaryBlue.copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StudioPrimaryBlue
                                )
                            }
                        }
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5. Common Mistake Callout
        Surface(
            color = StudioAmber.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Warning, null, tint = StudioAmber, modifier = Modifier.size(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.trainerCommonMistakeTitle, style = MaterialTheme.typography.labelLarge, color = StudioAmber)
                    Text(exercise.commonMistake, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TrainerRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = StudioTextPrimary,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(StudioSurfaceVariant)
                .border(1.dp, StudioOutline, CircleShape)
                .clickable(onClick = onClick)
                .testTag(tag)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
    }
}

private fun categoryLabel(cat: SpeechCategory, s: AppStrings): String = when (cat) {
    SpeechCategory.ARTICULATION -> s.trainerCatArticulation
    SpeechCategory.BREATHING -> s.trainerCatBreathing
    SpeechCategory.RESONANCE -> s.trainerCatResonance
    SpeechCategory.DICTION -> s.trainerCatDiction
}
