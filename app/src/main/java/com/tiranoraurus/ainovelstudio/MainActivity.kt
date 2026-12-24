package com.tiranoraurus.ainovelstudio

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class Novel(val id: Long, val title: String, val synopsis: String, val manuscript: String, val updatedAt: Long)

private enum class StudioPage(val title: String, val subtitle: String) {
    HOME("Beranda", "WORKSPACE AI NOVEL STUDIO"),
    LIBRARY("Perpustakaan", "SEMUA PROYEK NOVEL"),
    ARCHITECT("Story Architect", "PENGEMBANGAN IDE CERITA"),
    WORLD("Worldbuilding", "DUNIA DAN ATURAN CERITA"),
    CHARACTERS("Character Studio", "TOKOH DAN RELASI"),
    PLOT("Plot Planner", "ARC, ALUR, DAN OUTLINE BAB"),
    CHAPTERS("AI Chapter Writer", "PENULISAN DRAF BAB"),
    EDITOR("AI Editor", "PENYUNTINGAN NASKAH"),
    CANON("Memori & Kanon", "KONTINUITAS CERITA"),
    SETTINGS("Pengaturan AI", "PROVIDER DAN MODEL AI")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovelStudioApp() }
    }
}

private fun loadNovels(context: Context): List<Novel> =
    NovelDatabase(context).loadNovels()

private fun saveNovels(context: Context, novels: List<Novel>) {
    NovelDatabase(context).saveNovels(novels)
}

private val Paper = Color(0xFFF5F2EC)
private val Ink = Color(0xFF202B3C)
private val MutedInk = Color(0xFF687386)
private val Accent = Color(0xFFB87945)
private val CardWhite = Color(0xFFFFFEFC)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelStudioApp() {
    val context = LocalContext.current
    val novels = remember { mutableStateListOf<Novel>().apply { addAll(loadNovels(context)) } }
    var selected by remember { mutableStateOf<Novel?>(null) }
    var flushEditor by remember { mutableStateOf<(() -> Unit)?>(null) }
    var page by remember { mutableStateOf(StudioPage.HOME) }
    var createDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newSynopsis by remember { mutableStateOf("") }
    var newManuscript by remember { mutableStateOf("") }

    fun startNewNovel() {
        newTitle = ""; newSynopsis = ""; newManuscript = ""; createDialog = true
    }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Ink, onPrimary = Color.White, secondary = Accent,
        background = Paper, surface = CardWhite, onSurface = Ink
    )) {
        Scaffold(
            containerColor = Paper,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("AI NOVEL STUDIO", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold, color = Ink)
                            Text(
                                if (selected != null) "EDITOR NASKAH" else page.subtitle,
                                style = MaterialTheme.typography.labelSmall, color = MutedInk
                            )
                        }
                    },
                    navigationIcon = {
                        if (selected != null || page != StudioPage.HOME) {
                            TextButton(onClick = {
                                if (selected != null) {
                                    flushEditor?.invoke()
                                    flushEditor = null
                                    selected = null
                                } else page = StudioPage.HOME
                            }) { Text("‹  Kembali", color = Ink) }
                        }
                    },
                    actions = {},
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Paper)
                )
            },
            bottomBar = {
                if (selected == null) {
                    NavigationBar(containerColor = CardWhite) {
                        NavigationBarItem(
                            selected = page == StudioPage.HOME,
                            onClick = { page = StudioPage.HOME },
                            icon = { Text("⌂") }, label = { Text("Beranda") }
                        )
                        NavigationBarItem(
                            selected = page == StudioPage.LIBRARY,
                            onClick = { page = StudioPage.LIBRARY },
                            icon = { Text("▤") }, label = { Text("Novel") }
                        )
                        NavigationBarItem(
                            selected = page == StudioPage.SETTINGS,
                            onClick = { page = StudioPage.SETTINGS },
                            icon = { Text("⚙") }, label = { Text("AI") }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selected == null && (page == StudioPage.HOME || page == StudioPage.LIBRARY)) {
                    ExtendedFloatingActionButton(
                        onClick = { startNewNovel() },
                        containerColor = Ink, contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp)
                    ) { Text("+  Novel Baru", fontWeight = FontWeight.Bold) }
                }
            }
        ) { padding ->
            if (selected != null) {
                NovelEditor(
                    novel = selected!!, modifier = Modifier.padding(padding),
                    onSave = { updated -> saveOne(context, novels, updated); selected = updated },
                    onDelete = { id ->
                        flushEditor = null
                        novels.removeAll { it.id == id }; saveNovels(context, novels); selected = null
                    },
                    onRegisterFlush = { flushEditor = it }
                )
            } else {
                when (page) {
                    StudioPage.HOME -> DashboardScreen(
                        novels = novels, modifier = Modifier.padding(padding),
                        onCreate = { startNewNovel() },
                        onOpenLibrary = { page = StudioPage.LIBRARY },
                        onOpenNovel = { selected = it },
                        onNavigate = { page = it }
                    )
                    StudioPage.LIBRARY -> LibraryScreen(
                        novels, Modifier.padding(padding),
                        onOpen = { selected = it }, onCreate = { startNewNovel() }
                    )
                    else -> ModuleScreen(
                        page = page, modifier = Modifier.padding(padding),
                        onCreate = { startNewNovel() },
                        onOpenSettings = { page = StudioPage.SETTINGS },
                        onOpenLibrary = { page = StudioPage.LIBRARY }
                    )
                }
            }
        }
    }

    if (createDialog) AlertDialog(
        onDismissRequest = { createDialog = false },
        title = { Text("Buat proyek novel", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(newTitle, { newTitle = it }, label = { Text("Judul novel") },
                    placeholder = { Text("Masukkan judul") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(newSynopsis, { newSynopsis = it }, label = { Text("Premis / sinopsis") },
                    placeholder = { Text("Ceritakan ide dasar novel. AI akan mengembangkannya pada tahap integrasi AI.") },
                    minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(newManuscript, { newManuscript = it }, label = { Text("Naskah awal (opsional)") },
                    placeholder = { Text("Naskah yang sudah Anda miliki...") }, minLines = 5, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = newTitle.isNotBlank(), onClick = {
                val now = System.currentTimeMillis()
                val novel = Novel(now, newTitle.trim(), newSynopsis.trim(), newManuscript.trim(), now)
                novels.add(0, novel); saveNovels(context, novels)
                selected = novel; createDialog = false
            }) { Text("Buat Proyek") }
        },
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
private fun DashboardScreen(
    novels: List<Novel>, modifier: Modifier,
    onCreate: () -> Unit, onOpenLibrary: () -> Unit,
    onOpenNovel: (Novel) -> Unit, onNavigate: (StudioPage) -> Unit
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Ink),
                shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DARI IDE MENJADI NOVEL", color = Color(0xFFE7C6A8),
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("Bangun cerita. Kembangkan dunia. Tulis bersama AI.",
                        color = Color.White, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold)
                    Text("Mulai dari premis sederhana, lalu kembangkan menjadi kerangka dan naskah bab.",
                        color = Color(0xFFD8DEE8), style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = onCreate,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("＋  Mulai Novel Baru", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryTile("PROYEK NOVEL", novels.size.toString(), Modifier.weight(1f))
                SummaryTile("KARAKTER NASKAH", novels.sumOf { it.manuscript.length }.toString(),
                    Modifier.weight(1f), "Total seluruh teks")
            }
        }
        item {
            SectionHeading("Studio Cerita", "Perangkat untuk membangun novel dari fondasi hingga draf.")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureCard("Story Architect", "Kembangkan premis, konflik utama, genre, dan arah cerita.",
                    "01", onClick = { onNavigate(StudioPage.ARCHITECT) })
                FeatureCard("Worldbuilding", "Bangun dunia, lokasi, sistem kekuatan, dan aturan cerita.",
                    "02", onClick = { onNavigate(StudioPage.WORLD) })
                FeatureCard("Character Studio", "Rancang tokoh, motivasi, hubungan, dan perkembangan karakter.",
                    "03", onClick = { onNavigate(StudioPage.CHARACTERS) })
                FeatureCard("Plot Planner", "Susun arc besar, subplot, outline, dan urutan bab.",
                    "04", onClick = { onNavigate(StudioPage.PLOT) })
                FeatureCard("AI Chapter Writer", "Hasilkan draf bab berdasarkan outline dan kanon yang disetujui.",
                    "05", onClick = { onNavigate(StudioPage.CHAPTERS) })
                FeatureCard("AI Editor", "Paraphrase, perbaiki gaya, dialog, ritme, dan kualitas prosa.",
                    "06", onClick = { onNavigate(StudioPage.EDITOR) })
                FeatureCard("Memori & Kanon", "Jaga konsistensi fakta, timeline, dan perkembangan tokoh.",
                    "07", onClick = { onNavigate(StudioPage.CANON) })
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionHeading("Novel Terakhir", "Lanjutkan proyek yang sedang dikerjakan.")
                TextButton(onClick = onOpenLibrary) { Text("Lihat semua", color = Accent) }
            }
        }
        if (novels.isEmpty()) item {
            EmptyCard(
                title = "Belum ada proyek novel",
                description = "Buat proyek pertama. Anda dapat menyimpan premis dan naskah yang sudah dimiliki.",
                action = "Buat Novel", onClick = onCreate
            )
        } else items(novels.take(3), key = { it.id }) { novel ->
            NovelCard(novel = novel, onClick = { onOpenNovel(novel) })
        }
    }
}

@Composable
private fun ModuleScreen(
    page: StudioPage, modifier: Modifier,
    onCreate: () -> Unit, onOpenSettings: () -> Unit, onOpenLibrary: () -> Unit
) {
    if (page == StudioPage.SETTINGS) {
        AiSettingsScreen(modifier)
        return
    }
    val detail = when (page) {
        StudioPage.ARCHITECT -> "Tempat mengembangkan ide dasar menjadi blueprint cerita: genre, tema, premis, konflik, tujuan tokoh, taruhan, dan arah akhir."
        StudioPage.WORLD -> "Tempat menyimpan aturan dunia, geografi, sejarah, faksi, lokasi, sistem kultivasi atau sistem kekuatan, serta batasan yang tidak boleh dilanggar cerita."
        StudioPage.CHARACTERS -> "Tempat membangun profil tokoh, latar belakang, kepribadian, motivasi, tujuan, relasi, rahasia, dan perkembangan karakter."
        StudioPage.PLOT -> "Tempat merancang arc utama, subplot, urutan peristiwa, outline bab, dan detail adegan sebelum naskah dibuat."
        StudioPage.CHAPTERS -> "AI Chapter Writer akan menggunakan provider yang Anda atur untuk menghasilkan draf. Workspace bab tersedia dari dalam proyek novel."
        StudioPage.EDITOR -> "Ruang penyuntingan AI akan mendukung paraphrase, penyuntingan gaya, dialog, ritme, repetisi, dan eksposisi."
        StudioPage.CANON -> "Memori proyek menyimpan fakta yang disetujui, timeline, kondisi tokoh, hubungan, dan benang cerita."
        else -> "Ruang kerja pengembangan novel."
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(page.title, style = MaterialTheme.typography.headlineMedium,
            color = Ink, fontWeight = FontWeight.ExtraBold)
        Text(detail, color = MutedInk, style = MaterialTheme.typography.bodyLarge)
        Card(colors = CardDefaults.cardColors(containerColor = CardWhite),
            shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tahap pengembangan", fontWeight = FontWeight.Bold, color = Ink)
                Text("Penyimpanan bab dan dokumen proyek sedang diaktifkan bertahap. Fitur yang belum tersedia tidak akan ditampilkan sebagai fitur yang sudah berfungsi.",
                    color = MutedInk, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button(onClick = onOpenLibrary, modifier = Modifier.fillMaxWidth()) {
            Text("Pilih Proyek Novel")
        }
        OutlinedButton(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
            Text("Buat Novel Baru")
        }
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Pengaturan AI")
        }
    }
}

@Composable
private fun AiSettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val initial = remember { AiSettingsStore.load(context) }
    var provider by remember { mutableStateOf(initial.provider) }
    var endpoint by remember { mutableStateOf(initial.endpoint) }
    var model by remember { mutableStateOf(initial.model) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var status by remember { mutableStateOf("Kunci API disimpan terenkripsi di perangkat.") }
    var profiles by remember { mutableStateOf(AiSettingsStore.listProfiles(context)) }
    var profilesExpanded by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Pengaturan AI", style = MaterialTheme.typography.headlineMedium,
            color = Ink, fontWeight = FontWeight.ExtraBold)
        Text("Simpan beberapa profil provider/model. Pilih profil aktif sesuai tugas atau biaya; semua kredensial disimpan terenkripsi di perangkat.",
            color = MutedInk)
        Text("Saat AI digunakan, premis, outline, materi proyek, dan naskah terkait akan dikirim ke provider yang dipilih. Periksa kebijakan privasi provider sebelum mengirim konten.",
            color = MutedInk, style = MaterialTheme.typography.bodySmall)
        Box {
            TextButton(onClick = { profilesExpanded = true }) {
                Text(if (profiles.isEmpty()) "Belum ada profil tersimpan" else "Pilih profil tersimpan", color = Accent)
            }
            DropdownMenu(expanded = profilesExpanded, onDismissRequest = { profilesExpanded = false }) {
                profiles.forEach { name ->
                    DropdownMenuItem(text = { Text(name) }, onClick = {
                        val config = AiSettingsStore.loadProfile(context, name)
                        if (config != null) {
                            provider = config.provider; endpoint = config.endpoint
                            model = config.model; apiKey = config.apiKey
                            AiSettingsStore.selectProfile(context, name)
                            status = "Profil $name aktif."
                        }
                        profilesExpanded = false
                    })
                }
            }
        }
        OutlinedTextField(provider, { provider = it }, label = { Text("Nama provider") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(endpoint, { endpoint = it },
            label = { Text("Endpoint HTTPS") },
            placeholder = { Text("https://api.openai.com/v1/chat/completions") },
            modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(model, { model = it }, label = { Text("Nama model") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(apiKey, { apiKey = it }, label = { Text("API key") },
            visualTransformation = PasswordVisualTransformation(),
            placeholder = { Text("Masukkan API key provider") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("API key dienkripsi menggunakan Android Keystore. Jangan menaruhnya di repository atau membagikannya melalui chat.",
            color = MutedInk, style = MaterialTheme.typography.bodySmall)
        Text("Routing model per tugas", style = MaterialTheme.typography.titleMedium, color = Ink,
            fontWeight = FontWeight.Bold)
        Text("Pilih profil berbeda untuk pekerjaan berbeda. Jika memakai Profil aktif, aplikasi menggunakan profil provider yang sedang dipilih.",
            color = MutedInk, style = MaterialTheme.typography.bodySmall)
        TaskRouteSelector("architect", "Story Architect", profiles)
        TaskRouteSelector("planner", "Plot Planner", profiles)
        TaskRouteSelector("writer", "AI Chapter Writer", profiles)
        TaskRouteSelector("editor", "AI Editor", profiles)
        TaskRouteSelector("continuity", "Continuity Checker", profiles)
        Button(onClick = {
            AiSettingsStore.save(context, provider, endpoint, model, apiKey)
            profiles = AiSettingsStore.listProfiles(context)
            status = "Profil $provider tersimpan dan aktif di perangkat."
        }, modifier = Modifier.fillMaxWidth()) { Text("Simpan Profil Provider") }
        TextButton(onClick = {
            AiSettingsStore.clearKey(context, provider)
            apiKey = ""
            status = "API key profil ini dihapus dari penyimpanan lokal."
        }) { Text("Hapus API key profil ini", color = MutedInk) }
        OutlinedButton(enabled = !testing, onClick = {
            AiSettingsStore.save(context, provider, endpoint, model, apiKey)
            testing = true
            status = "Menguji koneksi..."
            scope.launch {
                try {
                    val result = AiClient.chat(
                        AiSettingsStore.load(context),
                        "You are a connection test. Reply with exactly OK.",
                        "Reply with exactly: OK"
                    )
                    status = "Koneksi berhasil. Respons model: ${result.take(80)}"
                } catch (error: Exception) {
                    status = "Koneksi gagal: ${error.message ?: "Kesalahan tidak diketahui"}"
                } finally { testing = false }
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (testing) "Sedang menguji..." else "Uji Koneksi AI")
        }
        Text(status, color = MutedInk, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TaskRouteSelector(task: String, label: String, profiles: List<String>) {
    val context = LocalContext.current
    var expanded by remember(task) { mutableStateOf(false) }
    var selected by remember(task) {
        mutableStateOf(AiSettingsStore.profileForTask(context, task) ?: "Profil aktif")
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = MutedInk, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(selected)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Profil aktif") }, onClick = {
                    AiSettingsStore.setTaskProfile(context, task, null)
                    selected = "Profil aktif"
                    expanded = false
                })
                profiles.forEach { profile ->
                    DropdownMenuItem(text = { Text(profile) }, onClick = {
                        AiSettingsStore.setTaskProfile(context, task, profile)
                        selected = profile
                        expanded = false
                    })
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    novels: List<Novel>, modifier: Modifier = Modifier,
    onOpen: (Novel) -> Unit, onCreate: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var alphabetical by remember { mutableStateOf(false) }
    val filteredNovels = novels.filter {
        it.title.contains(searchQuery, ignoreCase = true) ||
            it.synopsis.contains(searchQuery, ignoreCase = true)
    }.let { list -> if (alphabetical) list.sortedBy { it.title.lowercase() } else list.sortedByDescending { it.updatedAt } }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Perpustakaan Novel", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold, color = Ink)
            Text("Semua proyek tersimpan di perangkat ini.", color = MutedInk)
            OutlinedTextField(searchQuery, { searchQuery = it },
                label = { Text("Cari judul atau premis") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            TextButton(onClick = { alphabetical = !alphabetical }) {
                Text(if (alphabetical) "Urutkan: Judul A–Z" else "Urutkan: Terbaru", color = Accent)
            }
        }
        if (novels.isEmpty()) item {
            EmptyCard("Belum ada novel", "Buat proyek pertama untuk mulai mengelola cerita.",
                "Buat Novel", onCreate)
        } else if (filteredNovels.isEmpty()) item {
            EmptyCard("Tidak ada hasil", "Coba kata kunci lain.", "Hapus pencarian", { searchQuery = "" })
        } else items(filteredNovels, key = { it.id }) { novel ->
            NovelCard(novel = novel, onClick = { onOpen(novel) })
        }
    }
}

@Composable
private fun NovelCard(novel: Novel, onClick: () -> Unit) {
    Card(
        onClick = onClick, colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(novel.title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = Ink)
            if (novel.synopsis.isNotBlank()) Text(novel.synopsis, maxLines = 2, color = MutedInk)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${novel.manuscript.length} karakter naskah",
                    style = MaterialTheme.typography.labelSmall, color = MutedInk)
                Text("Buka proyek  ›", style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold, color = Accent)
            }
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String, number: String, onClick: () -> Unit) {
    Card(
        onClick = onClick, colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(color = Color(0xFFEAE4DC), shape = RoundedCornerShape(12.dp)) {
                Text(number, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                    color = Ink, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Ink, fontWeight = FontWeight.Bold)
                Text(description, color = MutedInk, style = MaterialTheme.typography.bodySmall)
            }
            Text("›", color = Accent, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Ink, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedInk)
    }
}

@Composable
private fun EmptyCard(title: String, description: String, action: String, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
            Text(description, color = MutedInk)
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(action) }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier,
                        caption: String = "Novel tersimpan") {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFFEAE4DC)),
        shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedInk)
            Text(value, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold, color = Ink)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MutedInk)
        }
    }
}

@Composable
private fun NovelEditor(
    novel: Novel, modifier: Modifier = Modifier,
    onSave: (Novel) -> Unit, onDelete: (Long) -> Unit,
    onRegisterFlush: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val database = remember { NovelDatabase(context) }
    val chapters = remember(novel.id) {
        mutableStateListOf<NovelChapter>().apply {
            addAll(database.loadChapters(novel.id))
            if (isEmpty()) add(NovelChapter(0L, novel.id, 1, "Bab 1", novel.manuscript, novel.updatedAt))
        }
    }
    var selectedChapterNo by remember(novel.id) { mutableIntStateOf(1) }
    var loadedChapterNo by remember(novel.id) { mutableIntStateOf(1) }
    var title by remember(novel.id) { mutableStateOf(novel.title) }
    var synopsis by remember(novel.id) { mutableStateOf(novel.synopsis) }
    var chapterTitle by remember(novel.id) { mutableStateOf(chapters.first().title) }
    var chapterContent by remember(novel.id) { mutableStateOf(chapters.first().content) }
    var saveLabel by remember(novel.id) { mutableStateOf("Tersimpan di perangkat") }
    var chapterOutline by remember(novel.id) { mutableStateOf("") }
    var aiStatus by remember(novel.id) { mutableStateOf("") }
    var editInstruction by remember(novel.id) { mutableStateOf("Perhalus prosa, perkuat dialog, variasikan struktur kalimat, dan hilangkan pengulangan tanpa mengubah peristiwa atau fakta kanon.") }
    var generating by remember(novel.id) { mutableStateOf(false) }
    var showMaterials by remember(novel.id) { mutableStateOf(false) }
    var showVersions by remember(novel.id) { mutableStateOf(false) }
    var confirmDeleteProject by remember(novel.id) { mutableStateOf(false) }
    var versionList by remember(novel.id) { mutableStateOf(emptyList<ManuscriptVersion>()) }
    var worldNotes by remember(novel.id) { mutableStateOf("") }
    var worldDraft by remember(novel.id) { mutableStateOf("") }
    var characterNotes by remember(novel.id) { mutableStateOf("") }
    var characterDraft by remember(novel.id) { mutableStateOf("") }
    var generatingMaterials by remember(novel.id) { mutableStateOf(false) }
    var canonNotes by remember(novel.id) { mutableStateOf("") }
    var blueprintNotes by remember(novel.id) { mutableStateOf("") }
    var blueprintDraft by remember(novel.id) { mutableStateOf("") }
    var plotNotes by remember(novel.id) { mutableStateOf("") }
    var plotDraft by remember(novel.id) { mutableStateOf("") }
    var generatingPlot by remember(novel.id) { mutableStateOf(false) }
    var generatingBlueprint by remember(novel.id) { mutableStateOf(false) }
    var canonApproved by remember(novel.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun persistCurrentChapter() {
        if (loadedChapterNo != selectedChapterNo) return
        val previous = database.loadChapters(novel.id).firstOrNull { it.chapterNo == selectedChapterNo }
        if (previous != null && previous.content != chapterContent && previous.content.isNotBlank()) {
            database.createVersion(novel.id, selectedChapterNo, previous.title, previous.content)
        }
        database.saveChapter(NovelChapter(previous?.id ?: 0L, novel.id, selectedChapterNo,
            chapterTitle.ifBlank { "Bab $selectedChapterNo" }, chapterContent, System.currentTimeMillis()))
        database.saveProjectDocument(novel.id, "outline", "Bab $selectedChapterNo", chapterOutline)
        if (selectedChapterNo == 1) onSave(novel.copy(title = title, synopsis = synopsis, manuscript = chapterContent))
        else onSave(novel.copy(title = title, synopsis = synopsis))
        saveLabel = "Tersimpan di perangkat"
    }
    val latestPersist = rememberUpdatedState { persistCurrentChapter() }
    DisposableEffect(novel.id) {
        onRegisterFlush { latestPersist.value() }
        onDispose { onRegisterFlush {} }
    }
    var backupStatus by remember(novel.id) { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(ProjectBackup.exportJson(novel, database).toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("File tujuan tidak dapat dibuka.")
                backupStatus = "Backup proyek berhasil diekspor."
            } catch (error: Exception) {
                backupStatus = "Ekspor gagal: ${error.message}"
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val imported = ProjectBackup.readImport(context, uri)
                onSave(imported.novel)
                imported.chapters.forEach { database.saveChapter(it) }
                imported.documents.forEach {
                    database.saveProjectDocument(it.projectId, it.category, it.title, it.content, it.approved)
                }
                imported.versions.forEach {
                    database.createVersion(it.projectId, it.chapterNo, it.title, it.content)
                }
                backupStatus = "Proyek berhasil diimpor sebagai proyek baru."
            } catch (error: Exception) {
                backupStatus = "Impor gagal: ${error.message}"
            }
        }
    }

    LaunchedEffect(novel.id) {
        val docs = database.loadProjectDocuments(novel.id)
        worldNotes = docs.firstOrNull { it.category == "world" }?.content.orEmpty()
        characterNotes = docs.firstOrNull { it.category == "characters" }?.content.orEmpty()
        canonNotes = docs.firstOrNull { it.category == "canon" }?.content.orEmpty()
        blueprintNotes = docs.firstOrNull { it.category == "blueprint" }?.content.orEmpty()
        plotNotes = docs.firstOrNull { it.category == "plot" }?.content.orEmpty()
        canonApproved = docs.firstOrNull { it.category == "canon" }?.approved ?: false
    }

    LaunchedEffect(selectedChapterNo) {
        loadedChapterNo = -1
        val chapter = database.loadChapters(novel.id).firstOrNull { it.chapterNo == selectedChapterNo }
            ?: chapters.firstOrNull { it.chapterNo == selectedChapterNo }
        if (chapter != null) {
            chapterTitle = chapter.title
            chapterContent = chapter.content
        }
        chapterOutline = database.loadProjectDocuments(novel.id, "outline")
            .firstOrNull { it.title == "Bab $selectedChapterNo" }?.content.orEmpty()
        loadedChapterNo = selectedChapterNo
    }

    LaunchedEffect(title, synopsis, chapterTitle, chapterContent, selectedChapterNo, chapterOutline, loadedChapterNo) {
        if (loadedChapterNo != selectedChapterNo) return@LaunchedEffect
        saveLabel = "Menyimpan perubahan..."
        delay(800)
        val previous = database.loadChapters(novel.id).firstOrNull { it.chapterNo == selectedChapterNo }
        if (previous != null && previous.content != chapterContent && previous.content.isNotBlank()) {
            database.createVersion(novel.id, selectedChapterNo, previous.title, previous.content)
        }
        val chapter = NovelChapter(
            previous?.id ?: 0L, novel.id, selectedChapterNo,
            chapterTitle.ifBlank { "Bab $selectedChapterNo" }, chapterContent, System.currentTimeMillis()
        )
        database.saveChapter(chapter)
        database.saveProjectDocument(novel.id, "outline", "Bab $selectedChapterNo", chapterOutline)
        val index = chapters.indexOfFirst { it.chapterNo == selectedChapterNo }
        if (index >= 0) chapters[index] = chapter else chapters.add(chapter)
        if (selectedChapterNo == 1) {
            onSave(novel.copy(title = title, synopsis = synopsis, manuscript = chapterContent))
        } else {
            onSave(novel.copy(title = title, synopsis = synopsis))
        }
        saveLabel = "Tersimpan di perangkat"
    }

    if (confirmDeleteProject) AlertDialog(
        onDismissRequest = { confirmDeleteProject = false },
        title = { Text("Hapus proyek novel?") },
        text = { Text("Semua bab, blueprint, worldbuilding, profil tokoh, kanon, dan riwayat versi proyek ini akan dihapus dari perangkat. Ekspor backup terlebih dahulu jika masih diperlukan.") },
        confirmButton = {
            Button(onClick = {
                confirmDeleteProject = false
                onDelete(novel.id)
            }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                Text("Hapus Permanen")
            }
        },
        dismissButton = { TextButton(onClick = { confirmDeleteProject = false }) { Text("Batal") } }
    )

    if (showVersions) AlertDialog(
        onDismissRequest = { showVersions = false },
        title = { Text("Riwayat versi — Bab $selectedChapterNo") },
        text = {
            if (versionList.isEmpty()) {
                Text("Belum ada versi sebelumnya. Versi otomatis dibuat saat naskah berubah dan tersimpan.")
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    versionList.forEach { version ->
                        Card(colors = CardDefaults.cardColors(containerColor = CardWhite)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(version.title, fontWeight = FontWeight.Bold, color = Ink)
                                Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(version.createdAt)),
                                    color = MutedInk, style = MaterialTheme.typography.labelSmall)
                                Text(version.content.take(180), color = MutedInk, maxLines = 3)
                                TextButton(onClick = {
                                    if (chapterContent.isNotBlank()) {
                                        database.createVersion(novel.id, selectedChapterNo, chapterTitle, chapterContent)
                                    }
                                    chapterTitle = version.title
                                    chapterContent = version.content
                                    showVersions = false
                                    aiStatus = "Versi lama dipulihkan. Versi sebelum pemulihan tetap disimpan."
                                }) { Text("Pulihkan versi ini") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showVersions = false }) { Text("Tutup") } }
    )

    if (showMaterials) AlertDialog(
        onDismissRequest = { showMaterials = false },
        title = { Text("Materi dan memori proyek") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(blueprintNotes, { blueprintNotes = it },
                    label = { Text("Blueprint / arah cerita") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                OutlinedButton(enabled = !generatingBlueprint, onClick = {
                    val config = AiSettingsStore.loadForTask(context, "architect")
                    generatingBlueprint = true
                    scope.launch {
                        try {
                            blueprintDraft = AiClient.chat(
                                config,
                                "Anda adalah story architect dan editor pengembangan novel. Susun blueprint terstruktur dalam bahasa Indonesia, mendalam, logis, dan dapat dipakai sebagai acuan penulisan jangka panjang.",
                                """
                                Judul: ${novel.title}
                                Premis awal: ${novel.synopsis}
                                Catatan dunia: $worldNotes
                                Catatan tokoh: $characterNotes

                                Buat blueprint berisi genre dan subgenre, tema, janji cerita, premis yang dipertajam, konflik utama, tujuan dan taruhan protagonis, antagonisme, struktur perkembangan, arah akhir, serta risiko inkonsistensi.
                                """.trimIndent()
                            )
                        } catch (error: Exception) {
                            blueprintDraft = "Gagal membuat blueprint: ${error.message}"
                        } finally { generatingBlueprint = false }
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (generatingBlueprint) "Sedang mengembangkan..." else "Kembangkan Blueprint dengan AI")
                }
                if (blueprintDraft.isNotBlank()) {
                    OutlinedTextField(blueprintDraft, { blueprintDraft = it },
                        label = { Text("Draf blueprint AI — periksa sebelum digunakan") },
                        modifier = Modifier.fillMaxWidth(), minLines = 5)
                    TextButton(onClick = {
                        if (blueprintDraft.startsWith("Gagal membuat blueprint:")) return@TextButton
                        blueprintNotes = blueprintDraft
                        blueprintDraft = ""
                    }) { Text("Gunakan hasil blueprint") }
                }
                OutlinedTextField(plotNotes, { plotNotes = it },
                    label = { Text("Arc besar, subplot, dan alur jangka panjang") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3)
                OutlinedButton(enabled = !generatingPlot, onClick = {
                    generatingPlot = true
                    scope.launch {
                        try {
                            plotDraft = AiClient.chat(
                                AiSettingsStore.loadForTask(context, "planner"),
                                "Anda adalah showrunner dan perancang struktur serial novel. Susun arsitektur plot jangka panjang yang koheren, berlapis, dan memiliki payoff.",
                                """
                                Judul: ${novel.title}
                                Premis: ${novel.synopsis}
                                Blueprint: $blueprintNotes
                                Rancang arc utama berurutan, konflik dan tujuan tiap arc, titik balik, klimaks, resolusi, subplot, benih cerita, payoff, dan hubungan sebab-akibat antararc. Jangan membuat bab lengkap.
                                """.trimIndent()
                            )
                        } catch (error: Exception) { plotDraft = "Gagal: ${error.message}" }
                        finally { generatingPlot = false }
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (generatingPlot) "AI sedang menyusun..." else "Susun Arc & Subplot dengan AI")
                }
                if (plotDraft.isNotBlank()) {
                    OutlinedTextField(plotDraft, { plotDraft = it },
                        label = { Text("Draf struktur plot AI") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    TextButton(onClick = {
                        if (!plotDraft.startsWith("Gagal:")) plotNotes = plotDraft
                        plotDraft = ""
                    }) { Text("Gunakan struktur plot") }
                }
                OutlinedTextField(worldNotes, { worldNotes = it },
                    label = { Text("Worldbuilding dan aturan dunia") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                OutlinedButton(enabled = !generatingMaterials, onClick = {
                    generatingMaterials = true
                    scope.launch {
                        try {
                            worldDraft = AiClient.chat(
                                AiSettingsStore.loadForTask(context, "architect"),
                                "Anda adalah perancang dunia fiksi profesional. Rancang setting yang orisinal, koheren, rinci, dan memiliki aturan internal yang konsisten.",
                                """
                                Judul novel: ${novel.title}
                                Premis: ${novel.synopsis}
                                Blueprint: $blueprintNotes
                                Susun worldbuilding meliputi kosmologi, geografi, sejarah, wilayah, faksi, budaya, ekonomi, aturan kekuatan/kultivasi, batasan, dan konsekuensi. Sesuaikan dengan genre dan hindari kontradiksi.
                                """.trimIndent()
                            )
                        } catch (error: Exception) { worldDraft = "Gagal: ${error.message}" }
                        finally { generatingMaterials = false }
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (generatingMaterials) "AI sedang merancang..." else "Kembangkan Worldbuilding dengan AI")
                }
                if (worldDraft.isNotBlank()) {
                    OutlinedTextField(worldDraft, { worldDraft = it },
                        label = { Text("Draf worldbuilding AI") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    TextButton(onClick = {
                        if (!worldDraft.startsWith("Gagal:")) worldNotes = worldDraft
                        worldDraft = ""
                    }) { Text("Gunakan draf dunia") }
                }
                OutlinedTextField(characterNotes, { characterNotes = it },
                    label = { Text("Profil tokoh dan relasi") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                OutlinedButton(enabled = !generatingMaterials, onClick = {
                    generatingMaterials = true
                    scope.launch {
                        try {
                            characterDraft = AiClient.chat(
                                AiSettingsStore.loadForTask(context, "architect"),
                                "Anda adalah character designer novel profesional. Buat tokoh multidimensi dengan motivasi, kontradiksi, relasi, dan perkembangan yang masuk akal.",
                                """
                                Judul novel: ${novel.title}
                                Premis: ${novel.synopsis}
                                Blueprint: $blueprintNotes
                                Rancang protagonis, antagonis, tokoh pendukung, tujuan, motivasi, ketakutan, kelemahan, rahasia, relasi, konflik antartokoh, dan lintasan perkembangan. Berikan nama yang khas dan tidak generik.
                                """.trimIndent()
                            )
                        } catch (error: Exception) { characterDraft = "Gagal: ${error.message}" }
                        finally { generatingMaterials = false }
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (generatingMaterials) "AI sedang merancang..." else "Rancang Tokoh dengan AI")
                }
                if (characterDraft.isNotBlank()) {
                    OutlinedTextField(characterDraft, { characterDraft = it },
                        label = { Text("Draf profil tokoh AI") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    TextButton(onClick = {
                        if (!characterDraft.startsWith("Gagal:")) characterNotes = characterDraft
                        characterDraft = ""
                    }) { Text("Gunakan draf tokoh") }
                }
                OutlinedTextField(canonNotes, { canonNotes = it },
                    label = { Text("Fakta kanon") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = canonApproved, onCheckedChange = { canonApproved = it })
                    Text("Saya menyetujui fakta kanon ini untuk menjadi acuan AI.")
                }
                Text("Materi disimpan lokal. Hanya kanon yang disetujui yang akan dikirim sebagai konteks AI.",
                    color = MutedInk, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                database.saveProjectDocument(novel.id, "blueprint", "Blueprint", blueprintNotes)
                database.saveProjectDocument(novel.id, "plot", "Arc dan Subplot", plotNotes)
                database.saveProjectDocument(novel.id, "world", "Worldbuilding", worldNotes)
                database.saveProjectDocument(novel.id, "characters", "Karakter", characterNotes)
                database.saveProjectDocument(novel.id, "canon", "Kanon", canonNotes, canonApproved)
                showMaterials = false
            }) { Text("Simpan Materi") }
        },
        dismissButton = { TextButton(onClick = { showMaterials = false }) { Text("Batal") } }
    )

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text("Detail proyek", style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(title, { title = it }, label = { Text("Judul novel") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(synopsis, { synopsis = it }, label = { Text("Premis / sinopsis") },
            modifier = Modifier.fillMaxWidth(), minLines = 2)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Daftar bab", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = Ink)
            TextButton(onClick = {
                persistCurrentChapter()
                val nextNo = (chapters.maxOfOrNull { it.chapterNo } ?: 0) + 1
                val newChapter = NovelChapter(0L, novel.id, nextNo, "Bab $nextNo", "", System.currentTimeMillis())
                database.saveChapter(newChapter)
                chapters.add(newChapter)
                selectedChapterNo = nextNo
            }) { Text("+ Bab", color = Accent) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chapters.sortedBy { it.chapterNo }.forEach { chapter ->
                if (selectedChapterNo == chapter.chapterNo) {
                    Button(onClick = { selectedChapterNo = chapter.chapterNo }) {
                        Text("Bab ${chapter.chapterNo}")
                    }
                } else {
                    OutlinedButton(onClick = {
                        persistCurrentChapter()
                        selectedChapterNo = chapter.chapterNo
                    }) {
                        Text("Bab ${chapter.chapterNo}")
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(chapterTitle, { chapterTitle = it },
            label = { Text("Judul bab") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(chapterOutline, { chapterOutline = it },
            label = { Text("Arahan / outline bab untuk AI") },
            placeholder = { Text("Jelaskan peristiwa, konflik, sudut pandang, dan target bab...") },
            modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedButton(enabled = !generating && chapterOutline.isBlank(), onClick = {
            val config = AiSettingsStore.loadForTask(context, "planner")
            val docs = database.loadProjectDocuments(novel.id)
            val contextNotes = docs.filter { it.category in listOf("blueprint", "plot", "world", "characters") ||
                (it.category == "canon" && it.approved) }.joinToString("\\n") { it.content }
            generating = true
            aiStatus = "AI sedang merancang outline bab..."
            scope.launch {
                try {
                    chapterOutline = AiClient.chat(
                        config,
                        "Anda adalah perancang plot novel profesional. Buat outline bab yang konkret, berurutan, memiliki sebab-akibat, konflik, perkembangan karakter, dan hook penutup.",
                        """
                        Judul novel: ${novel.title}
                        Premis: ${novel.synopsis}
                        Konteks proyek:
                        $contextNotes
                        Bab ke: $selectedChapterNo
                        Judul bab: $chapterTitle

                        Susun outline adegan demi adegan. Sertakan tujuan adegan, konflik, perubahan informasi atau emosi, transisi, dan penutup. Jangan menulis prosa bab lengkap.
                        """.trimIndent()
                    )
                    aiStatus = "Outline dibuat sebagai draf. Silakan periksa dan ubah sebelum menulis bab."
                } catch (error: Exception) {
                    aiStatus = "Pembuatan outline gagal: ${error.message}"
                } finally { generating = false }
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Rancang Outline Bab dengan AI")
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Naskah bab", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = Ink)
            Text("${chapterContent.trim().split(Regex("\\s+")).count { it.isNotBlank() }} kata · ${chapterContent.length} karakter",
                style = MaterialTheme.typography.labelSmall, color = MutedInk)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            chapterContent, { chapterContent = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Mulai menulis bab ini...") }, minLines = 8
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(saveLabel, style = MaterialTheme.typography.labelSmall, color = MutedInk)
            TextButton(onClick = {
                versionList = database.loadVersions(novel.id, selectedChapterNo)
                showVersions = true
            }) { Text("Riwayat versi", color = Accent) }
        }
        if (aiStatus.isNotBlank()) Text(aiStatus, style = MaterialTheme.typography.bodySmall, color = MutedInk)
        OutlinedTextField(editInstruction, { editInstruction = it },
            label = { Text("Arahan AI Editor") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedButton(enabled = !generating && chapterContent.isNotBlank() && editInstruction.isNotBlank(), onClick = {
            val sourceText = chapterContent
            val sourceTitle = chapterTitle
            val config = AiSettingsStore.loadForTask(context, "editor")
            generating = true
            aiStatus = "AI sedang menyunting salinan. Naskah asli tidak akan ditimpa."
            scope.launch {
                try {
                    val revised = AiClient.chat(
                        config,
                        "Anda adalah editor novel profesional berbahasa Indonesia. Pertahankan alur, fakta, karakter, dan maksud adegan. Kembalikan hanya naskah hasil suntingan.",
                        "Arahan penyuntingan: $editInstruction\\n\\nNASKAH ASLI:\\n$sourceText"
                    )
                    val nextNo = (database.loadChapters(novel.id).maxOfOrNull { it.chapterNo } ?: selectedChapterNo) + 1
                    database.createVersion(novel.id, selectedChapterNo, sourceTitle, sourceText)
                    val revisedChapter = NovelChapter(0L, novel.id, nextNo, "Revisi — $sourceTitle", revised, System.currentTimeMillis())
                    database.saveChapter(revisedChapter)
                    chapters.add(revisedChapter)
                    selectedChapterNo = nextNo
                    aiStatus = "Hasil suntingan disimpan sebagai Bab $nextNo. Naskah sumber tetap utuh."
                } catch (error: Exception) {
                    aiStatus = "Penyuntingan gagal: ${error.message ?: "Periksa koneksi dan pengaturan AI."}"
                } finally { generating = false }
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (generating) "AI sedang bekerja..." else "✦ Buat Salinan Suntingan AI")
        }
        OutlinedButton(enabled = !generating && chapterContent.isNotBlank(), onClick = {
            val config = AiSettingsStore.loadForTask(context, "continuity")
            val continuityContext = database.loadProjectDocuments(novel.id).filter {
                it.category in listOf("blueprint", "plot", "world", "characters") ||
                    (it.category == "canon" && it.approved)
            }.joinToString("\\n") { "[${it.category}] ${it.content}" }
            generating = true
            aiStatus = "AI sedang memeriksa konsistensi naskah..."
            scope.launch {
                try {
                    aiStatus = AiClient.chat(
                        config,
                        "Anda adalah editor kontinuitas novel. Periksa pertentangan fakta, karakter, aturan dunia, urutan kejadian, dan kanon. Jangan menulis ulang naskah.",
                        """
                        FAKTA PROYEK DAN KANON YANG DISETUJUI:
                        $continuityContext

                        OUTLINE BAB:
                        $chapterOutline

                        NASKAH:
                        $chapterContent

                        Berikan laporan terstruktur: temuan, kutipan pendek bagian terkait, tingkat risiko, dan saran koreksi. Jika tidak ada masalah yang jelas, nyatakan keterbatasan pemeriksaan.
                        """.trimIndent()
                    )
                } catch (error: Exception) {
                    aiStatus = "Pemeriksaan gagal: ${error.message}"
                } finally { generating = false }
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (generating) "AI sedang bekerja..." else "Periksa Kontinuitas")
        }
        OutlinedButton(enabled = !generating && chapterContent.isBlank(), onClick = {
            val config = AiSettingsStore.loadForTask(context, "writer")
            val documents = database.loadProjectDocuments(novel.id)
            val blueprint = documents.filter { it.category == "blueprint" }.joinToString("\\n") { it.content }
            val plot = documents.filter { it.category == "plot" }.joinToString("\\n") { it.content }
            val world = documents.filter { it.category == "world" }.joinToString("\\n") { it.content }
            val characters = documents.filter { it.category == "characters" }.joinToString("\\n") { it.content }
            val canon = documents.filter { it.category == "canon" && it.approved }.joinToString("\\n") { it.content }
            val systemPrompt = "Anda adalah novelis profesional. Tulis prosa naratif utuh dalam bahasa Indonesia, konsisten dengan premis dan kanon. Jangan membuat ringkasan atau menjelaskan proses. Jangan mengubah fakta kanon yang diberikan."
            val userPrompt = """
                Judul novel: $title
                Premis: $synopsis
                Blueprint:
                $blueprint
                Arc besar dan subplot:
                $plot
                Dunia dan aturan:
                $world
                Tokoh:
                $characters
                Kanon yang disetujui:
                $canon
                Bab: $selectedChapterNo
                Judul bab: $chapterTitle
                Outline dan arahan:
                $chapterOutline

                Tulis draf bab lengkap dengan adegan, dialog alami, perkembangan konflik, dan penutup yang mendorong kelanjutan cerita. Jangan menambahkan judul atau catatan di luar naskah.
            """.trimIndent()
            generating = true
            aiStatus = "AI sedang menyusun draf. Naskah yang sudah terisi tidak akan ditimpa."
            scope.launch {
                try {
                    val draft = AiClient.chat(config, systemPrompt, userPrompt)
                    if (chapterContent.isBlank()) {
                        chapterContent = draft
                        aiStatus = "Draf berhasil dibuat. Periksa dan sunting sebelum dianggap final."
                    } else {
                        aiStatus = "Bab sudah berisi naskah; hasil AI tidak diterapkan untuk mencegah penimpaan."
                    }
                } catch (error: Exception) {
                    aiStatus = "Generasi gagal: ${error.message ?: "Periksa koneksi dan pengaturan AI."}"
                } finally { generating = false }
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (generating) "AI sedang menulis..." else "✦ Tulis Bab dengan AI")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { persistCurrentChapter() },
                modifier = Modifier.weight(1f)) { Text("Simpan Sekarang") }
            OutlinedButton(onClick = { confirmDeleteProject = true }) { Text("Hapus Proyek") }
        }
    }
}
