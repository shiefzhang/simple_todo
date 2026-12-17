package com.pyrrhus.todo

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- 数据模型 ----------
data class Todo(
    val id: Long,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long = id,   // 创建时间（毫秒）
    val doneAt: Long = 0L,      // 完成时间（未完成为 0）
)

// ---------- 时间格式化：短格式，到分 ----------
// 当天 → "14:38"；非当天 → "12-17 14:38"
fun formatTime(ts: Long): String {
    if (ts <= 0) return ""
    val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val fmt = if (dayFmt.format(Date(System.currentTimeMillis())) == dayFmt.format(Date(ts)))
        SimpleDateFormat("HH:mm", Locale.getDefault())
    else SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return fmt.format(Date(ts))
}

// ---------- 持久化：SharedPreferences + org.json（零第三方依赖） ----------
private const val PREFS = "todos"
private const val KEY = "todo_list"

object TodoStore {
    fun load(context: Context): List<Todo> = runCatching {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            // 旧数据迁移：无 createdAt 字段时用 id（创建时的毫秒时间戳）兜底
            Todo(
                id = o.getLong("id"),
                text = o.getString("text"),
                done = o.getBoolean("done"),
                createdAt = o.optLong("createdAt", o.getLong("id")),
                doneAt = o.optLong("doneAt", 0L),
            )
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, todos: List<Todo>) {
        val arr = JSONArray()
        todos.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("text", t.text)
                put("done", t.done)
                put("createdAt", t.createdAt)
                put("doneAt", t.doneAt)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}

// ---------- UI ----------
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                TodoScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var todos by remember { mutableStateOf(TodoStore.load(context)) }
    var input by remember { mutableStateOf("") }

    fun mutate(newList: List<Todo>) {
        todos = newList
        TodoStore.save(context, newList)
    }

    // 状态分区：待办（按创建时间倒序） / 已完成（按完成时间倒序）
    val pending = todos.filter { !it.done }.sortedByDescending { it.createdAt }
    val finished = todos.filter { it.done }.sortedByDescending { it.doneAt }
    val doneCount = finished.size

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("极简待办", fontWeight = FontWeight.SemiBold) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // 输入行：输入框 + 添加按钮
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("要做什么？") },
                    singleLine = true,
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            val now = System.currentTimeMillis()
                            mutate(listOf(Todo(id = now, text = text, createdAt = now)) + todos)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank()
                ) {
                    Text("添加")
                }
            }

            // 两个状态分区
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                // ── 待办列表 ──
                item(key = "header_pending") {
                    SectionHeader(
                        title = "待办",
                        count = pending.size,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                }
                items(pending, key = { "p_${it.id}" }) { todo ->
                    TodoRow(
                        todo = todo,
                        onToggle = { checked ->
                            mutate(todos.map {
                                if (it.id == todo.id)
                                    it.copy(done = checked, doneAt = if (checked) System.currentTimeMillis() else 0L)
                                else it
                            })
                        },
                        onDelete = { mutate(todos.filter { it.id != todo.id }) },
                    )
                }

                // ── 完成列表 ──
                if (finished.isNotEmpty()) {
                    item(key = "header_done") {
                        SectionHeader(
                            title = "已完成",
                            count = doneCount,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(finished, key = { "d_${it.id}" }) { todo ->
                        TodoRow(
                            todo = todo,
                            onToggle = { checked ->
                                mutate(todos.map {
                                    if (it.id == todo.id)
                                        it.copy(done = checked, doneAt = if (checked) System.currentTimeMillis() else 0L)
                                    else it
                                })
                            },
                            onDelete = { mutate(todos.filter { it.id != todo.id }) },
                        )
                    }
                }
            }

            // 底部统计 + 一键清除已完成
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "共 ${todos.size} 项 · 未完成 ${pending.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (doneCount > 0) {
                        TextButton(onClick = { mutate(todos.filter { !it.done }) }) {
                            Text("清除已完成")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun TodoRow(
    todo: Todo,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = todo.done, onCheckedChange = onToggle)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = todo.text,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                color = if (todo.done) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // 时间行：创建时间；已完成时改显完成时间
            Text(
                text = if (todo.done) "完成于 ${formatTime(todo.doneAt)}"
                       else "创建于 ${formatTime(todo.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
        }
        TextButton(onClick = onDelete) {
            Text("删")
        }
    }
}
