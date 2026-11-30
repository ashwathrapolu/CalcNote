package com.danilkinkin.buckwheat.calculator

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Line(val expression: String, val result: String)
data class Block(val id: String = UUID.randomUUID().toString(), val note: String = "", val lines: List<Line> = emptyList(), val draft: String = "", val pinned: Boolean = false, val updated: Long = System.currentTimeMillis(), val editIndex: Int = -1, val afterEquals: Boolean = false) {
    val hasContent get() = note.isNotBlank() || lines.isNotEmpty() || draft.isNotBlank()
    val title get() = note.ifBlank { "Untitled calculation" }
    val result get() = lines.lastOrNull()?.result ?: ""
    fun asText() = buildString {
        appendLine(title)
        lines.forEach { appendLine("${it.expression} = ${it.result}") }
        if (draft.isNotBlank()) appendLine("Draft: $draft")
    }.trimEnd()
    fun json() = JSONObject().put("id", id).put("note", note).put("lines", JSONArray(lines.map { JSONObject().put("expression", it.expression).put("result", it.result) })).put("draft", draft).put("pinned", pinned).put("updated", updated).put("editIndex", editIndex).put("afterEquals", afterEquals)
    companion object {
        fun fromJson(j: JSONObject): Block {
            val tags = j.optJSONArray("tags") ?: JSONArray(); val lines = j.optJSONArray("lines") ?: JSONArray()
            return Block(j.getString("id"), migrateLegacyNote(j.optString("note"), List(tags.length()) { tags.optString(it) }), List(lines.length()) { val l = lines.getJSONObject(it); Line(l.getString("expression"), l.getString("result")) }, j.optString("draft"), j.optBoolean("pinned"), j.optLong("updated"), j.optInt("editIndex", -1), j.optBoolean("afterEquals"))
        }
    }
}
class Notebook(context: Context) {
    private val prefs = context.getSharedPreferences("notebook", Context.MODE_PRIVATE)
    var blocks by mutableStateOf(load())
        private set
    var activeId by mutableStateOf(prefs.getString("active", null) ?: "")
        private set
    var theme by mutableStateOf(prefs.getString("theme", "System") ?: "System")
        private set
    var dynamic by mutableStateOf(prefs.getBoolean("dynamic", true))
        private set
    val active get() = blocks.first { it.id == activeId }
    private var lastAnswer = prefs.getString("lastAnswer", null) ?: blocks.sortedByDescending { it.updated }.firstOrNull { it.result.isNotBlank() }?.result.orEmpty()
    init { if (blocks.none { it.id == activeId }) newBlock() }
    private fun load(): List<Block> = runCatching {
        val a = JSONArray(prefs.getString("blocks", "[]") ?: "[]")
        List(a.length()) { Block.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())
    private fun persist() { prefs.edit().putString("blocks", JSONArray(blocks.map { it.json() }).toString()).putString("active", activeId).putString("lastAnswer", lastAnswer).apply() }
    fun update(transform: (Block) -> Block) { val b = transform(active).copy(updated = System.currentTimeMillis()); blocks = blocks.map { if (it.id == b.id) b else it }; persist() }
    fun newBlock() { val b = Block(); blocks = blocks.filter { it.hasContent || it.pinned } + b; activeId = b.id; persist() }
    fun open(id: String) { if (blocks.any { it.id == id }) { activeId = id; blocks = blocks.filter { it.id == id || it.hasContent || it.pinned }; persist() } }
    fun delete(id: String) { blocks = blocks.filterNot { it.id == id }; if (activeId == id) newBlock() else persist() }
    fun pin(id: String) { blocks = blocks.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }; persist() }
    fun settings(mode: String = theme, wallpaper: Boolean = dynamic) { theme = mode; dynamic = wallpaper; prefs.edit().putString("theme", mode).putBoolean("dynamic", wallpaper).apply() }
    fun key(key: String): String? {
        val b = active
        if (key == "AC") {
            update { it.copy(draft = "", editIndex = -1, afterEquals = false) }
            return null
        }
        if (key == "=") {
            if (b.draft.isBlank()) return null
            val result = Calculator.preview(b.draft) ?: return "Check the expression (including brackets and division by zero)."
            val line = Line(b.draft, result)
            val lines = b.lines.toMutableList().apply { if (b.editIndex in indices) set(b.editIndex, line) else add(line) }
            lastAnswer = result
            update { it.copy(lines = lines, draft = "", editIndex = -1, afterEquals = true) }; return null
        }
        val operator = key in listOf("+", "−", "×", "÷", "%")
        val initial = if (b.afterEquals && (operator || key == "±")) b.result else b.draft
        if (key == "ANS" && lastAnswer.isBlank()) return "No previous answer yet."
        val next = when (key) {
            "⌫" -> initial.dropLast(1)
            "ANS" -> Calculator.insertAnswer(initial, lastAnswer)
            "±" -> if (initial.startsWith("−(" ) && initial.endsWith(")")) initial.drop(2).dropLast(1) else if (initial.isBlank()) "−" else "−($initial)"
            else -> initial + key
        }
        if (next.length <= 512) update { it.copy(draft = next, afterEquals = false) }
        return null
    }
    fun edit(index: Int) { update { it.copy(draft = it.lines[index].expression, editIndex = index, afterEquals = false) } }
    fun removeLine(index: Int) { update { b -> b.copy(lines = b.lines.filterIndexed { i, _ -> i != index }, editIndex = -1, draft = if (b.editIndex >= 0) "" else b.draft, afterEquals = false) } }
}
