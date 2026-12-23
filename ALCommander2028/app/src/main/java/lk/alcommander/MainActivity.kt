package lk.alcommander

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.navigation.compose.*
import kotlinx.coroutines.*
import java.time.*

val subjects = listOf("Combined Maths" to Color(0xFF66A8FF), "Physics" to Color(0xFF55D69E), "Chemistry" to Color(0xFFFFBD69))
val stages = listOf("Not started", "Learning", "Theory completed", "Practising", "Revision required", "Exam ready")
// "Revision required" counts the same as "Practising"
fun progress(t: List<Topic>) = if (t.isEmpty()) 0f else t.sumOf { listOf(0, 1, 2, 3, 3, 4)[it.stage] } / (4f * t.size)
fun hms(s: Long) = "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState); enableEdgeToEdge()
  val dao = Db.get(this).dao()
  setContent {
   MaterialTheme(darkColorScheme(primary = Color(0xFF55D69E), background = Color(0xFF090E17), surface = Color(0xFF111A28),
    surfaceVariant = Color(0xFF172235), surfaceContainer = Color(0xFF111A28), surfaceContainerHighest = Color(0xFF172235),
    onBackground = Color(0xFFEEF4FF), onSurface = Color(0xFFEEF4FF), onSurfaceVariant = Color(0xFF91A1B8))) { App(dao) }
  }
 }
}

@Composable fun App(dao: AppDao) {
 val nav = rememberNavController()
 val current = nav.currentBackStackEntryAsState().value?.destination?.route
 val topics by dao.topics().collectAsState(emptyList())
 val sessions by dao.sessions().collectAsState(emptyList())
 Scaffold(bottomBar = {
  NavigationBar {
   listOf("Home" to Icons.Default.Home, "Syllabus" to Icons.Default.CheckCircle, "Focus" to Icons.Default.PlayArrow).forEach { (r, icon) ->
    NavigationBarItem(current == r, { nav.navigate(r) { popUpTo("Home"); launchSingleTop = true } }, { Icon(icon, r) }, label = { Text(r) })
   }
  }
 }) { pad ->
  NavHost(nav, "Home", Modifier.padding(pad).padding(horizontal = 16.dp)) {
   composable("Home") { Home(topics, sessions) }
   composable("Syllabus") { Syllabus(dao, topics) }
   composable("Focus") { Focus(dao, sessions) }
  }
 }
}

@Composable fun Panel(content: @Composable ColumnScope.() -> Unit) =
 Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp), content = content) }

@Composable fun Home(topics: List<Topic>, sessions: List<Session>) {
 val c = LocalContext.current
 val prefs = remember { c.getSharedPreferences("settings", 0) }
 var exam by remember { mutableLongStateOf(prefs.getLong("exam", -1)) }
 var now by remember { mutableStateOf(LocalDateTime.now()) }
 LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(1000) } }
 val today = now.toLocalDate().toEpochDay()
 val days = sessions.map { it.day }.toSet()
 var d = if (today in days) today else today - 1
 var streak = 0
 while (d in days) { streak++; d-- }
 LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
  item { Text("Ayubowan, commander", style = MaterialTheme.typography.headlineMedium); Text("Your syllabus. Your time. Your progress.") }
  item { Panel {
   if (exam < 0) Text("Set your exam date once it’s confirmed") else {
    val left = Duration.between(now, LocalDate.ofEpochDay(exam).atStartOfDay()).seconds.coerceAtLeast(0)
    Text("${left / 86400} days ${hms(left % 86400)}", style = MaterialTheme.typography.headlineLarge)
    Text("until ${LocalDate.ofEpochDay(exam)}")
   }
   Button({
    val s = if (exam < 0) LocalDate.now() else LocalDate.ofEpochDay(exam)
    DatePickerDialog(c, { _, y, m, day -> exam = LocalDate.of(y, m + 1, day).toEpochDay(); prefs.edit().putLong("exam", exam).apply() },
     s.year, s.monthValue - 1, s.dayOfMonth).show()
   }) { Text("Set exam date") }
  } }
  item { Panel {
   Text("Today ${hms(sessions.filter { it.day == today }.sumOf { it.seconds })}")
   Text("Total ${hms(sessions.sumOf { it.seconds })}")
   Text("Streak: $streak days")
  } }
  items(subjects) { (name, color) ->
   val p = progress(topics.filter { it.subject == name })
   Panel { Text("$name  ${(p * 100).toInt()}%"); LinearProgressIndicator({ p }, Modifier.fillMaxWidth(), color = color) }
  }
 }
}

@Composable fun SubjectChips(selected: String, enabled: Boolean = true, pick: (String) -> Unit) =
 LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
  items(subjects) { (n, _) -> FilterChip(selected == n, { pick(n) }, { Text(n) }, enabled = enabled) }
 }

@Composable fun Syllabus(dao: AppDao, all: List<Topic>) {
 val scope = rememberCoroutineScope()
 var subject by remember { mutableStateOf(subjects[0].first) }
 var chapter by remember { mutableStateOf("") }
 var name by remember { mutableStateOf("") }
 val list = all.filter { it.subject == subject }
 LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
  item {
   SubjectChips(subject) { subject = it }
   OutlinedTextField(chapter, { chapter = it }, Modifier.fillMaxWidth(), label = { Text("Chapter") })
   OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Topic") })
   Button({ val t = Topic(subject = subject, chapter = chapter.trim(), name = name.trim()); scope.launch { dao.save(t) }; name = "" },
    enabled = chapter.isNotBlank() && name.isNotBlank()) { Text("Add topic") }
  }
  if (list.isEmpty()) item { Text("No topics yet. Add one from your official syllabus.") }
  items(list, key = { it.id }) { t -> Panel {
   Row { Column(Modifier.weight(1f)) { Text(t.name); Text(t.chapter) }
    IconButton({ scope.launch { dao.delete(t) } }) { Icon(Icons.Default.Delete, "Delete ${t.name}") } }
   OutlinedButton({ scope.launch { dao.save(t.copy(stage = (t.stage + 1) % stages.size)) } }) { Text(stages[t.stage]) }
  } }
 }
}

// Timer state is saved as timestamps, so it survives the app being closed
@Composable fun Focus(dao: AppDao, sessions: List<Session>) {
 val c = LocalContext.current
 val p = remember { c.getSharedPreferences("timer", 0) }
 val scope = rememberCoroutineScope()
 var id by remember { mutableLongStateOf(p.getLong("id", 0)) }
 var from by remember { mutableLongStateOf(p.getLong("from", 0)) }
 var done by remember { mutableLongStateOf(p.getLong("done", 0)) }
 var subject by remember { mutableStateOf(p.getString("subject", subjects[0].first)!!) }
 var minutes by remember { mutableStateOf(p.getString("minutes", "25")!!) }
 var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
 val target = (minutes.toLongOrNull() ?: 0) * 60
 val spent = (done + if (from > 0) (now - from) / 1000 else 0).coerceIn(0, target)
 fun persist() = p.edit().putLong("id", id).putLong("from", from).putLong("done", done)
  .putString("subject", subject).putString("minutes", minutes).apply()
 fun finish() {
  if (spent > 0) {
   val end = if (from > 0) minOf(System.currentTimeMillis(), from + (target - done) * 1000) else System.currentTimeMillis()
   val s = Session(id, subject, spent, Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay())
   scope.launch { dao.add(s) }
  }
  id = 0; from = 0; done = 0; persist()
 }
 LaunchedEffect(from) { while (from > 0) { now = System.currentTimeMillis(); delay(500) } }
 LaunchedEffect(spent) { if (id > 0 && spent >= target) finish() }
 LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
  item {
   SubjectChips(subject, id == 0L) { subject = it }
   OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, enabled = id == 0L, label = { Text("Minutes (25 = one Pomodoro)") })
   Text(hms(target - spent), style = MaterialTheme.typography.displayLarge)
   Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button({
     now = System.currentTimeMillis()
     if (from > 0) { done = spent; from = 0 } else { if (id == 0L) id = now; from = now }
     persist()
    }, enabled = target > 0) { Text(if (from > 0) "Pause" else if (id > 0) "Resume" else "Start") }
    if (id > 0) OutlinedButton({ finish() }) { Text("Finish and save") }
   }
  }
  if (sessions.isEmpty()) item { Text("Finished sessions appear here.") }
  items(sessions) { Panel { Text("${it.subject}  ${hms(it.seconds)}"); Text("${LocalDate.ofEpochDay(it.day)}") } }
 }
}
