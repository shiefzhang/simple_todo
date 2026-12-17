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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONArray
import org.json.JSONObject

// ---------- 数据模型 ----------
data class Todo(
    val id: Long,
    val text: String,
    val done: Boolean = false,
)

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
            Todo(o.getLong("id"), o.getString("text"), o.getBoolean("done"))
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, todos: List<Todo>) {
        val arr = JSONArray()
        todos.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("text", t.text)
                put("done", t.done)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("极简待办", fontWeight = FontWeight.SemiBold)
                }
            )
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
                            mutate(
                                listOf(Todo(System.currentTimeMillis(), text)) + todos
                            )
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank()
                ) {
                    Text("添加")
                }
            }

            val doneCount = todos.count { it.done }

            // 列表
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(todos, key = { it.id }) { todo ->
                    TodoRow(
                        todo = todo,
                        onToggle = { checked ->
                            mutate(todos.map { if (it.id == todo.id) it.copy(done = checked) else it })
                        },
                        onDelete = { mutate(todos.filter { it.id != todo.id }) },
                    )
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
                        "共 ${todos.size} 项 · 未完成 ${todos.size - doneCount}",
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
        Text(
            text = todo.text,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (todo.done) TextDecoration.LineThrough else null,
            color = if (todo.done) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.onSurface
        )
        TextButton(onClick = onDelete) {
            Text("删")
        }
    }
}
