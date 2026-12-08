package com.example.easyreader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            EasyReaderApp()
        }
    }
}

@Composable
fun EasyReaderApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("easy_reader_prefs", Context.MODE_PRIVATE) }

    var savedUriString by remember { mutableStateOf(prefs.getString("last_uri", null)) }
    var bookTitle by remember { mutableStateOf(prefs.getString("last_title", "Книга не выбрана") ?: "Книга не выбрана") }
    var bookText by remember { mutableStateOf("") }
    var isReading by remember { mutableStateOf(false) }
    var fontSizeSp by remember { mutableIntStateOf(prefs.getInt("font_size", 24)) }
    var isDarkTheme by remember { mutableStateOf(prefs.getBoolean("dark_theme", false)) }

    fun loadBook(uri: Uri) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                bookText = stream.bufferedReader(Charsets.UTF_8).readText()
                isReading = true
            }
        } catch (_: Exception) {
            bookText = "Не удалось открыть файл. Попробуйте выбрать книгу заново."
            isReading = true
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }

            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Моя книга"
            savedUriString = uri.toString()
            bookTitle = name
            prefs.edit()
                .putString("last_uri", uri.toString())
                .putString("last_title", name)
                .putInt("scroll_pos", 0)
                .apply()
            loadBook(uri)
        }
    }

    val bgColor = if (isDarkTheme) Color(0xFF121212) else Color(0xFFFAF6EE)
    val textColor = if (isDarkTheme) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bgColor
    ) {
        if (!isReading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Мои книги",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                Spacer(modifier = Modifier.height(32.dp))

                if (savedUriString != null) {
                    Button(
                        onClick = { loadBook(Uri.parse(savedUriString)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("ПРОДОЛЖИТЬ ЧТЕНИЕ", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = bookTitle,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                Button(
                    onClick = { filePicker.launch(arrayOf("text/plain")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1))
                ) {
                    Text("ВЫБРАТЬ КНИГУ (.TXT)", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedButton(
                    onClick = {
                        isDarkTheme = !isDarkTheme
                        prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (isDarkTheme) "ВКЛЮЧИТЬ СВЕТЛЫЙ ФОН" else "ВКЛЮЧИТЬ ТЁМНЫЙ ФОН",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                }
            }
        } else {
            val scrollState = rememberScrollState(initial = prefs.getInt("scroll_pos", 0))
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(scrollState.value) {
                prefs.edit().putInt("scroll_pos", scrollState.value).apply()
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkTheme) Color(0xFF1E1E1E) else Color(0xFFEFE8D8))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = { isReading = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("МЕНЮ", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = bookTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = bookText,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.45).sp,
                        color = textColor
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkTheme) Color(0xFF1E1E1E) else Color(0xFFEFE8D8))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (fontSizeSp > 18) {
                                fontSizeSp -= 2
                                prefs.edit().putInt("font_size", fontSizeSp).apply()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Шрифт −", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (fontSizeSp < 42) {
                                fontSizeSp += 2
                                prefs.edit().putInt("font_size", fontSizeSp).apply()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Шрифт +", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                scrollState.animateScrollTo(scrollState.value + 600)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(60.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Дальше ↓", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
