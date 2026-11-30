package com.danilkinkin.buckwheat.calculator

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Line(val expression: String, val result: String)
data class Block(val id: String = UUID.randomUUID().toString(), val note: String = "", val lines: List<Line> = emptyList(), val draft: String = "", val pinned: Boolean = false, val updated: Long = System.currentTimeMillis(), val editIndex: Int = -1, val afterEquals: Boolean = false, val completedAnswer: String = "") {
    val expression get() = if (afterEquals) completedAnswer.ifBlank { result }.replace('-', '−') else draft.replace('-', '−')
    val hasContent get() = note.isNotBlank() || lines.isNotEmpty() || draft.isNotBlank()
    val title get() = note.ifBlank { "Untitled calculation" }
    val result get() = lines.lastOrNull()?.result ?: ""
    fun asText() = buildString {
        appendLine(title)
        lines.forEach { appendLine("${it.expression} = ${it.result}") }
        if (draft.isNotBlank()) appendLine("Draft: $draft")
    }.trimEnd()
    fun json() = JSONObject().put("id", id).put("note", note).put("lines", JSONArray(lines.map { JSONObject().put("expression", it.expression).put("result", it.result) })).put("draft", draft).put("pinned", pinned).put("updated", updated).put("editIndex", editIndex).put("afterEquals", afterEquals).put("completedAnswer", completedAnswer)
    companion object {
        fun fromJson(j: JSONObject): Block {
            val tags = j.optJSONArray("tags") ?: JSONArray(); val lines = j.optJSONArray("lines") ?: JSONArray()
            return Block(j.getString("id"), migrateLegacyNote(j.optString("note"), List(tags.length()) { tags.optString(it) }), List(lines.length()) { val l = lines.getJSONObject(it); Line(l.getString("expression"), l.getString("result")) }, j.optString("draft"), j.optBoolean("pinned"), j.optLong("updated"), j.optInt("editIndex", -1), j.optBoolean("afterEquals"), j.optString("completedAnswer"))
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
    private val clearTap = ImmediateClearTap<Block>()
    private var lastAnswer = prefs.getString("lastAnswer", null) ?: blocks.sortedByDescending { it.updated }.firstOrNull { it.result.isNotBlank() }?.result.orEmpty()
    var selection by mutableStateOf(0 to 0)
        private set
    init { if (blocks.none { it.id == activeId }) newBlock() else resetSelection() }
    private fun resetSelection() { val n = active.expression.length; selection = n to n }
    val input get() = ExpressionInput(active.expression, selection.first, selection.second)
    fun changeExpression(raw: String, start: Int, end: Int) {
        val next = ExpressionInput.fromText(raw, start, end) ?: return
        if (next.text != active.expression) applyInput(next)
        else if (selection != (next.start to next.end)) { cancelClearSequence(); selection = next.start to next.end }
    }
    private fun applyInput(next: ExpressionInput) {
        update { it.copy(draft = next.text, afterEquals = false, completedAnswer = "") }
        selection = next.start to next.end
    }
    fun recall(answer: String) {
        val initial = if (active.afterEquals && input.low == input.high && input.high == input.text.length) ExpressionInput("") else input
        applyInput(initial.recall(answer))
    }
    private fun load(): List<Block> = runCatching {
        val a = JSONArray(prefs.getString("blocks", "[]") ?: "[]")
        List(a.length()) { Block.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())
    private fun persist() { prefs.edit().putString("blocks", JSONArray(blocks.map { it.json() }).toString()).putString("active", activeId).putString("lastAnswer", lastAnswer).apply() }
    fun cancelClearSequence() { clearTap.reset() }
    private fun updateInternal(transform: (Block) -> Block) { val b = transform(active).copy(updated = System.currentTimeMillis()); blocks = blocks.map { if (it.id == b.id) b else it }; persist() }
    fun update(transform: (Block) -> Block) { cancelClearSequence(); updateInternal(transform) }
    private fun clearExpression() {
        if (active.draft.isNotEmpty() || active.editIndex != -1 || active.afterEquals || active.completedAnswer.isNotEmpty()) {
            updateInternal { it.copy(draft = "", editIndex = -1, afterEquals = false, completedAnswer = "") }
        }
        resetSelection()
    }
    fun tapClear(now: Long, timeout: Long) {
        val prior = clearTap.tap(now, timeout, active)
        if (prior != null && prior.id == activeId) {
            // Undo just the first tap's clear before creating a block, retaining its draft.
            blocks = blocks.map { if (it.id == prior.id) it.copy(draft = prior.draft, editIndex = prior.editIndex, afterEquals = prior.afterEquals, completedAnswer = prior.completedAnswer) else it }
            newBlock()
        } else clearExpression()
    }
    fun newBlock() { cancelClearSequence(); val b = Block(); blocks = blocks.filter { it.hasContent || it.pinned } + b; activeId = b.id; resetSelection(); persist() }
    fun open(id: String) { cancelClearSequence(); if (blocks.any { it.id == id }) { activeId = id; blocks = blocks.filter { it.id == id || it.hasContent || it.pinned }; resetSelection(); persist() } }
    fun delete(id: String) { cancelClearSequence(); blocks = blocks.filterNot { it.id == id }; if (activeId == id) newBlock() else persist() }
    fun pin(id: String) { blocks = blocks.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }; persist() }
    fun settings(mode: String = theme, wallpaper: Boolean = dynamic) { theme = mode; dynamic = wallpaper; prefs.edit().putString("theme", mode).putBoolean("dynamic", wallpaper).apply() }
    fun key(key: String): String? {
        cancelClearSequence()
        val b = active
        if (key == "AC") {
            clearExpression(); return null
        }
        if (key == "=") {
            if (b.afterEquals || b.draft.isBlank()) return null
            val result = Calculator.preview(b.draft) ?: return "Check the expression."
            val line = Line(b.draft, result)
            val lines = b.lines.toMutableList().apply { if (b.editIndex in indices) set(b.editIndex, line) else add(line) }
            lastAnswer = result
            update { it.copy(lines = lines, draft = "", editIndex = -1, afterEquals = true, completedAnswer = result) }
            resetSelection(); return null
        }
        if (key == "ANS") {
            if (lastAnswer.isBlank()) return "No previous answer yet."
            recall(lastAnswer); return null
        }
        val initial = if (b.afterEquals && input.low == input.high && input.high == input.text.length && key !in listOf("+", "−", "×", "÷", "%", "⌫")) ExpressionInput("") else input
        applyInput(initial.key(key)); return null
    }
    fun edit(index: Int) { update { it.copy(draft = it.lines[index].expression, editIndex = index, afterEquals = false, completedAnswer = "") }; resetSelection() }
    fun removeLine(index: Int) { update { b -> b.copy(lines = b.lines.filterIndexed { i, _ -> i != index }, editIndex = -1, draft = if (b.editIndex >= 0) "" else b.draft, afterEquals = false, completedAnswer = "") }; resetSelection() }
}
