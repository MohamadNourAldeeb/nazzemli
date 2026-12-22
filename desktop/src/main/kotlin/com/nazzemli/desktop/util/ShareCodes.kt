package com.nazzemli.desktop.util

import com.nazzemli.desktop.data.*
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The phone's share formats.
 * Task:   "NZT1:" + base64url(deflate(JSON{v,from,title,notes,type,priority,deadlineAt,recurrence,project,steps,assignee,images}))
 * Person: "NZP1:" + base64url(JSON{name,phone,role,team})
 * Parsing is lenient: unknown fields are ignored and steps may be strings or {text,done} objects.
 */
object ShareCodes {
    sealed interface Result { data class Task(val itemId: String, val from: String?) : Result; data class Person(val name: String) : Result }

    fun looksLikeCode(text: String) = text.trim().let { it.startsWith("NZT1:") || it.startsWith("NZP1:") }

    fun import(repo: Repo, text: String): Result? = runCatching {
        val t = text.trim()
        when {
            t.startsWith("NZT1:") -> importTask(repo, Json.parseToJsonElement(String(inflate(b64(t.removePrefix("NZT1:"))))).jsonObject)
            t.startsWith("NZP1:") -> {
                val o = Json.parseToJsonElement(String(b64(t.removePrefix("NZP1:")))).jsonObject
                val name = o.str("name") ?: return null
                val existing = repo.people().firstOrNull { it.name == name }
                if (existing != null) repo.updatePerson(existing.copy(phone = o.str("phone") ?: existing.phone, role = o.str("role") ?: existing.role, team = o.str("team") ?: existing.team))
                else repo.addPerson(name, o.str("role"), o.str("phone"), team = o.str("team"))
                Result.Person(name)
            }
            else -> null
        }
    }.getOrNull()

    fun importTask(repo: Repo, o: JsonObject, images: List<java.io.File> = emptyList()): Result.Task? {
        val title = o.str("title") ?: return null
        val projectId = o.str("project")?.let { n -> (repo.projects().firstOrNull { it.name == n } ?: repo.addProject(n)).id }
        val assigneeId = o.str("assignee")?.let { n -> repo.people().firstOrNull { it.name == n }?.id }
        val type = o.str("type")?.let { runCatching { ItemType.valueOf(it) }.getOrNull() } ?: ItemType.TASK
        val id = repo.capture(title, forcedType = type, deadline = o["deadlineAt"]?.jsonPrimitive?.longOrNull, projectId = projectId, assigneeId = assigneeId,
            source = o.str("from")?.let { "Shared by $it" } ?: "share")
        repo.item(id)?.let { it0 ->
            repo.update(it0.copy(title = title, notes = o.str("notes") ?: "", priority = o.str("priority")?.let { runCatching { Priority.valueOf(it) }.getOrNull() } ?: Priority.NORMAL,
                recurrence = o.str("recurrence")))
        }
        (o["steps"] as? JsonArray)?.forEach { st ->
            val text = (st as? JsonPrimitive)?.contentOrNull ?: (st as? JsonObject)?.str("text")
            if (!text.isNullOrBlank()) repo.addStep(id, text)
        }
        images.forEach { repo.addAttachment(id, it) }
        return Result.Task(id, o.str("from"))
    }

    fun encodeTask(repo: Repo, item: Item, from: String): String {
        val o = buildJsonObject {
            put("v", 1); put("from", from); put("title", item.title); put("notes", item.notes); put("type", item.type.name); put("priority", item.priority.name)
            item.deadlineAt?.let { put("deadlineAt", it) }; item.recurrence?.let { put("recurrence", it) }
            item.projectId?.let { repo.db.project(it)?.name }?.let { put("project", it) }
            item.assigneeId?.let { repo.db.person(it)?.name }?.let { put("assignee", it) }
            putJsonArray("steps") { repo.steps(item.id).forEach { add(it.text) } }
            putJsonArray("images") {}
        }
        return "NZT1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(deflate(o.toString().toByteArray()))
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    private fun b64(s: String) = Base64.getUrlDecoder().decode(s.trim().trimEnd('='))
    private fun deflate(b: ByteArray): ByteArray { val d = Deflater(9); d.setInput(b); d.finish(); val o = ByteArrayOutputStream(); val buf = ByteArray(4096); while (!d.finished()) o.write(buf, 0, d.deflate(buf)); return o.toByteArray() }
    private fun inflate(b: ByteArray): ByteArray {
        for (raw in listOf(false, true)) runCatching {
            val i = Inflater(raw); i.setInput(b); val o = ByteArrayOutputStream(); val buf = ByteArray(4096)
            while (!i.finished()) { val n = i.inflate(buf); if (n == 0 && (i.needsInput() || i.needsDictionary())) break; o.write(buf, 0, n) }
            if (i.finished()) return o.toByteArray()
        }
        error("bad deflate data")
    }
}
