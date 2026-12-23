package com.boycovd.quickworkout.data.repository

import android.content.Context
import android.net.Uri
import com.boycovd.quickworkout.core.domain.repository.BackupRepository
import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.domain.repository.WeightRepository
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.BackupEntry
import com.boycovd.quickworkout.core.model.BackupGoal
import com.boycovd.quickworkout.core.model.BackupItem
import com.boycovd.quickworkout.core.model.BackupRestoreResult
import com.boycovd.quickworkout.core.model.DisplayFlags
import com.boycovd.quickworkout.core.model.DisplayMode
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerKind
import com.boycovd.quickworkout.core.model.TrackerSnapshot
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import com.boycovd.quickworkout.core.model.formatWeightKg
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class BackupRepositoryImpl(
    private val context: Context,
    private val repository: TrackerRepository,
    private val settingsRepository: SettingsRepository,
    private val weightRepository: WeightRepository,
) : BackupRepository {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        .withZone(ZoneId.systemDefault())

    override suspend fun exportCsv(uri: Uri): Result<Unit> = runCatching {
        val rows = repository.observeExportRows().first()
        writeText(uri) { output ->
            output.writer(Charsets.UTF_8).use { writer ->
                writer.write("exercise;amount;datetime;day;equipment;weightKg\n")
                rows.forEach { row ->
                    val time = formatter.format(Instant.ofEpochMilli(row.performedAt))
                    val equipment = if (row.equipment == Equipment.NONE) "" else row.equipment.title
                    val weight = row.weightKg?.takeIf { row.equipment != Equipment.NONE }
                        ?.let(::formatWeightKg)
                        .orEmpty()
                    writer.write(
                        listOf(
                            row.itemName,
                            row.amount.toString(),
                            time,
                            row.epochDay.toString(),
                            equipment,
                            weight,
                        ).joinToString(";") { escape(it) } + "\n",
                    )
                }
            }
        }
    }

    override suspend fun exportBackup(uri: Uri): Result<Unit> = runCatching {
        val snapshot = repository.snapshot()
        val settings = settingsRepository.observe().first()
        val weights = weightRepository.all()
        val root = JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("settings", settingsJson(settings))
            put("items", jsonArray(snapshot.items.map(::itemJson)))
            put("goals", jsonArray(snapshot.goals.map(::goalJson)))
            put("entries", jsonArray(snapshot.entries.map(::entryJson)))
            put("weights", jsonArray(weights.map(::weightJson)))
            put("workoutPlan", jsonArray(snapshot.plan.map(::planJson)))
        }
        writeText(uri) { it.writer(Charsets.UTF_8).use { writer -> writer.write(root.toString(2)) } }
    }

    override suspend fun importBackup(uri: Uri): Result<BackupRestoreResult> = runCatching {
        val text = context.contentResolver.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Не удалось открыть файл бэкапа")
        val root = JSONObject(text)
        if (root.optString("format") != FORMAT) error("Это не бэкап QuickWorkout")
        val version = root.optInt("version", -1)
        if (version > VERSION) error("Файл бэкапа новее версии приложения")
        if (version < 1) error("Неизвестная версия бэкапа")

        val settings = parseSettings(root.optJSONObject("settings"))
        val items = parseItems(root.optJSONArray("items"))
        val itemIds = items.map { it.id }.toSet()
        val goals = parseGoals(root.optJSONArray("goals"), itemIds)
        val entries = parseEntries(root.optJSONArray("entries"), itemIds)
        val weights = parseWeights(root.optJSONArray("weights"))
        val plan = parsePlan(root.optJSONArray("workoutPlan"), itemIds)

        repository.restore(TrackerSnapshot(items, goals, entries, plan))
        weightRepository.replaceAll(weights)
        settingsRepository.replace(settings)
        BackupRestoreResult(items.size, goals.size, entries.size, plan.size)
    }

    private fun writeText(uri: Uri, block: (java.io.OutputStream) -> Unit) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Не удалось открыть файл для записи")
        stream.use(block)
    }

    private fun escape(value: String): String =
        if (value.any { it == ';' || it == '"' || it == '\n' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private fun jsonArray(values: List<JSONObject>): JSONArray = JSONArray().apply {
        values.forEach { put(it) }
    }

    private fun putNullableLong(json: JSONObject, key: String, value: Long?) {
        if (value == null) json.put(key, JSONObject.NULL) else json.put(key, value)
    }

    private fun putNullableInt(json: JSONObject, key: String, value: Int?) {
        if (value == null) json.put(key, JSONObject.NULL) else json.put(key, value)
    }

    private fun nullableLong(json: JSONObject, key: String): Long? =
        if (!json.has(key) || json.isNull(key)) null else json.optLong(key)

    private fun nullableInt(json: JSONObject, key: String): Int? =
        if (!json.has(key) || json.isNull(key)) null else json.optInt(key)

    private fun putNullableDouble(json: JSONObject, key: String, value: Double?) {
        if (value == null) json.put(key, JSONObject.NULL) else json.put(key, value)
    }

    private fun nullableDouble(json: JSONObject, key: String): Double? {
        if (!json.has(key) || json.isNull(key)) return null
        val value = json.optDouble(key, Double.NaN)
        return value.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun equipment(raw: String?): Equipment =
        runCatching { Equipment.valueOf(raw.orEmpty()) }.getOrDefault(Equipment.NONE)

    private fun weightFor(equipment: Equipment, weightKg: Double?): Double? =
        weightKg?.takeIf { equipment != Equipment.NONE && it.isFinite() && it > 0.0 }

    private fun settingsJson(settings: AppSettings): JSONObject = JSONObject().apply {
        put("displayMode", settings.displayMode.name)
        put("displayFlags", flagsJson(settings.displayFlags))
        settings.customFlags?.let { put("customFlags", flagsJson(it)) }
        putNullableLong(this, "focusItemId", settings.focusItemId)
        put("fullVoiceMode", settings.fullVoiceMode)
        put("handsFreeVoice", settings.handsFreeVoice)
        put("voiceTrigger", settings.voiceTrigger)
        put("voiceCommand", settings.voiceCommand)
        put("glassDesign", settings.glassDesign)
        put("animations", settings.animationsEnabled)
        put("haptics", settings.hapticsEnabled)
        put("infoMessages", settings.infoMessagesEnabled)
        put("darkTheme", settings.darkTheme)
        put("workoutModeEnabled", settings.workoutModeEnabled)
        put("workoutRestSeconds", settings.workoutRestSeconds)
        put("workoutVoiceEnabled", settings.workoutVoiceEnabled)
        put("workoutSoundEnabled", settings.workoutSoundEnabled)
        put("workoutVibrationEnabled", settings.workoutVibrationEnabled)
    }

    private fun flagsJson(flags: DisplayFlags): JSONObject = JSONObject().apply {
        put("showWeightTab", flags.showWeightTab)
        put("allowStatsEditing", flags.allowStatsEditing)
        put("showSummary", flags.showSummary)
        put("showGoals", flags.showGoals)
        put("showProgress", flags.showProgress)
        put("showPlan", flags.showPlan)
        put("showStreak", flags.showStreak)
        put("showStats", flags.showStatsTab)
        put("compactCards", flags.compactCards)
        put("valueOnly", flags.valueOnly)
    }

    private fun itemJson(item: BackupItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("name", item.name)
        put("kind", item.kind.name)
        put("measurement", item.measurement.name)
        put("unitLabel", item.unitLabel)
        putNullableInt(this, "quickAddAmount", item.quickAddAmount)
        put("archived", item.archived)
        put("sortOrder", item.sortOrder)
        putNullableLong(this, "accentColor", item.accentColor)
        put("createdAt", item.createdAt)
        put("equipment", item.equipment.name)
        putNullableDouble(this, "defaultWeightKg", item.defaultWeightKg)
    }

    private fun goalJson(goal: BackupGoal): JSONObject = JSONObject().apply {
        put("itemId", goal.itemId)
        put("year", goal.year)
        put("period", goal.period.name)
        put("target", goal.target)
    }

    private fun entryJson(entry: BackupEntry): JSONObject = JSONObject().apply {
        put("id", entry.id)
        put("itemId", entry.itemId)
        put("amount", entry.amount)
        put("performedAt", entry.performedAt)
        put("epochDay", entry.epochDay)
        put("equipment", entry.equipment.name)
        putNullableDouble(this, "weightKg", entry.weightKg)
    }

    private fun weightJson(weight: WeightEntry): JSONObject = JSONObject().apply {
        put("id", weight.id)
        put("epochDay", weight.epochDay)
        put("weightKg", weight.weightKg)
        put("recordedAt", weight.recordedAt)
    }

    private fun planJson(plan: WorkoutPlanItem): JSONObject = JSONObject().apply {
        put("id", plan.id)
        put("itemId", plan.itemId)
        put("sets", plan.sets)
        put("target", plan.target)
        put("sortOrder", plan.sortOrder)
    }

    private fun parseSettings(json: JSONObject?): AppSettings {
        if (json == null) return AppSettings()
        val mode = runCatching { DisplayMode.valueOf(json.optString("displayMode")) }
            .getOrDefault(DisplayMode.FULL)
        return AppSettings(
            displayMode = mode,
            displayFlags = parseFlags(json.optJSONObject("displayFlags")) ?: DisplayFlags.FULL,
            customFlags = parseFlags(json.optJSONObject("customFlags")),
            focusItemId = nullableLong(json, "focusItemId"),
            fullVoiceMode = json.optBoolean("fullVoiceMode", false),
            handsFreeVoice = json.optBoolean("handsFreeVoice", false),
            voiceTrigger = json.optString("voiceTrigger", "запиши"),
            voiceCommand = json.optString("voiceCommand", "записать"),
            glassDesign = json.optBoolean("glassDesign", false),
            animationsEnabled = json.optBoolean("animations", true),
            hapticsEnabled = json.optBoolean("haptics", true),
            infoMessagesEnabled = json.optBoolean("infoMessages", false),
            darkTheme = json.optBoolean("darkTheme", true),
            workoutModeEnabled = json.optBoolean("workoutModeEnabled", false),
            workoutRestSeconds = json.optInt("workoutRestSeconds", 60).coerceIn(5, 600),
            workoutVoiceEnabled = json.optBoolean("workoutVoiceEnabled", true),
            workoutSoundEnabled = json.optBoolean("workoutSoundEnabled", true),
            workoutVibrationEnabled = json.optBoolean("workoutVibrationEnabled", true),
        )
    }

    private fun parseFlags(json: JSONObject?): DisplayFlags? {
        if (json == null) return null
        return DisplayFlags(
            showWeightTab = json.optBoolean("showWeightTab", false),
            allowStatsEditing = json.optBoolean("allowStatsEditing", false),
            showSummary = json.optBoolean("showSummary", true),
            showGoals = json.optBoolean("showGoals", true),
            showProgress = json.optBoolean("showProgress", true),
            showPlan = json.optBoolean("showPlan", true),
            showStreak = json.optBoolean("showStreak", true),
            showStatsTab = json.optBoolean("showStats", true),
            compactCards = json.optBoolean("compactCards", false),
            valueOnly = json.optBoolean("valueOnly", false),
        )
    }

    private fun parseItems(array: JSONArray?): List<BackupItem> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val id = json.optLong("id", -1L)
            val name = json.optString("name").trim()
            if (id < 0 || name.isBlank()) return@mapNotNull null
            val measurement = runCatching { MeasurementType.valueOf(json.optString("measurement")) }
                .getOrDefault(MeasurementType.COUNT)
            val unit = json.optString("unitLabel").takeIf { it.isNotBlank() }
                ?: measurement.defaultUnit
            val equipment = equipment(json.optString("equipment"))
            BackupItem(
                id = id,
                name = name,
                kind = runCatching { TrackerKind.valueOf(json.optString("kind")) }
                    .getOrDefault(TrackerKind.EXERCISE),
                measurement = measurement,
                unitLabel = unit,
                quickAddAmount = nullableInt(json, "quickAddAmount")?.takeIf { it > 0 },
                archived = json.optBoolean("archived", false),
                sortOrder = json.optInt("sortOrder", 0),
                accentColor = nullableLong(json, "accentColor"),
                createdAt = json.optLong("createdAt", 0L),
                equipment = equipment,
                defaultWeightKg = weightFor(equipment, nullableDouble(json, "defaultWeightKg")),
            )
        }
    }

    private fun parseGoals(array: JSONArray?, itemIds: Set<Long>): List<BackupGoal> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val itemId = json.optLong("itemId", -1L)
            val year = json.optInt("year", -1)
            if (itemId !in itemIds || year <= 0) return@mapNotNull null
            BackupGoal(
                itemId = itemId,
                year = year,
                period = runCatching { GoalPeriod.valueOf(json.optString("period")) }
                    .getOrDefault(GoalPeriod.NONE),
                target = json.optInt("target", 0),
            )
        }
    }

    private fun parseEntries(array: JSONArray?, itemIds: Set<Long>): List<BackupEntry> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val id = json.optLong("id", -1L)
            val itemId = json.optLong("itemId", -1L)
            val performedAt = json.optLong("performedAt", -1L)
            val epochDay = json.optInt("epochDay", Int.MIN_VALUE)
            if (id < 0 || itemId !in itemIds || performedAt < 0 || epochDay == Int.MIN_VALUE) {
                return@mapNotNull null
            }
            val equipment = equipment(json.optString("equipment"))
            BackupEntry(
                id = id,
                itemId = itemId,
                amount = json.optInt("amount", 0),
                performedAt = performedAt,
                epochDay = epochDay,
                equipment = equipment,
                weightKg = weightFor(equipment, nullableDouble(json, "weightKg")),
            )
        }
    }

    private fun parsePlan(array: JSONArray?, itemIds: Set<Long>): List<WorkoutPlanItem> {
        if (array == null) return emptyList()
        val seenItems = mutableSetOf<Long>()
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val id = json.optLong("id", -1L)
            val itemId = json.optLong("itemId", -1L)
            val sets = json.optInt("sets", 0)
            val target = json.optInt("target", 0)
            if (id < 0 || itemId !in itemIds || sets <= 0 || target <= 0) return@mapNotNull null
            if (!seenItems.add(itemId)) return@mapNotNull null
            WorkoutPlanItem(
                id = id,
                itemId = itemId,
                sets = sets,
                target = target,
                sortOrder = json.optInt("sortOrder", index),
            )
        }.sortedWith(compareBy<WorkoutPlanItem> { it.sortOrder }.thenBy { it.id })
    }

    private fun parseWeights(array: JSONArray?): List<WeightEntry> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val id = json.optLong("id", -1L)
            val epochDay = json.optInt("epochDay", Int.MIN_VALUE)
            val kg = json.optDouble("weightKg", Double.NaN)
            if (id < 0 || epochDay == Int.MIN_VALUE || kg.isNaN() || kg <= 0.0) {
                return@mapNotNull null
            }
            WeightEntry(
                id = id,
                epochDay = epochDay,
                weightKg = kg,
                recordedAt = json.optLong("recordedAt", 0L),
            )
        }
    }

    private companion object {
        const val FORMAT = "quickworkout-backup"
        const val VERSION = 2
    }
}
