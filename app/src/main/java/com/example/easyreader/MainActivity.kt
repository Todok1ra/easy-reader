package com.example.easyreader

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class BookResult(
    val id: Int,
    val title: String,
    val author: String,
    val txtUrl: String?
)

private enum class Screen {
    HOME, SEARCH, READER
}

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
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf(Screen.HOME) }
    var bookId by remember { mutableIntStateOf(prefs.getInt("last_book_id", -1)) }
    var bookTitle by remember { mutableStateOf(prefs.getString("last_title", "") ?: "") }
    var bookText by remember { mutableStateOf("") }
    var fontSizeSp by remember { mutableIntStateOf(prefs.getInt("font_size", 24)) }
    var isDarkTheme by remember { mutableStateOf(prefs.getBoolean("dark_theme", false)) }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var statusText by remember { mutableStateOf("Введите название книги или автора и нажмите «Найти»") }
    var isLoading by remember { mutableStateOf(false) }

    fun cacheFileForBook(id: Int): File {
        val dir = File(context.filesDir, "books")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "book_$id.txt")
    }

    fun openCachedBook(id: Int, title: String) {
        val file = cacheFileForBook(id)
        if (file.exists()) {
            bookId = id
            bookTitle = title
            bookText = file.readText(Charsets.UTF_8)
            prefs.edit()
                .putInt("last_book_id", id)
                .putString("last_title", title)
                .apply()
            screen = Screen.READER
        }
    }

    fun searchBooks() {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            statusText = "Напишите слово для поиска, например: Tolstoy или war"
            return
        }
        scope.launch {
            isLoading = true
            statusText = "Ищем книги..."
            results = emptyList()
            try {
                val found = withContext(Dispatchers.IO) {
                    val encoded = URLEncoder.encode(trimmed, "UTF-8")
                    val jsonStr = fetchUrlText("https://gutendex.com/books/?search=$encoded")
                    parseBooks(jsonStr)
                }
                results = found
                statusText = if (found.isEmpty()) {
                    "Ничего не найдено с текстом (.txt). Попробуйте другое слово."
                } else {
                    "Найдено книг: ${found.size}. Нажмите на книгу, чтобы открыть."
                }
            } catch (e: Exception) {
                val reason = e.localizedMessage ?: e.javaClass.simpleName
                statusText = "Сбой запроса: $reason"
            } finally {
                isLoading = false
            }
        }
    }

    fun openBookFromSearch(book: BookResult) {
        val cached = cacheFileForBook(book.id)
        if (cached.exists()) {
            prefs.edit().putInt("scroll_pos", 0).apply()
            openCachedBook(book.id, book.title)
            return
        }
        if (book.txtUrl == null) {
            statusText = "У этой книги нет текстовой версии (.txt) в каталоге."
            return
        }
        scope.launch {
            isLoading = true
            statusText = "Открываем «${book.title}»..."
            try {
                val rawText = withContext(Dispatchers.IO) {
                    fetchUrlText(book.txtUrl)
                }
                withContext(Dispatchers.IO) {
                    cached.writeText(rawText, Charsets.UTF_8)
                }
                prefs.edit().putInt("scroll_pos", 0).apply()
                openCachedBook(book.id, book.title)
            } catch (e: Exception) {
                val reason = e.localizedMessage ?: e.javaClass.simpleName
                statusText = "Не удалось открыть книгу: $reason"
            } finally {
                isLoading = false
            }
        }
    }

    val bgColor = if (isDarkTheme) Color(0xFF121212) else Color(0xFFFAF6EE)
    val cardColor = if (isDarkTheme) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val barColor = if (isDarkTheme) Color(0xFF1E1E1E) else Color(0xFFEFE8D8)
    val textColor = if (isDarkTheme) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)

    Surface(modifier = Modifier.fillMaxSize(), color = bgColor) {
        when (screen) {
            Screen.HOME -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Читалка",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    if (bookId != -1 && cacheFileForBook(bookId).exists()) {
                        Button(
                            onClick = { openCachedBook(bookId, bookTitle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp),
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
                        onClick = { screen = Screen.SEARCH },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1))
                    ) {
                        Text("ПОИСК КНИГ", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    OutlinedButton(
                        onClick = {
                            isDarkTheme = !isDarkTheme
                            prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (isDarkTheme) "СВЕТЛЫЙ ФОН" else "ТЁМНЫЙ ФОН",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    }
                }
            }

            Screen.SEARCH -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { screen = Screen.HOME },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(56.dp)
                        ) {
                            Text("НАЗАД", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = "Поиск книг",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 22.sp, color = textColor),
                        placeholder = { Text("Название или автор...", fontSize = 20.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { searchBooks() },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1))
                    ) {
                        Text(
                            text = if (isLoading) "ПОДОЖДИТЕ..." else "НАЙТИ",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = statusText,
                        fontSize = 18.sp,
                        color = textColor
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(results, key = { it.id }) { item ->
                            Surface(
                                color = cardColor,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isLoading) { openBookFromSearch(item) }
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = item.title,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.author,
                                        fontSize = 18.sp,
                                        color = textColor.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Screen.READER -> {
                val scrollState = rememberScrollState(initial = prefs.getInt("scroll_pos", 0))

                LaunchedEffect(scrollState.value) {
                    prefs.edit().putInt("scroll_pos", scrollState.value).apply()
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(barColor)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { screen = Screen.HOME },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("МЕНЮ", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = bookTitle,
                            fontSize = 19.sp,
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
                            .background(barColor)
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
                                .height(62.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Шрифт −", fontSize = 19.sp, fontWeight = FontWeight.Bold)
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
                                .height(62.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Шрифт +", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    scrollState.animateScrollTo(scrollState.value + 650)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(62.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Дальше ↓", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun fetchUrlText(urlString: String): String {
    var currentUrl = urlString
    repeat(5) {
        val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) EasyReaderApp/1.0")
        }
        try {
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: throw IllegalStateException("Redirect without Location")
                currentUrl = URL(URL(currentUrl), loc).toString()
                return@repeat
            }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
        } finally {
            conn.disconnect()
        }
    }
    throw IllegalStateException("Too many redirects")
}

private fun parseBooks(jsonStr: String): List<BookResult> {
    val root = JSONObject(jsonStr)
    val arr = root.optJSONArray("results") ?: return emptyList()
    val out = mutableListOf<BookResult>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optInt("id", -1)
        val title = obj.optString("title", "Без названия")
        val authorsArr = obj.optJSONArray("authors")
        val author = if (authorsArr != null && authorsArr.length() > 0) {
            authorsArr.optJSONObject(0)?.optString("name", "Автор неизвестен") ?: "Автор неизвестен"
        } else {
            "Автор неизвестен"
        }
        val formats = obj.optJSONObject("formats")
        val txtUrl = pickPlainTextUrl(formats)
        if (id != -1 && txtUrl != null) {
            out.add(BookResult(id = id, title = title, author = author, txtUrl = txtUrl))
        }
    }
    return out
}

private fun pickPlainTextUrl(formats: JSONObject?): String? {
    if (formats == null) return null
    val keys = formats.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        if (k.startsWith("text/plain") && !k.contains("zip")) {
            val url = formats.optString(k, "")
            if (url.isNotBlank()) return url
        }
    }
    return null
}
