package com.tiranoraurus.shopeerp1hunter
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WatchedProduct(val id: Long, val name: String, val url: String, val itemPrice: Long?, val totalPrice: Long?, val promoAtMillis: Long? = null)

class MainActivity : ComponentActivity() {
    private var incomingShare by mutableStateOf<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingShare = sharedText(intent)
        setContent { HunterApp(incomingShare) { incomingShare = null } }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent); incomingShare = sharedText(intent)
    }
    private fun sharedText(intent: Intent?): String? {
        if (intent == null || (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE)) return null
        val pieces = mutableListOf<String>()
        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.let { pieces.add(it) }
        intent.getStringExtra(Intent.EXTRA_HTML_TEXT)?.let { pieces.add(it) }
        intent.dataString?.let { pieces.add(it) }
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                runCatching { clip.getItemAt(i).coerceToText(this)?.toString() }
                    .getOrNull()?.takeIf { it.isNotBlank() }?.let { pieces.add(it) }
            }
        }
        return pieces.distinct().joinToString(" ").takeIf { it.isNotBlank() }
    }
}

class PromoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("rp1_hunter", Context.MODE_PRIVATE)
            loadProducts(prefs.getString("products", "[]") ?: "[]").forEach { p -> p.promoAtMillis?.let { schedulePromo(context, p, it) } }
            return
        }
        if (intent.action != ACTION_PROMO_ALERT) return
        val id = intent.getLongExtra("product_id", 0L)
        val name = intent.getStringExtra("product_name") ?: "Produk incaran"
        val url = intent.getStringExtra("product_url") ?: return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Pengingat Flash Sale", NotificationManager.IMPORTANCE_HIGH))
        val openIntent = PendingIntent.getActivity(context, id.toInt(), Intent(Intent.ACTION_VIEW, Uri.parse(url)), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(if (intent.getBooleanExtra("is_reminder", false)) "Flash Sale 5 menit lagi" else "Flash Sale dimulai")
            .setContentText("$name — buka produk di Shopee").setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true).setContentIntent(openIntent).build()
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(context).notify(id.toInt(), notification)
        }
    }
}

private const val ACTION_PROMO_ALERT = "com.tiranoraurus.shopeerp1hunter.PROMO_ALERT"
private const val CHANNEL_ID = "rp1_flash_sale"

private fun schedulePromo(context: Context, product: WatchedProduct, atMillis: Long) {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    fun addAlarm(triggerAt: Long, reminder: Boolean, requestCode: Int) {
        if (triggerAt <= System.currentTimeMillis()) return
        val intent = Intent(context, PromoAlarmReceiver::class.java).apply {
            action = ACTION_PROMO_ALERT
            putExtra("product_id", product.id); putExtra("product_name", product.name)
            putExtra("product_url", product.url); putExtra("is_reminder", reminder)
        }
        val pending = PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
    }
    val base = product.id.hashCode()
    addAlarm(atMillis - 5 * 60 * 1000L, true, base xor 0x13579BDF)
    addAlarm(atMillis, false, base)
}
private fun cancelPromo(context: Context, id: Long) {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    listOf(id.hashCode() xor 0x13579BDF, id.hashCode()).forEach { code ->
        val intent = Intent(context, PromoAlarmReceiver::class.java).apply { action = ACTION_PROMO_ALERT }
        val pending = PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.cancel(pending)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HunterApp(sharedText: String?, onShareHandled: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("rp1_hunter", 0) }
    var products by remember { mutableStateOf(loadProducts(prefs.getString("products", "[]") ?: "[]")) }
    var name by remember { mutableStateOf("") }; var url by remember { mutableStateOf("") }
    var promoAt by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }; var shareNotice by remember { mutableStateOf<String?>(null) }
    var editingId by remember { mutableStateOf<Long?>(null) }; var editingAt by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(sharedText) {
        val incoming = sharedText?.trim().orEmpty()
        if (incoming.isNotEmpty()) {
            val sharedUrl = extractShopeeUrl(incoming)
            if (sharedUrl != null) {
                url = sharedUrl
                name = incoming.replace(sharedUrl, "").trim().takeIf { it.isNotBlank() }?.take(100) ?: "Produk dari Shopee"
                shareNotice = "Tautan Shopee diterima. Periksa data, lalu simpan target."
            } else error = "Teks yang dibagikan tidak berisi tautan Shopee yang dikenali."
            onShareHandled()
        }
    }
    fun persist(updated: List<WatchedProduct>) {
        products = updated; prefs.edit().putString("products", saveProducts(updated)).apply()
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFEE4D2D))) {
        Scaffold(topBar = { TopAppBar(title = { Column {
            Text("Shopee Rp1 Hunter", fontWeight = FontWeight.Bold)
            Text("Asisten target Flash Sale pribadi", style = MaterialTheme.typography.labelSmall)
        } }) }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 28.dp, top = 12.dp)) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Akses Shopee", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Sesi login tetap berada di Shopee. Aplikasi ini tidak membaca password, OTP, cookie, voucher pribadi, atau isi akun.")
                            Button(onClick = {
                                val launch = context.packageManager.getLaunchIntentForPackage("com.shopee.id")
                                if (launch == null) Toast.makeText(context, "Aplikasi Shopee tidak ditemukan.", Toast.LENGTH_LONG).show()
                                else runCatching { context.startActivity(launch) }.onFailure { Toast.makeText(context, "Shopee tidak dapat dibuka.", Toast.LENGTH_LONG).show() }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Buka aplikasi Shopee") }
                            OutlinedButton(onClick = {
                                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                                    (context as? ComponentActivity)?.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
                                else Toast.makeText(context, "Izin notifikasi sudah tersedia.", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.fillMaxWidth()) { Text("Aktifkan izin notifikasi") }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Sesi Flash Sale", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Pilih satu produk untuk setiap sesi: pukul 00.00, 12.00, atau 20.00.")
                            Text("Aplikasi menyimpan target dan mengingatkan Anda. Checkout dan pembayaran tetap dilakukan sendiri di Shopee.")
                        }
                    }
                }
                item {
                    Text("Tambah target produk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Untuk menambah banyak produk: buka produk di Shopee → Bagikan → pilih Shopee Rp1 Hunter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (shareNotice != null) Text(shareNotice!!, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(name, { name = it }, label = { Text("Nama produk") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(url, { url = it }, label = { Text("Tautan produk Shopee") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    FlashSaleSessionPicker(promoAt, { promoAt = it }, { promoAt = null }, "Jadwal sesi Flash Sale")
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                    Button(onClick = {
                        if (name.isBlank()) error = "Masukkan nama produk."
                        else if (extractShopeeUrl(url) == null) error = "Tautan tidak dikenali. Tempel tautan produk Shopee lengkap, misalnya https://shopee.co.id/..."
                        else {
                            val normalizedUrl = extractShopeeUrl(url)!!
                            val duplicateSession = promoAt?.let { selected -> products.any { it.promoAtMillis?.let { existing -> sessionKey(existing) == sessionKey(selected) } == true } } ?: false
                            if (duplicateSession) {
                                error = "Sesi tersebut sudah memiliki target produk. Hapus atau ubah jadwal target lama terlebih dahulu."
                            } else {
                                val p = WatchedProduct(System.currentTimeMillis(), name.trim(), normalizedUrl, null, null, promoAt)
                                persist(listOf(p) + products); promoAt?.let { schedulePromo(context, p, it) }
                                name = ""; url = ""; promoAt = null; error = null; shareNotice = null
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Simpan target produk") }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daftar target", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${products.size} produk", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (products.isEmpty()) item { Text("Belum ada target. Bagikan tautan produk dari Shopee atau masukkan secara manual.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(products, key = { it.id }) { p ->
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Sesi: ${p.promoAtMillis?.let { formatSession(it) } ?: "belum diatur"}", style = MaterialTheme.typography.bodySmall)
                            if (editingId == p.id) {
                                FlashSaleSessionPicker(editingAt, { editingAt = it }, { editingAt = null }, "Ubah sesi Flash Sale")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val changed = p.copy(promoAtMillis = editingAt)
                                        persist(products.map { if (it.id == p.id) changed else it })
                                        cancelPromo(context, p.id); editingAt?.let { schedulePromo(context, changed, it) }
                                        editingId = null; editingAt = null
                                    }, modifier = Modifier.weight(1f)) { Text("Simpan jadwal") }
                                    TextButton(onClick = { editingId = null; editingAt = null }) { Text("Batal") }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.url))) }
                                        .onFailure { error = "Tidak dapat membuka tautan produk." }
                                }, modifier = Modifier.weight(1f)) { Text("Buka produk") }
                                OutlinedButton(onClick = { editingId = p.id; editingAt = p.promoAtMillis ?: System.currentTimeMillis() + 86_400_000L }) { Text("Jadwal") }
                                TextButton(onClick = {
                                    persist(listOf(p) + products.filterNot { it.id == p.id })
                                }) { Text("Prioritaskan") }
                                IconButton(onClick = { cancelPromo(context, p.id); persist(products.filterNot { it.id == p.id }) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus produk")
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Pengingat memakai penjadwalan Android yang dapat tertunda oleh mode hemat baterai atau pembatasan sistem. Aplikasi belum membaca Flash Sale, stok, voucher, atau harga otomatis. Notifikasi mengikuti jadwal yang Anda masukkan. Pembelian tetap dikonfirmasi sendiri di Shopee.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun FlashSaleSessionPicker(selected: Long?, onSelected: (Long) -> Unit, onClear: () -> Unit, label: String) {
    val context = LocalContext.current
    var dateAnchor by remember(selected) { mutableStateOf(selected ?: System.currentTimeMillis()) }
    fun chooseSession(hour: Int) {
        val chosen = Calendar.getInstance().apply {
            timeInMillis = dateAnchor
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        onSelected(chosen.timeInMillis)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(selected?.let { formatSession(it) } ?: "Belum ditentukan", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = {
            val cal = Calendar.getInstance().apply { timeInMillis = dateAnchor }
            DatePickerDialog(context, { _, year, month, day ->
                dateAnchor = Calendar.getInstance().apply {
                    timeInMillis = dateAnchor
                    set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day)
                }.timeInMillis
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }, modifier = Modifier.fillMaxWidth()) { Text("Pilih tanggal Flash Sale") }
        Text("Pilih sesi", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 12, 20).forEach { hour ->
                val active = selected?.let { Calendar.getInstance().apply { timeInMillis = it }.get(Calendar.HOUR_OF_DAY) == hour } == true
                OutlinedButton(onClick = { chooseSession(hour) }, modifier = Modifier.weight(1f)) {
                    Text(String.format(Locale.US, "%02d.00", hour))
                }
            }
        }
        if (selected != null) TextButton(onClick = onClear) { Text("Hapus jadwal sesi") }
    }
}

private fun formatDateTime(value: Long) = SimpleDateFormat("EEE, dd MMM yyyy • HH:mm", Locale("id", "ID")).format(Date(value))
private fun formatSession(value: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = value }
    return SimpleDateFormat("EEE, dd MMM yyyy", Locale("id", "ID")).format(Date(value)) +
        " • " + String.format(Locale.US, "%02d.00", cal.get(Calendar.HOUR_OF_DAY))
}
private fun sessionKey(value: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = value }
    return String.format(Locale.US, "%04d%02d%02d-%02d", cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.HOUR_OF_DAY))
}
private fun extractShopeeUrl(raw: String): String? {
    // Extract a URL from a shared title, plain text, HTML-like share text, or pasted paragraph.
    val pattern = Regex("""(?i)(?:https?://|www\.)?[^\s<>"']+""")
    val allowedHosts = setOf("shopee.co.id", "shope.ee", "shp.ee")
    for (match in pattern.findAll(raw)) {
        var candidate = match.value.trim().trimStart('(', '[', '{', '"', '\'')
            .trimEnd('.', ',', ';', ':', ')', ']', '}', '!', '?', '"', '\'')
        if (candidate.isBlank()) continue
        if (candidate.startsWith("www.", true)) candidate = "https://$candidate"
        else if (!candidate.startsWith("http://", true) && !candidate.startsWith("https://", true))
            candidate = "https://$candidate"
        val uri = runCatching { Uri.parse(candidate) }.getOrNull() ?: continue
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: continue
        val validHost = allowedHosts.any { host == it || host.endsWith(".$it") }
        if (validHost && uri.path.orEmpty().isNotBlank()) return candidate
    }
    return null
}
private fun isShopeeUrl(raw: String): Boolean = extractShopeeUrl(raw) != null
private fun rupiah(value: Long) = "Rp" + "%,d".format(value).replace(',', '.')
private fun loadProducts(raw: String): List<WatchedProduct> = runCatching {
    val array = JSONArray(raw)
    (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        WatchedProduct(o.getLong("id"), o.getString("name"), o.getString("url"),
            if (o.isNull("itemPrice")) null else o.getLong("itemPrice"),
            if (o.isNull("totalPrice")) null else o.getLong("totalPrice"),
            if (o.has("promoAtMillis") && !o.isNull("promoAtMillis")) o.getLong("promoAtMillis") else null)
    }
}.getOrDefault(emptyList())
private fun saveProducts(products: List<WatchedProduct>): String {
    val array = JSONArray()
    products.forEach { p -> array.put(JSONObject().put("id", p.id).put("name", p.name).put("url", p.url)
        .put("itemPrice", p.itemPrice ?: JSONObject.NULL).put("totalPrice", p.totalPrice ?: JSONObject.NULL)
        .put("promoAtMillis", p.promoAtMillis ?: JSONObject.NULL)) }
    return array.toString()
}
