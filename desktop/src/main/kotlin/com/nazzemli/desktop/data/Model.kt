package com.nazzemli.desktop.data

import kotlinx.serialization.Serializable
import java.util.UUID

/** Every row carries a random id, the time it last changed, and a deleted flag,
 *  so two devices can merge their changes without clashing ids. */

enum class ItemType { IDEA, TASK, BUG, FOLLOW_UP }
enum class ItemStatus { NEW, IN_PROGRESS, DONE, CANCELLED }
enum class Priority { NORMAL, HIGH, URGENT }
enum class ReminderKind { BEFORE_DEADLINE, AT_TIME, OVERDUE }
enum class AttachmentKind { IMAGE, VIDEO, AUDIO }

fun newId(): String = UUID.randomUUID().toString()
fun now(): Long = System.currentTimeMillis()

@Serializable
data class Project(
    val id: String = newId(),
    val name: String,
    val color: Long,
    val isArchived: Boolean = false,
    val createdAt: Long = now(),
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

@Serializable
data class Person(
    val id: String = newId(),
    val name: String,
    val role: String? = null,
    val phone: String? = null,
    val color: Long,
    val isActive: Boolean = true,
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
    /** Free-text team name for grouping in the person picker; null = no team. */
    val team: String? = null,
)

@Serializable
data class Item(
    val id: String = newId(),
    val title: String,
    val notes: String = "",
    val type: ItemType = ItemType.TASK,
    val status: ItemStatus = ItemStatus.NEW,
    val priority: Priority = Priority.NORMAL,
    val projectId: String? = null,
    val assigneeId: String? = null,
    val deadlineAt: Long? = null,
    val source: String = "quick",
    val createdAt: Long = now(),
    val updatedAt: Long = now(),
    val completedAt: Long? = null,
    val deleted: Boolean = false,
    /** null, "DAILY", "WEEKLY:SU,MO,...", "MONTHLY:<day>", "YEARLY:<MM-DD>" */
    val recurrence: String? = null,
) {
    val isOpen: Boolean get() = status == ItemStatus.NEW || status == ItemStatus.IN_PROGRESS
}

@Serializable
data class Reminder(
    val id: String = newId(),
    val itemId: String,
    val kind: ReminderKind,
    val offsetMinutes: Int? = null,
    val remindAt: Long,
    val isFired: Boolean = false,
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

@Serializable
data class Attachment(
    val id: String = newId(),
    val itemId: String,
    val kind: AttachmentKind,
    /** file name inside the app's attachments folder */
    val fileName: String,
    val annotatedName: String? = null,
    val sha256: String = "",
    val createdAt: Long = now(),
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
) {
    val displayName: String get() = annotatedName ?: fileName
}

@Serializable
data class Activity(
    val id: String = newId(),
    val itemId: String,
    val text: String,
    val at: Long = now(),
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

@Serializable
data class Step(
    val id: String = newId(),
    val itemId: String,
    val text: String,
    val done: Boolean = false,
    val position: Int = 0,
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

/** [blockerId] must be done before [blockedId] can start ("بانتظار غيرها"). */
@Serializable
data class ItemLink(
    val id: String = newId(),
    val blockerId: String,
    val blockedId: String,
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

data class ItemFull(val item: Item, val project: Project?, val person: Person?)

/** All the rows that changed since a point in time: what one device sends the other. */
@Serializable
data class ChangeSet(
    val projects: List<Project> = emptyList(),
    val people: List<Person> = emptyList(),
    val items: List<Item> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val activity: List<Activity> = emptyList(),
    val steps: List<Step> = emptyList(),
    val links: List<ItemLink> = emptyList(),
) {
    val size: Int get() = projects.size + people.size + items.size + reminders.size + attachments.size + activity.size + steps.size + links.size
}

val PALETTE = listOf(
    0xFFB49CF5, 0xFF8FB3F7, 0xFF74D4C4, 0xFFD9B26A, 0xFFF2937A, 0xFFE59ACB, 0xFF9AD27A, 0xFFF0C674,
)
