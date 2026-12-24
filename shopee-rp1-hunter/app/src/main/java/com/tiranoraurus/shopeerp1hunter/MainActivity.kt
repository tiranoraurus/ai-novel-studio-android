package com.tiranoraurus.shopeerp1hunter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HunterApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HunterApp() {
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
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Dua target promo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("• Harga barang tepat Rp1 (ongkir terpisah)")
                            Text("• Total pembayaran tepat Rp1 (termasuk ongkir/biaya)")
                            Text("Data harga harus diperiksa di aplikasi Shopee sebelum membeli.")
                        }
                    }
                }
                item {
                    Text("Tambahkan produk incaran", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(name, { name = it }, label = { Text("Nama produk") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(url, { url = it }, label = { Text("Tautan produk Shopee") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(itemPrice, { itemPrice = it.filter(Char::isDigit) }, label = { Text("Harga barang (Rp) — opsional") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(totalPrice, { totalPrice = it.filter(Char::isDigit) }, label = { Text("Total termasuk ongkir (Rp) — opsional") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                    Button(
                        onClick = {
                            val host = runCatching { Uri.parse(url.trim()).host.orEmpty().lowercase() }.getOrDefault("")
                            if (name.isBlank()) error = "Masukkan nama produk."
                            else if (!(host == "shopee.co.id" || host.endsWith(".shopee.co.id") || host == "shope.ee" || host.endsWith(".shope.ee"))) error = "Masukkan tautan Shopee yang valid."
                            else {
                                val p = WatchedProduct(System.currentTimeMillis(), name.trim(), url.trim(), itemPrice.toLongOrNull(), totalPrice.toLongOrNull())
                                persist(listOf(p) + products)
                                name = ""; url = ""; itemPrice = ""; totalPrice = ""; error = null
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
                    item { Text("Belum ada produk. Tambahkan tautan produk Shopee untuk mulai mencatat target harga.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(products, key = { it.id }) { product ->
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Harga barang: ${product.itemPrice?.let { rupiah(it) } ?: "belum dicatat"}")
                            Text("Total pembayaran: ${product.totalPrice?.let { rupiah(it) } ?: "belum dicatat"}")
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
                        "Catatan: versi awal ini menyimpan daftar produk secara lokal dan membuka tautan Shopee. Aplikasi belum membaca Flash Sale atau stok secara otomatis. Pemantauan otomatis hanya dapat ditambahkan melalui sumber data resmi/yang diizinkan Shopee.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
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
