package com.bomoko.agenda

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF17233B)
private val Muted = Color(0xFF7D8798)
private val Blue = Color(0xFF536DFE)
private val Pale = Color(0xFFF4F6FC)
private val Green = Color(0xFF18A77A)
private val Orange = Color(0xFFFFA34D)

data class AgendaItem(
    val id: Long,
    val title: String,
    val detail: String,
    val date: String,
    val time: String,
    val category: String,
    val done: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AgendaApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("agenda_store", 0) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    var items by remember {
        mutableStateOf(loadItems(prefs.getString("items", null)))
    }
    var page by remember { mutableStateOf("Accueil") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AgendaItem?>(null) }
    var selectedDate by remember { mutableStateOf(today()) }

    fun persist(next: List<AgendaItem>) {
        items = next
        prefs.edit().putString("items", saveItems(next)).apply()
    }

    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            primary = Color(0xFF9EAEFF), background = Color(0xFF101827),
            surface = Color(0xFF182337), onSurface = Color(0xFFEAF0FF)
        ) else lightColorScheme(
            primary = Blue, background = Pale, surface = Color.White,
            onSurface = Ink, onSurfaceVariant = Muted
        )
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("AGENDA", fontWeight = FontWeight.Black, letterSpacing = 2.sp, fontSize = 17.sp)
                            Text("Votre temps, mieux organisé", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            dark = !dark
                            prefs.edit().putBoolean("dark", dark).apply()
                        }) {
                            Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, "Changer de thème")
                        }
                        IconButton(onClick = { page = "Paramètres" }) {
                            Icon(Icons.Default.Settings, "Paramètres")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val tabs = listOf(
                        Triple("Accueil", Icons.Default.Home, "Accueil"),
                        Triple("Calendrier", Icons.Default.CalendarMonth, "Calendrier"),
                        Triple("Tâches", Icons.Default.CheckCircle, "Tâches"),
                        Triple("Notes", Icons.Default.StickyNote2, "Notes")
                    )
                    tabs.forEach { (label, icon, route) ->
                        NavigationBarItem(
                            selected = page == route,
                            onClick = { page = route },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (page != "Paramètres") {
                    FloatingActionButton(
                        onClick = { editing = null; showEditor = true },
                        containerColor = Blue,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp)
                    ) { Icon(Icons.Default.Add, "Ajouter") }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (page) {
                    "Accueil" -> Dashboard(items, onOpenCalendar = { page = "Calendrier" }, onToggle = { item ->
                        persist(items.map { if (it.id == item.id) it.copy(done = !it.done) else it })
                    }, onEdit = { editing = it; showEditor = true }, onDelete = { item ->
                        persist(items.filterNot { it.id == item.id })
                    })
                    "Calendrier" -> CalendarPage(items, selectedDate, onDate = { selectedDate = it },
                        onToggle = { item -> persist(items.map { if (it.id == item.id) it.copy(done = !it.done) else it }) },
                        onEdit = { editing = it; showEditor = true })
                    "Tâches" -> TaskPage(items, onToggle = { item ->
                        persist(items.map { if (it.id == item.id) it.copy(done = !it.done) else it })
                    }, onEdit = { editing = it; showEditor = true }, onDelete = { item ->
                        persist(items.filterNot { it.id == item.id })
                    })
                    "Notes" -> NotesPage(items)
                    else -> SettingsPage(dark, onTheme = {
                        dark = it; prefs.edit().putBoolean("dark", it).apply()
                    }, onReset = { persist(emptyList()) })
                }
            }
        }

        if (showEditor) {
            ItemEditor(
                initial = editing,
                onDismiss = { showEditor = false },
                onSave = { value ->
                    val next = if (editing == null) items + value else items.map { if (it.id == value.id) value else it }
                    persist(next)
                    showEditor = false
                }
            )
        }
    }
}

@Composable
fun Dashboard(
    items: List<AgendaItem>,
    onOpenCalendar: () -> Unit,
    onToggle: (AgendaItem) -> Unit,
    onEdit: (AgendaItem) -> Unit,
    onDelete: (AgendaItem) -> Unit
) {
    val todayItems = items.filter { it.date == today() }.sortedBy { it.time }
    val done = todayItems.count { it.done }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(greeting(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Text("Organisez votre journée.", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Événements", todayItems.size.toString(), Icons.Default.Event, Blue, Modifier.weight(1f))
                StatCard("Terminés", "$done/${todayItems.size}", Icons.Default.TaskAlt, Green, Modifier.weight(1f))
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenCalendar),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Ink)
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PLANIFIEZ SANS STRESS", color = Color(0xFFBFCBFF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Votre agenda,\nvotre réussite.", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text("Ouvrir le calendrier  →", color = Color(0xFFBFCBFF), fontSize = 12.sp)
                    }
                    Icon(Icons.Default.CalendarMonth, null, tint = Color(0xFFBFCBFF), modifier = Modifier.size(64.dp))
                }
            }
        }
        item { SectionTitle("Aujourd'hui", "${todayItems.size} activité(s)") }
        if (todayItems.isEmpty()) {
            item { EmptyState("Votre journée est libre", "Appuyez sur + pour ajouter un événement.") }
        } else {
            items(todayItems, key = { it.id }) { item ->
                AgendaRow(item, onToggle, onEdit, onDelete)
            }
        }
        item { SectionTitle("À venir", "Prochains événements") }
        val upcoming = items.filter { it.date > today() && !it.done }.sortedWith(compareBy<AgendaItem> { it.date }.thenBy { it.time }).take(4)
        if (upcoming.isEmpty()) item { EmptyState("Rien de programmé", "Vos prochains événements apparaîtront ici.") }
        else items(upcoming, key = { it.id }) { AgendaRow(it, onToggle, onEdit, onDelete) }
    }
}

@Composable
fun CalendarPage(items: List<AgendaItem>, selectedDate: String, onDate: (String) -> Unit,
                 onToggle: (AgendaItem) -> Unit, onEdit: (AgendaItem) -> Unit) {
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val date = runCatching { sdf.parse(selectedDate) ?: Date() }.getOrDefault(Date())
    val cal = java.util.Calendar.getInstance().apply { time = date }
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.FRENCH).format(date)
    val days = (0..6).map { offset ->
        val c = java.util.Calendar.getInstance().apply {
            time = date
            set(java.util.Calendar.DAY_OF_MONTH, 1)
            add(java.util.Calendar.DAY_OF_MONTH, offset)
        }
        sdf.format(c.time)
    }
    val dayItems = items.filter { it.date == selectedDate }.sortedBy { it.time }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(monthLabel.replaceFirstChar { it.uppercase() }, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = { cal.add(java.util.Calendar.DAY_OF_MONTH, -7); onDate(sdf.format(cal.time)) }) { Icon(Icons.Default.ChevronLeft, "Précédent") }
                IconButton(onClick = { onDate(today()) }) { Icon(Icons.Default.Today, "Aujourd'hui") }
                IconButton(onClick = { cal.add(java.util.Calendar.DAY_OF_MONTH, 7); onDate(sdf.format(cal.time)) }) { Icon(Icons.Default.ChevronRight, "Suivant") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { d ->
                val n = d.takeLast(2).toIntOrNull()?.toString() ?: ""
                val active = d == selectedDate
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (active) Blue else MaterialTheme.colorScheme.surface)
                        .clickable { onDate(d) }.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(d.take(3).let { runCatching { SimpleDateFormat("EEE", Locale.FRENCH).format(sdf.parse(d)!!) }.getOrDefault(it).take(1).uppercase() },
                        color = if (active) Color.White else Muted, fontSize = 11.sp)
                    Text(n, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        SectionTitle("Programme du jour", "${dayItems.size} activité(s)")
        if (dayItems.isEmpty()) EmptyState("Aucun événement", "Ajoutez une activité avec le bouton +.")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
            items(dayItems, key = { it.id }) { AgendaRow(it, onToggle, onEdit) }
        }
    }
}

@Composable
fun TaskPage(items: List<AgendaItem>, onToggle: (AgendaItem) -> Unit, onEdit: (AgendaItem) -> Unit, onDelete: (AgendaItem) -> Unit) {
    val tasks = items.filter { it.category == "Tâche" }.sortedWith(compareBy<AgendaItem> { it.done }.thenBy { it.date })
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(16.dp))
        Text("Mes tâches", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("${tasks.count { !it.done }} tâche(s) à terminer", color = Muted)
        Spacer(Modifier.height(16.dp))
        if (tasks.isEmpty()) EmptyState("Aucune tâche", "Ajoutez une activité et choisissez la catégorie Tâche.")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
            items(tasks, key = { it.id }) { AgendaRow(it, onToggle, onEdit, onDelete) }
        }
    }
}

@Composable
fun NotesPage(items: List<AgendaItem>) {
    val notes = items.filter { it.detail.isNotBlank() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Mes notes", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Les notes ajoutées à vos activités", color = Muted)
        }
        if (notes.isEmpty()) item { EmptyState("Aucune note", "Ajoutez une description à un événement pour la retrouver ici.") }
        items(notes, key = { it.id }) { item ->
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(item.title, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Text(item.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text("${formatDate(item.date)} • ${item.time}", color = Blue, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsPage(dark: Boolean, onTheme: (Boolean) -> Unit, onReset: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Paramètres", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DarkMode, null, tint = Blue)
                Spacer(Modifier.width(12.dp))
                Text("Mode sombre", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Switch(checked = dark, onCheckedChange = onTheme)
            }
        }
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("À propos", fontWeight = FontWeight.Bold)
                Text("Agenda Smart Planner • Version 1.0.0", color = Muted, fontSize = 13.sp)
                Text("Développé avec Bomoko Solution", color = Muted, fontSize = 12.sp)
            }
        }
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.DeleteForever, null)
            Spacer(Modifier.width(8.dp))
            Text("Effacer toutes les données")
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Effacer les données ?") },
        text = { Text("Tous vos événements et tâches seront supprimés de cet appareil.") },
        confirmButton = { TextButton(onClick = { onReset(); confirm = false }) { Text("Effacer") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuler") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditor(initial: AgendaItem?, onDismiss: () -> Unit, onSave: (AgendaItem) -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var detail by remember { mutableStateOf(initial?.detail ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: today()) }
    var time by remember { mutableStateOf(initial?.time ?: "09:00") }
    var category by remember { mutableStateOf(initial?.category ?: "Personnel") }
    var error by remember { mutableStateOf(false) }
    val categories = listOf("Personnel", "Travail", "Études", "Famille", "Réunion", "Tâche", "Santé")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouvelle activité" else "Modifier l'activité", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it; error = false }, label = { Text("Titre") }, singleLine = true, isError = error, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(detail, { detail = it }, label = { Text("Description / note") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(date, { date = it }, label = { Text("Date (AAAA-MM-JJ)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(time, { time = it }, label = { Text("Heure (HH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Catégorie", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(4).forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, fontSize = 10.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.drop(4).forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, fontSize = 10.sp) })
                    }
                }
                if (error) Text("Veuillez saisir un titre.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) error = true
                else onSave(AgendaItem(initial?.id ?: System.currentTimeMillis(), title.trim(), detail.trim(), date, time, category, initial?.done ?: false))
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun AgendaRow(item: AgendaItem, onToggle: (AgendaItem) -> Unit, onEdit: (AgendaItem) -> Unit, onDelete: ((AgendaItem) -> Unit)? = null) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(48.dp).clip(CircleShape).background(categoryColor(item.category)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).clickable { onEdit(item) }) {
                Text(item.title, fontWeight = FontWeight.SemiBold, color = if (item.done) Muted else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${item.time} • ${item.category}", color = Muted, fontSize = 11.sp)
                if (item.detail.isNotBlank()) Text(item.detail, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Checkbox(checked = item.done, onCheckedChange = { onToggle(item) })
            if (onDelete != null) {
                IconButton(onClick = { onDelete(item) }) { Icon(Icons.Default.DeleteOutline, "Supprimer", tint = Muted) }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, null, tint = tint)
            Spacer(Modifier.height(12.dp))
            Text(value, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(label, fontSize = 12.sp, color = Muted)
        }
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}

@Composable
fun EmptyState(title: String, message: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.EventAvailable, null, tint = Blue, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Text(message, color = Muted, fontSize = 12.sp)
        }
    }
}

private fun categoryColor(category: String) = when (category) {
    "Travail", "Réunion" -> Blue
    "Tâche" -> Green
    "Santé" -> Orange
    else -> Color(0xFF9B7BDB)
}
private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
private fun formatDate(value: String) = runCatching {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value)?.let { SimpleDateFormat("dd MMM yyyy", Locale.FRENCH).format(it) } ?: value
}.getOrDefault(value)
private fun greeting(): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when { hour < 12 -> "Bonjour 👋"; hour < 18 -> "Bon après-midi 👋"; else -> "Bonsoir 👋" }
}
private fun saveItems(items: List<AgendaItem>): String {
    val array = JSONArray()
    items.forEach { item ->
        array.put(JSONObject().apply {
            put("id", item.id); put("title", item.title); put("detail", item.detail)
            put("date", item.date); put("time", item.time); put("category", item.category); put("done", item.done)
        })
    }
    return array.toString()
}
private fun loadItems(raw: String?): List<AgendaItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            AgendaItem(o.optLong("id"), o.optString("title"), o.optString("detail"),
                o.optString("date"), o.optString("time"), o.optString("category"), o.optBoolean("done"))
        }
    }.getOrDefault(emptyList())
}
