package com.tiranoraurus.ainovelstudio

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelStudioApp() {
    val context = LocalContext.current
    val novels = remember { mutableStateListOf<Novel>().apply { addAll(loadNovels(context)) } }
    var selected by remember { mutableStateOf<Novel?>(null) }
    var createDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }

    MaterialTheme(colorScheme = lightColorScheme()) {
        Scaffold(
            topBar = { TopAppBar(title = { Column {
                Text("AI Novel Studio", fontWeight = FontWeight.Bold)
                Text("Ruang kerja penulisan novel", style = MaterialTheme.typography.labelSmall)
            } }) },
            floatingActionButton = { FloatingActionButton(onClick = { newTitle = ""; createDialog = true }) { Text("+") } }
        ) { padding ->
            if (selected == null) {
                Column(Modifier.padding(padding).fillMaxSize().padding(20.dp)) {
                    Text("Perpustakaan Novel", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Naskah disimpan secara lokal di perangkat ini.")
                    Spacer(Modifier.height(16.dp))
                    if (novels.isEmpty()) {
                        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp)) {
                            Text("Belum ada novel", fontWeight = FontWeight.SemiBold)
                            Text("Tekan tombol + untuk membuat proyek pertama.")
                        } }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(novels, key = { it.id }) { n ->
                                Card(onClick = { selected = n }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text(n.title, fontWeight = FontWeight.Bold)
                                        if (n.synopsis.isNotBlank()) Text(n.synopsis, maxLines = 2)
                                        Text("${n.manuscript.length} karakter naskah", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                NovelEditor(selected!!,
                    onBack = { selected = null },
                    onSave = { updated ->
                        val index = novels.indexOfFirst { it.id == updated.id }
                        if (index >= 0) novels[index] = updated
                        saveNovels(context, novels); selected = updated
                    },
                    onDelete = { id -> novels.removeAll { it.id == id }; saveNovels(context, novels); selected = null }
                )
            }
        }
    }

    if (createDialog) AlertDialog(
        onDismissRequest = { createDialog = false },
        title = { Text("Buat novel baru") },
        text = { OutlinedTextField(newTitle, { newTitle = it }, label = { Text("Judul novel") }, singleLine = true) },
        confirmButton = { TextButton(onClick = {
            val title = newTitle.trim()
            if (title.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val n = Novel(now, title, "", "", now)
                novels.add(0, n); saveNovels(context, novels); selected = n; createDialog = false
            }
        }) { Text("Buat") } },
        dismissButton = { TextButton(onClick = { createDialog = false }) { Text("Batal") } }
    )
}

@Composable
private fun NovelEditor(novel: Novel, onBack: () -> Unit, onSave: (Novel) -> Unit, onDelete: (Long) -> Unit) {
    var title by remember(novel.id) { mutableStateOf(novel.title) }
    var synopsis by remember(novel.id) { mutableStateOf(novel.synopsis) }
    var manuscript by remember(novel.id) { mutableStateOf(novel.manuscript) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("Kembali") }
            TextButton(onClick = { onSave(novel.copy(title = title, synopsis = synopsis, manuscript = manuscript, updatedAt = System.currentTimeMillis())) }) { Text("Simpan", fontWeight = FontWeight.Bold) }
        }
        Text("Editor Novel", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(title, { title = it }, label = { Text("Judul novel") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(synopsis, { synopsis = it }, label = { Text("Sinopsis / premis") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(8.dp))
        Text("Naskah", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(manuscript, { manuscript = it }, modifier = Modifier.weight(1f).fillMaxWidth(), placeholder = { Text("Mulai tulis cerita Anda di sini...") }, minLines = 8)
        Text("${manuscript.length} karakter", style = MaterialTheme.typography.labelSmall)
        TextButton(onClick = { onDelete(novel.id) }) { Text("Hapus novel", color = MaterialTheme.colorScheme.error) }
    }
}
