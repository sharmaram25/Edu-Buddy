package com.edubuddy.app.ui.feature.grades

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.edubuddy.app.AppContainer
import com.edubuddy.app.core.GradeMath
import com.edubuddy.app.data.db.GradeEntity
import com.edubuddy.app.ui.common.ChoiceChips
import com.edubuddy.app.ui.common.ConfirmDialog
import com.edubuddy.app.ui.common.EditorScaffold
import com.edubuddy.app.ui.common.EduCard
import com.edubuddy.app.ui.common.EduFab
import com.edubuddy.app.ui.common.EduTextField
import com.edubuddy.app.ui.common.EduViewModel
import com.edubuddy.app.ui.common.EmptyState
import com.edubuddy.app.ui.common.FormSection
import com.edubuddy.app.ui.common.GroupLabel
import com.edubuddy.app.ui.common.Gutter
import com.edubuddy.app.ui.common.Hairline
import com.edubuddy.app.ui.common.HeroCard
import com.edubuddy.app.ui.common.LocalMessenger
import com.edubuddy.app.ui.common.ProgressRing
import com.edubuddy.app.ui.common.SectionHeader
import com.edubuddy.app.ui.common.eduViewModel
import com.edubuddy.app.ui.navigation.GradeEditRoute
import com.edubuddy.app.ui.theme.EduTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ================================ List =======================================================

data class SemesterGrades(val number: Int, val grades: List<GradeEntity>, val average: GradeMath.Average)

data class GradesState(
    val loading: Boolean = true,
    val overall: GradeMath.Average = GradeMath.average(emptyList()),
    val semesters: List<SemesterGrades> = emptyList(),
)

private fun List<GradeEntity>.average() = GradeMath.average(map { GradeMath.Entry(it.creditTenths, it.points) })

class GradesViewModel(c: AppContainer) : EduViewModel(c) {
    val state = c.grades.grades.map { all ->
        GradesState(
            loading = false,
            overall = all.average(),
            semesters = all.groupBy { it.semester }.toSortedMap(reverseOrder()).map { (n, g) -> SemesterGrades(n, g, g.average()) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GradesState())
}

@Composable
fun GradesScreen(nav: NavHostController) {
    val vm = eduViewModel { GradesViewModel(it) }
    val st by vm.state.collectAsStateWithLifecycle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Grades & CGPA") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = { EduFab(onClick = { nav.navigate(GradeEditRoute()) }, icon = Icons.Rounded.Add, text = "Add grade") },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (!st.loading && st.semesters.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Rounded.Grade, "No grades yet",
                        "Add each course with its credits and grade to see your SGPA and CGPA. For past semesters, one entry with the total credits and SGPA is enough.",
                        actionLabel = "Add grade", onAction = { nav.navigate(GradeEditRoute()) },
                    )
                }
            }
            if (st.semesters.isNotEmpty()) {
                item { CgpaCard(st) }
                st.semesters.forEach { sem ->
                    item(key = "h${sem.number}") {
                        val sgpa = sem.average.points?.let(GradeMath::formatPoints) ?: "—"
                        GroupLabel("Semester ${sem.number} · SGPA $sgpa · ${GradeMath.formatCredits(sem.average.creditTenths)} credits")
                    }
                    item(key = "s${sem.number}") {
                        EduCard(Modifier.fillMaxWidth().padding(horizontal = Gutter), contentPadding = PaddingValues(0.dp)) {
                            sem.grades.forEachIndexed { i, g ->
                                if (i > 0) Hairline(start = 16.dp)
                                GradeRow(g) { nav.navigate(GradeEditRoute(id = g.id)) }
                            }
                        }
                    }
                }
                item { SectionHeader("Plan a target") }
                item { TargetCard(st.overall) }
            }
        }
    }
}

@Composable
private fun CgpaCard(st: GradesState) {
    val ex = EduTheme.extra
    val points = st.overall.points ?: 0
    HeroCard(Modifier.fillMaxWidth().padding(horizontal = Gutter).padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(points.toFloat() / GradeMath.MAX_POINTS, size = 76.dp, stroke = 6.dp, color = ex.onHero, trackColor = ex.heroTrack) {
                Text(GradeMath.formatPoints(points), style = MaterialTheme.typography.titleMedium, color = ex.onHero)
            }
            Spacer(Modifier.width(18.dp))
            Column {
                Text("CGPA", style = MaterialTheme.typography.labelSmall, color = ex.onHeroMuted)
                Text("${GradeMath.formatCredits(st.overall.creditTenths)} credits", style = MaterialTheme.typography.titleMedium, color = ex.onHero)
                val n = st.semesters.size
                Text("Across $n ${if (n == 1) "semester" else "semesters"}", style = MaterialTheme.typography.bodySmall, color = ex.onHeroMuted)
            }
        }
    }
}

@Composable
private fun GradeRow(g: GradeEntity, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(g.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${GradeMath.formatCredits(g.creditTenths)} credits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            GradeMath.Letter.of(g.points)?.label ?: GradeMath.formatPoints(g.points),
            style = MaterialTheme.typography.titleMedium,
            color = if (g.points == 0) EduTheme.extra.danger else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun TargetCard(current: GradeMath.Average) {
    var target by rememberSaveable { mutableStateOf("") }
    var credits by rememberSaveable { mutableStateOf("") }
    val t = GradeMath.parsePoints(target)
    val left = GradeMath.parseCredits(credits)
    EduCard(Modifier.fillMaxWidth().padding(horizontal = Gutter)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EduTextField(
                target, { target = it }, "Target CGPA", Modifier.weight(1f), placeholder = "8.50",
                error = if (target.isNotBlank() && t == null) "0 to 10" else null, keyboardType = KeyboardType.Decimal, maxLength = 5,
            )
            EduTextField(
                credits, { credits = it }, "Credits left", Modifier.weight(1f), placeholder = "40",
                error = if (credits.isNotBlank() && left == null) "Up to 500" else null, keyboardType = KeyboardType.Decimal, maxLength = 5,
            )
        }
        Spacer(Modifier.height(12.dp))
        val ex = EduTheme.extra
        val (text, color) = if (t == null || left == null) {
            "Enter a target and the credits you have left to see the average you need." to MaterialTheme.colorScheme.onSurfaceVariant
        } else when (val r = GradeMath.toReach(t, current, left)) {
            GradeMath.Target.Secured -> "You'll finish at ${GradeMath.formatPoints(t)} or above whatever happens next." to ex.success
            is GradeMath.Target.Needs -> "Average ${GradeMath.formatPoints(r.points)} over your next ${GradeMath.formatCredits(left)} credits to reach ${GradeMath.formatPoints(t)}." to MaterialTheme.colorScheme.onSurface
            is GradeMath.Target.OutOfReach -> "Not reachable in ${GradeMath.formatCredits(left)} credits. The best possible is ${GradeMath.formatPoints(r.best)}." to ex.danger
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

// ================================ Edit =======================================================

class GradeEditViewModel(c: AppContainer, private val route: GradeEditRoute) : EduViewModel(c) {
    val isNew = route.id == 0L
    var loaded by mutableStateOf(isNew)
    var title by mutableStateOf("")
    var semester by mutableIntStateOf(route.semester.coerceAtLeast(1))
    var credits by mutableStateOf("4")
    /** Null while [customPoints] is being typed instead of a letter. */
    var letter by mutableStateOf<GradeMath.Letter?>(GradeMath.Letter.A)
    var customPoints by mutableStateOf("")
    var titleError by mutableStateOf<String?>(null)
    var creditsError by mutableStateOf<String?>(null)
    var pointsError by mutableStateOf<String?>(null)
    /** Names of the user's subjects, offered as one-tap titles. */
    var suggestions by mutableStateOf<List<String>>(emptyList())
        private set

    private var original: GradeEntity? = null
    private var baseline = ""

    init {
        viewModelScope.launch {
            val existing = c.db.grades().all()
            if (isNew) {
                if (route.semester == 0) semester = existing.maxOfOrNull { it.semester } ?: 1
                val graded = existing.map { it.title.lowercase() }.toSet()
                suggestions = c.db.subjects().all().filter { !it.archived && it.name.lowercase() !in graded }.map { it.name }.sorted()
            } else {
                c.grades.get(route.id)?.let { g ->
                    original = g
                    title = g.title; semester = g.semester; credits = GradeMath.formatCredits(g.creditTenths)
                    letter = GradeMath.Letter.of(g.points)
                    if (letter == null) customPoints = GradeMath.formatPoints(g.points)
                }
                loaded = true
            }
            baseline = fp()
        }
    }

    private fun fp() = listOf(title, semester, credits, letter, customPoints).toString()
    val dirty get() = loaded && fp() != baseline

    fun save(): Boolean {
        val c10 = GradeMath.parseCredits(credits)
        val pts = letter?.points ?: GradeMath.parsePoints(customPoints)
        titleError = if (title.isBlank()) "Enter a course name" else null
        creditsError = if (c10 == null) "Enter credits, like 4 or 1.5" else null
        pointsError = if (pts == null) "Enter 0 to 10, like 8.35" else null
        if (title.isBlank() || c10 == null || pts == null) return false
        val g = (original ?: GradeEntity(semester = 1, title = "", creditTenths = 0, points = 0))
            .copy(semester = semester, title = title.trim(), creditTenths = c10, points = pts)
        write { c.grades.save(g) }
        return true
    }

    /** Clears the form for the next course of the same semester. */
    fun startNext() {
        suggestions = suggestions.filterNot { it.equals(title.trim(), ignoreCase = true) }
        title = ""
        letter = GradeMath.Letter.A
        customPoints = ""
        baseline = fp()
    }

    fun delete(onDeleted: (GradeEntity) -> Unit) {
        val o = original ?: return
        write { c.grades.delete(o) }
        onDeleted(o)
    }

    fun restore(g: GradeEntity) = write { c.grades.restore(g) }
}

@Composable
fun GradeEditScreen(route: GradeEditRoute, onBack: () -> Unit) {
    val vm = eduViewModel(key = "grade-${route.id}-${route.semester}") { GradeEditViewModel(it, route) }
    val messenger = LocalMessenger.current
    var confirmDelete by remember { mutableStateOf(false) }

    EditorScaffold(
        title = if (vm.isNew) "New grade" else "Edit grade",
        onBack = onBack,
        onSave = { if (vm.save()) { messenger.show(if (vm.isNew) "Grade added" else "Grade updated"); onBack() } },
        dirty = vm.dirty,
        onDelete = if (vm.isNew) null else ({ confirmDelete = true }),
    ) {
        Column {
            EduTextField(
                vm.title, { vm.title = it; vm.titleError = null }, "Course", placeholder = "e.g. Data Structures, or Semester 1 total",
                error = vm.titleError, capitalization = KeyboardCapitalization.Words, maxLength = 60,
            )
            if (vm.title.isBlank() && vm.suggestions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.suggestions.take(8).forEach { s ->
                        SuggestionChip(onClick = { vm.title = s; vm.titleError = null }, label = { Text(s) })
                    }
                }
            }
        }
        FormSection("Semester") {
            ChoiceChips((1..maxOf(10, vm.semester)).toList(), vm.semester, { it.toString() }, { vm.semester = it })
        }
        EduTextField(
            vm.credits, { vm.credits = it; vm.creditsError = null }, "Credits",
            error = vm.creditsError, keyboardType = KeyboardType.Decimal, maxLength = 5,
        )
        FormSection("Grade") {
            val options: List<GradeMath.Letter?> = GradeMath.Letter.entries + null
            ChoiceChips(
                options, vm.letter,
                label = { if (it == null) "Points" else "${it.label} · ${it.points / 100}" },
                onSelect = { vm.letter = it; vm.pointsError = null },
            )
            if (vm.letter == null) {
                Spacer(Modifier.height(8.dp))
                EduTextField(
                    vm.customPoints, { vm.customPoints = it; vm.pointsError = null }, "Grade points or SGPA", placeholder = "8.35",
                    error = vm.pointsError, keyboardType = KeyboardType.Decimal, maxLength = 5,
                )
            }
        }
        if (vm.isNew) {
            OutlinedButton(
                onClick = { val name = vm.title.trim(); if (vm.save()) { vm.startNext(); messenger.show("$name added") } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save and add another") }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            "Delete grade?", "“${vm.title}” will no longer count towards your CGPA.", "Delete", destructive = true,
            onConfirm = { vm.delete { g -> messenger.undo("Grade deleted") { vm.restore(g) } }; onBack() },
            onDismiss = { confirmDelete = false },
        )
    }
}
