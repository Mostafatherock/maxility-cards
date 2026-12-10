package com.maxility.cards.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * Colours a user can give a label or a stage. Stored as an ARGB value; 0 means "no colour" (the default chip).
 */
object LabelColours {
    val palette: List<Int> = listOf(
        0,            // no colour
        0xFFE53935.toInt(), // red
        0xFFFB8C00.toInt(), // orange
        0xFFFDD835.toInt(), // yellow
        0xFF43A047.toInt(), // green
        0xFF00897B.toInt(), // teal
        0xFF1E88E5.toInt(), // blue
        0xFF8E24AA.toInt(), // purple
        0xFFD81B60.toInt(), // pink
        0xFF6D4C41.toInt(), // brown
        0xFF546E7A.toInt(), // grey
    )
}

/** A tag the user can put on cards. [colour] 0 = no colour. */
data class LabelTag(val name: String, val colour: Int = 0)

/**
 * A stage (lead status). The built-in stages use the [LeadStage] names as [id] and an empty [name]
 * (their text comes from the app's translations). Stages the user adds get their own id.
 */
data class LabelStage(val id: String, val name: String = "", val colour: Int = 0)

/**
 * The user's labels (tags) and stages, with colours. Kept on the phone (SharedPreferences, as JSON).
 * Cards store the tag text and the stage id, so renaming or deleting an entry here does not
 * change cards that already use it, except that a renamed stage shows its new name everywhere.
 */
class LabelStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("labels", Context.MODE_PRIVATE)

    var tags by mutableStateOf(readTags())
        private set
    var stages by mutableStateOf(readStages())
        private set

    /** Cold, warm and hot: what the owner starts with (renamed, recoloured or removed like any tag). */
    private fun defaultTags(): List<LabelTag> = listOf(
        LabelTag("Cold", 0xFF1E88E5.toInt()),
        LabelTag("Warm", 0xFFFB8C00.toInt()),
        LabelTag("Hot", 0xFFE53935.toInt()),
    )

    private fun readTags(): List<LabelTag> = runCatching {
        val raw = prefs.getString("tags", null) ?: return@runCatching defaultTags()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { LabelTag(it.getString("n"), it.optInt("c", 0)) } }
    }.getOrDefault(defaultTags())

    private fun readStages(): List<LabelStage> = runCatching {
        val raw = prefs.getString("stages", null) ?: return@runCatching defaultStages()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            arr.getJSONObject(i).let { LabelStage(it.getString("id"), it.optString("n", ""), it.optInt("c", 0)) }
        }
    }.getOrDefault(defaultStages())

    private fun defaultStages(): List<LabelStage> = LeadStage.entries.map { LabelStage(it.name) }

    private fun saveTags(list: List<LabelTag>) {
        tags = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("n", it.name).put("c", it.colour)) }
        prefs.edit().putString("tags", arr.toString()).apply()
    }

    private fun saveStages(list: List<LabelStage>) {
        stages = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("n", it.name).put("c", it.colour)) }
        prefs.edit().putString("stages", arr.toString()).apply()
    }

    /** Text shown for a stage: the user's name, or the built-in translation. */
    fun stageName(id: String): String {
        val s = stages.firstOrNull { it.id == id }
        if (s != null && s.name.isNotBlank()) return s.name
        val builtIn = LeadStage.of(id) ?: return id
        return context.getString(stageLabelRes(builtIn))
    }

    fun stageColour(id: String): Int = stages.firstOrNull { it.id == id }?.colour ?: 0

    fun tagColour(name: String): Int = tags.firstOrNull { it.name.equals(name, ignoreCase = true) }?.colour ?: 0

    fun addTag(name: String): Boolean {
        val t = name.trim().trim(',', ';')
        if (t.isEmpty() || tags.any { it.name.equals(t, ignoreCase = true) }) return false
        saveTags(tags + LabelTag(t))
        return true
    }

    fun renameTag(old: String, new: String) {
        val t = new.trim().trim(',', ';')
        if (t.isEmpty() || tags.any { it.name.equals(t, true) && !it.name.equals(old, true) }) return
        saveTags(tags.map { if (it.name == old) it.copy(name = t) else it })
    }

    fun setTagColour(name: String, colour: Int) = saveTags(tags.map { if (it.name == name) it.copy(colour = colour) else it })

    fun removeTag(name: String) = saveTags(tags.filter { it.name != name })

    /** Adds a stage with a new id; returns its id, or null when the name is empty or already used. */
    fun addStage(name: String): String? {
        val n = name.trim()
        if (n.isEmpty() || stages.any { stageName(it.id).equals(n, ignoreCase = true) }) return null
        val id = "s" + System.currentTimeMillis().toString(36)
        saveStages(stages + LabelStage(id, n))
        return id
    }

    fun renameStage(id: String, name: String) {
        val n = name.trim()
        if (n.isEmpty() || stages.any { it.id != id && stageName(it.id).equals(n, ignoreCase = true) }) return
        saveStages(stages.map { if (it.id == id) it.copy(name = n) else it })
    }

    fun setStageColour(id: String, colour: Int) = saveStages(stages.map { if (it.id == id) it.copy(colour = colour) else it })

    /** Built-in stages can be hidden from the list but not deleted; their cards keep the stage. */
    fun removeStage(id: String) = saveStages(stages.filter { it.id != id })

    fun resetStages() = saveStages(defaultStages())

    companion object {
        fun stageLabelRes(stage: LeadStage): Int = when (stage) {
            LeadStage.Lead -> com.maxility.cards.R.string.stage_lead
            LeadStage.Prospect -> com.maxility.cards.R.string.stage_prospect
            LeadStage.Customer -> com.maxility.cards.R.string.stage_customer
            LeadStage.Partner -> com.maxility.cards.R.string.stage_partner
            LeadStage.Inactive -> com.maxility.cards.R.string.stage_inactive
        }
    }
}
