package com.mehmetcengizakdag.urunsayimai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mehmetcengizakdag.urunsayimai.network.ApiClient
import com.mehmetcengizakdag.urunsayimai.network.ScanResponse
import kotlinx.coroutines.launch

private val Ink = Color(0xFF101522)
private val Panel = Color(0xFF1B2433)
private val Gold = Color(0xFFE0B45C)
private val Muted = Color(0xFF9EABC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Ink, surface = Panel)) { Dashboard() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dashboard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var serverUrl by remember { mutableStateOf("http://10.0.2.2:8000/") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Sayım için ürün fotoğrafı seçin veya kamerayla çekin.") }
    var result by remember { mutableStateOf<ScanResponse?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { imageUri = it; result = null }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "sayim_${System.currentTimeMillis()}.jpg")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
            val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { out -> bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out) }
                imageUri = it
            }
            result = null
        }
    }
    Scaffold(containerColor = Ink, topBar = {
        TopAppBar(
            title = { Column { Text("ÜRÜN SAYIM AI", fontWeight = FontWeight.Black, letterSpacing = 1.5.sp); Text("Akıllı stok ve raf analizi", color = Muted, fontSize = 11.sp) } },
            actions = { IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Ayarlar", tint = Gold) } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink, titleContentColor = Gold)
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("GÖRÜNTÜDEN SAYIM", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Rafınızı fotoğraflayın, ürünleri yapay zekâ ile analiz edin.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { picker.launch("image/*") }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(6.dp)); Text("Fotoğraf seç") }
                            OutlinedButton(onClick = { camera.launch(null) }, border = androidx.compose.foundation.BorderStroke(1.dp, Gold), colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) { Icon(Icons.Default.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text("Kamera") }
                        }
                    }
                }
            }
            item { imageUri?.let { Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) { AsyncImage(model = it, contentDescription = "Sayım fotoğrafı", modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) } } }
            item {
                Button(onClick = {
                    val uri = imageUri
                    if (uri == null) message = "Önce bir fotoğraf seçin."
                    else scope.launch {
                        busy = true
                        message = "Görüntü analiz ediliyor…"
                        try { result = ApiClient(serverUrl).scan(context, uri); message = "Analiz tamamlandı." }
                        catch (e: Exception) { message = "Bağlantı/analiz hatası: ${e.message ?: "Bilinmeyen hata"}. Sunucu adresini ve bağlantıyı kontrol edin." }
                        finally { busy = false }
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink), shape = RoundedCornerShape(14.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Ink, strokeWidth = 2.dp) else Icon(Icons.Default.AutoAwesome, null)
                    Spacer(Modifier.width(8.dp)); Text(if (busy) "ANALİZ EDİLİYOR" else "YAPAY ZEKÂ İLE SAY", fontWeight = FontWeight.Bold)
                }
            }
            item { Text(message, color = Muted, fontSize = 13.sp) }
            result?.let { data ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("SAYIM SONUCU", color = Gold, fontWeight = FontWeight.Bold)
                            Text("${data.total} ürün", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                            Text("Motor: ${data.engine} · OCR: ${data.ocrText.size} metin", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(10.dp))
                            data.counts.forEach { (name, count) -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(name.replaceFirstChar { it.uppercase() }, color = Color.White); Text(count.toString(), color = Gold, fontWeight = FontWeight.Bold) } }
                            if (data.ocrText.isNotEmpty()) { HorizontalDivider(color = Muted.copy(alpha=.25f)); Text("Okunan yazılar", color = Gold, fontWeight = FontWeight.Bold); data.ocrText.take(12).forEach { Text("• $it", color = Muted, fontSize = 12.sp) } }
                        }
                    }
                }
            }
            item {
                Text("ÖZELLİKLER", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Feature("Görüntü AI", Icons.Default.Visibility, Modifier.weight(1f)); Feature("OCR", Icons.Default.TextFields, Modifier.weight(1f)); Feature("Barkod", Icons.Default.QrCodeScanner, Modifier.weight(1f)) }
                Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Feature("Stok raporu", Icons.Default.Inventory2, Modifier.weight(1f)); Feature("CSV dışa aktarım", Icons.Default.TableChart, Modifier.weight(1f)); Feature("Video API", Icons.Default.VideoLibrary, Modifier.weight(1f)) }
            }
            item { Text("Yapımcı: Mehmet Cengiz Akdağ  ·  Sürüm 1.0.0", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 12.dp)) }
        }
    }
    if (showSettings) AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("Sunucu ayarları") }, text = { Column { Text("Analiz sunucusunun adresi", color = Muted); OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, singleLine = true, placeholder = { Text("http://10.0.2.2:8000/") }) } }, confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Kaydet") } }, containerColor = Panel, titleContentColor = Gold, textContentColor = Color.White)
}

@Composable private fun Feature(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null, tint = Gold); Spacer(Modifier.height(4.dp)); Text(label, color = Color.White, fontSize = 10.sp) } }
}
