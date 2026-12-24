package com.tiranoraurus.shopeerp1hunter

import android.content.Intent
import android.net.Uri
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
import org.json.JSONArray
import org.json.JSONObject

data class WatchedProduct(
    val id: Long,
    val name: String,
    val url: String,
    val itemPrice: Long?,
    val totalPrice: Long?
)

class MainActivity : ComponentActivity() {
    private var incomingShare by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingShare = sharedText(intent)
        setContent {
            HunterApp(
                sharedText = incomingShare,
                onShareHandled = { incomingShare = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingShare = sharedText(intent)
    }

    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HunterApp(sharedText: String?, onShareHandled: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("rp1_hunter", 0) }
    var products by remember {
        mutableStateOf(loadProducts(prefs.getString("products", "[]") ?: "[]"))
    }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var itemPrice by remember { mutableStateOf("") }
    var totalPrice by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var shareNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sharedText) {
        val incoming = sharedText?.trim().orEmpty()
        if (incoming.isNotEmpty()) {
            val sharedUrl = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE)
                .find(incoming)?.value
                ?.trimEnd('.', ',', ')', ']', '}', '!')
            if (sharedUrl != null && isShopeeUrl(sharedUrl)) {
                url = sharedUrl
                val suggestedName = incoming.replace(sharedUrl, "").trim()
                name = suggestedName.takeIf { it.isNotBlank() }?.take(100) ?: "Produk dari Shopee"
                shareNotice = "Tautan diterima dari menu Bagikan. Periksa nama dan tautannya, lalu tekan Simpan produk."
                error = null
            } else {
                error = "Teks yang dibagikan tidak berisi tautan Shopee yang dikenali."
            }
            onShareHandled()
        }
    }

    fun persist(updated: List<WatchedProduct>) {
        products = updated
        prefs.edit().putString("products", saveProducts(updated)).apply()
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFEE4D2D))) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Shopee Rp1 Hunter", fontWeight = FontWeight.Bold)
                            Text("Asisten pemantau promo pribadi", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp, top = 12.dp)
            ) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Akses aplikasi Shopee", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Tombol ini membuka aplikasi Shopee yang terpasang di HP. Jika Anda sudah login, sesi tetap dikelola oleh Shopee. Rp1 Hunter tidak membaca password, OTP, cookie, voucher pribadi, atau isi akun secara otomatis.")
                            Button(
                                onClick = {
                                    val launchIntent = context.packageManager.getLaunchIntentForPackage("com.shopee.id")
                                    if (launchIntent == null) {
                                        Toast.makeText(context, "Aplikasi Shopee tidak ditemukan. Pastikan Shopee sudah terpasang.", Toast.LENGTH_LONG).show()
                                    } else {
                                        runCatching { context.startActivity(launchIntent) }
                                            .onFailure { Toast.makeText(context, "Shopee tidak dapat dibuka.", Toast.LENGTH_LONG).show() }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Buka aplikasi Shopee") }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Dua target promo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("• Harga barang tepat Rp1 (ongkir terpisah)")
                            Text("• Total pembayaran tepat Rp1 (termasuk ongkir/biaya)")
                            Text("Harga dan total akhir tetap harus diperiksa di aplikasi Shopee.")
                        }
                    }
                }
                item {
                    Text("Tambahkan produk incaran", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Cara cepat: buka produk di Shopee, pilih Bagikan, lalu pilih Shopee Rp1 Hunter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (shareNotice != null) {
                        Text(shareNotice!!, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Nama produk") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(url, { url = it }, label = { Text("Tautan produk Shopee") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(itemPrice, { itemPrice = it.filter(Char::isDigit) }, label = { Text("Harga barang (Rp) — opsional") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(totalPrice, { totalPrice = it.filter(Char::isDigit) }, label = { Text("Total termasuk ongkir (Rp) — opsional") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                    Button(
                        onClick = {
                            if (name.isBlank()) error = "Masukkan nama produk."
                            else if (!isShopeeUrl(url.trim())) error = "Masukkan tautan Shopee yang valid."
                            else {
                                val p = WatchedProduct(System.currentTimeMillis(), name.trim(), url.trim(), itemPrice.toLongOrNull(), totalPrice.toLongOrNull())
                                persist(listOf(p) + products)
                                name = ""; url = ""; itemPrice = ""; totalPrice = ""; error = null; shareNotice = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Simpan produk") }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daftar produk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${products.size} tersimpan", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (products.isEmpty()) {
                    item { Text("Belum ada produk. Bagikan tautan produk dari Shopee atau masukkan tautannya secara manual.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(products, key = { it.id }) { product ->
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Harga barang: ${product.itemPrice?.let { rupiah(it) } ?: "belum dicatat"}")
                            Text("Total pembayaran: ${product.totalPrice?.let { rupiah(it) } ?: "belum dicatat"}")
                            Text(
                                "Target harga barang Rp1: " + when (product.itemPrice) {
                                    1L -> "COCOK — harga barang tepat Rp1"
                                    null -> "BELUM DIPERIKSA"
                                    else -> "TIDAK COCOK"
                                },
                                color = if (product.itemPrice == 1L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (product.itemPrice == 1L) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                "Target total akhir Rp1: " + when (product.totalPrice) {
                                    1L -> "COCOK — total pembayaran tepat Rp1"
                                    null -> "BELUM DIPERIKSA"
                                    else -> "TIDAK COCOK"
                                },
                                color = if (product.totalPrice == 1L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (product.totalPrice == 1L) FontWeight.Bold else FontWeight.Normal
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(product.url)))
                                    }.onFailure { error = "Tidak dapat membuka tautan produk." }
                                }, modifier = Modifier.weight(1f)) { Text("Buka di Shopee") }
                                IconButton(onClick = { persist(products.filterNot { it.id == product.id }) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus produk")
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Batasan: aplikasi belum menemukan Flash Sale atau harga Rp1 secara otomatis dan belum memantau stok. Harga tidak diverifikasi oleh aplikasi. Pemantauan otomatis memerlukan sumber data resmi atau izin yang sesuai. Pembelian tetap dikonfirmasi sendiri oleh pengguna.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun isShopeeUrl(raw: String): Boolean {
    val host = runCatching { Uri.parse(raw).host.orEmpty().lowercase() }.getOrDefault("")
    return host == "shopee.co.id" || host.endsWith(".shopee.co.id") ||
        host == "shope.ee" || host.endsWith(".shope.ee")
}

private fun rupiah(value: Long) = "Rp" + "%,d".format(value).replace(',', '.')

private fun loadProducts(raw: String): List<WatchedProduct> = runCatching {
    val array = JSONArray(raw)
    (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        WatchedProduct(o.getLong("id"), o.getString("name"), o.getString("url"),
            if (o.isNull("itemPrice")) null else o.getLong("itemPrice"),
            if (o.isNull("totalPrice")) null else o.getLong("totalPrice"))
    }
}.getOrDefault(emptyList())

private fun saveProducts(products: List<WatchedProduct>): String {
    val array = JSONArray()
    products.forEach { p ->
        array.put(JSONObject().put("id", p.id).put("name", p.name).put("url", p.url)
            .put("itemPrice", p.itemPrice ?: JSONObject.NULL)
            .put("totalPrice", p.totalPrice ?: JSONObject.NULL))
    }
    return array.toString()
}
