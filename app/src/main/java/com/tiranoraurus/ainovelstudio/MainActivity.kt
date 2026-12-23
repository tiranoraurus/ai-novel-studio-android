package com.tiranoraurus.ainovelstudio

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

data class Novel(val id: Long, val title: String, val synopsis: String, val manuscript: String, val updatedAt: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovelStudioApp() }
    }
}

private fun loadNovels(context: Context): List<Novel> {
    val raw = context.getSharedPreferences("novel_studio", Context.MODE_PRIVATE).getString("novels", "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            Novel(item.optLong("id"), item.optString("title"), item.optString("synopsis"), item.optString("manuscript"), item.optLong("updatedAt"))
        }.sortedByDescending { it.updatedAt }
    } catch (_: Exception) { emptyList() }
}

private fun saveNovels(context: Context, novels: List<Novel>) {
    val array = JSONArray()
    novels.forEach { n ->
        array.put(JSONObject().apply {
            put("id", n.id); put("title", n.title); put("synopsis", n.synopsis)
            put("manuscript", n.manuscript); put("updatedAt", n.updatedAt)
        })
    }
    context.getSharedPreferences("novel_studio", Context.MODE_PRIVATE).edit().putString("novels", array.toString()).apply()
}

private val Paper = Color(0xFFF6F3EE)
private val Ink = Color(0xFF202B3C)
private val MutedInk = Color(0xFF667085)
private val Accent = Color(0xFFB87945)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelStudioApp() {
    val context = LocalContext.current
    val novels = remember { mutableStateListOf<Novel>().apply { addAll(loadNovels(context)) } }
    var selected by remember { mutableStateOf<Novel?>(null) }
    var createDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newSynopsis by remember { mutableStateOf("") }
    var newManuscript by remember { mutableStateOf("") }

    MaterialTheme(colorScheme = lightColorScheme(primary = Ink, onPrimary = Color.White, secondary = Accent, background = Paper, surface = Color.White, onSurface = Ink)) {
        Scaffold(
            containerColor = Paper,
            topBar = {
                TopAppBar(
                    title = { Column {
                        Text("AI NOVEL STUDIO", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Ink)
                        Text(if (selected == null) "WORKSPACE PENULIS" else "EDITOR NASKAH", style = MaterialTheme.typography.labelSmall, color = MutedInk)
                    } },
                    navigationIcon = {
                        if (selected != null) TextButton(onClick = { selected?.let { saveOne(context, novels, it) }; selected = null }) {
                            Text("‹  Kembali", color = Ink)
                        }
                    },
                    actions = {
                        if (selected != null) TextButton(onClick = { selected?.let { saveOne(context, novels, it) } }) {
                            Text("Simpan", fontWeight = FontWeight.Bold, color = Accent)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Paper)
                )
            },
            floatingActionButton = {
                if (selected == null) ExtendedFloatingActionButton(
                    onClick = { newTitle = ""; newSynopsis = ""; newManuscript = ""; createDialog = true },
                    containerColor = Ink, contentColor = Color.White, shape = RoundedCornerShape(18.dp)
                ) { Text("+  Novel Baru", fontWeight = FontWeight.Bold) }
            }
        ) { padding ->
            if (selected == null) {
                LibraryScreen(novels, Modifier.padding(padding), onOpen = { selected = it }, onCreate = {
                    newTitle = ""; newSynopsis = ""; newManuscript = ""; createDialog = true
                })
            } else {
                NovelEditor(
                    novel = selected!!, modifier = Modifier.padding(padding),
                    onSave = { updated -> saveOne(context, novels, updated); selected = updated },
                    onDelete = { id -> novels.removeAll { it.id == id }; saveNovels(context, novels); selected = null }
                )
            }
        }
    }

    if (createDialog) AlertDialog(
        onDismissRequest = { createDialog = false },
        title = { Text("Buat proyek novel", fontWeight = FontWeight.Bold) },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(newTitle, { newTitle = it }, label = { Text("Judul novel") }, placeholder = { Text("Masukkan judul") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(newSynopsis, { newSynopsis = it }, label = { Text("Sinopsis / premis (opsional)") }, placeholder = { Text("Gambaran cerita novel Anda") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(newManuscript, { newManuscript = it }, label = { Text("Naskah cerita (opsional)") }, placeholder = { Text("Mulai tulis cerita atau bab pertama di sini...") }, minLines = 6, modifier = Modifier.fillMaxWidth())
        } },
        confirmButton = { Button(enabled = newTitle.isNotBlank(), onClick = {
            val now = System.currentTimeMillis()
            val novel = Novel(now, newTitle.trim(), newSynopsis.trim(), newManuscript.trim(), now)
            novels.add(0, novel); saveNovels(context, novels); selected = novel; createDialog = false
        }) { Text("Buat dan Mulai Menulis") } },
        dismissButton = { TextButton(onClick = { createDialog = false }) { Text("Batal") } }
    )
}

private fun saveOne(context: Context, novels: MutableList<Novel>, novel: Novel) {
    val updated = novel.copy(updatedAt = System.currentTimeMillis())
    val index = novels.indexOfFirst { it.id == updated.id }
    if (index >= 0) novels[index] = updated else novels.add(0, updated)
    saveNovels(context, novels)
}

@Composable
private fun LibraryScreen(novels: List<Novel>, modifier: Modifier = Modifier, onOpen: (Novel) -> Unit, onCreate: () -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column {
                Text("Ruang Cerita Anda", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Ink)
                Spacer(Modifier.height(6.dp))
                Text("Kelola ide, susun dunia, dan tulis novel dalam satu tempat.", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryTile("PROYEK", novels.size.toString(), Modifier.weight(1f))
                    SummaryTile("KARAKTER", novels.sumOf { it.manuscript.length }.toString(), Modifier.weight(1f), "Total karakter naskah")
                }
                Spacer(Modifier.height(24.dp))
                Text("Perpustakaan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
            }
        }
        if (novels.isEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mulai dari satu cerita.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                    Text("Buat proyek novel pertama Anda. Judul dan sinopsis bisa diisi sekarang, lalu Anda langsung masuk ke editor.", color = MutedInk)
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text("+  Buat Novel Pertama") }
                }
            }
        } else items(novels, key = { it.id }) { novel ->
            Card(onClick = { onOpen(novel) }, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(novel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                    if (novel.synopsis.isNotBlank()) Text(novel.synopsis, maxLines = 2, color = MutedInk)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(novel.manuscript.length.toString() + " karakter naskah", style = MaterialTheme.typography.labelSmall, color = MutedInk)
                        Text("Buka editor  ›", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier, caption: String = "Novel tersimpan") {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFFEAE4DC)), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedInk)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Ink)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MutedInk)
        }
    }
}

@Composable
private fun NovelEditor(novel: Novel, modifier: Modifier = Modifier, onSave: (Novel) -> Unit, onDelete: (Long) -> Unit) {
    var title by remember(novel.id) { mutableStateOf(novel.title) }
    var synopsis by remember(novel.id) { mutableStateOf(novel.synopsis) }
    var manuscript by remember(novel.id) { mutableStateOf(novel.manuscript) }
    var saveLabel by remember(novel.id) { mutableStateOf("Semua perubahan disimpan otomatis") }

    LaunchedEffect(title, synopsis, manuscript) {
        saveLabel = "Menyimpan perubahan..."
        delay(600)
        onSave(novel.copy(title = title, synopsis = synopsis, manuscript = manuscript))
        saveLabel = "Tersimpan di perangkat"
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text("Detail proyek", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(title, { title = it }, label = { Text("Judul novel") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(synopsis, { synopsis = it }, label = { Text("Sinopsis / premis") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Naskah cerita", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
            Text(manuscript.length.toString() + " karakter", style = MaterialTheme.typography.labelSmall, color = MutedInk)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(manuscript, { manuscript = it }, modifier = Modifier.weight(1f).fillMaxWidth(), placeholder = { Text("Mulai tulis bab atau adegan pertama di sini...") }, minLines = 10)
        Spacer(Modifier.height(8.dp))
        Text(saveLabel, style = MaterialTheme.typography.labelSmall, color = MutedInk)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { onSave(novel.copy(title = title, synopsis = synopsis, manuscript = manuscript)) }, modifier = Modifier.weight(1f)) {
                Text("Simpan Sekarang")
            }
            OutlinedButton(onClick = { onDelete(novel.id) }) { Text("Hapus") }
        }
    }
}
