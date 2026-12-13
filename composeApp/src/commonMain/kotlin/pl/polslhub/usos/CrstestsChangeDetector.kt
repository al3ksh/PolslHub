package pl.polslhub.usos

import pl.polslhub.model.UsosTestNode

/** One user-visible change in the crstests data (new or changed points, plus/minus or grade). */
data class CrstestsChange(
    val nodeId: String,
    val courseName: String,
    /** Text after the course name, e.g. "Kolokwium 1: 18/20 pkt", "nowy plus", "nowa ocena: 4,5". */
    val text: String,
) {
    val line: String get() = "$courseName — $text"
}

data class CrstestsNotificationText(val title: String, val body: String)

/**
 * Pure helpers for the cheap crstests change detection (no I/O, unit tested):
 * - [changedRootIds] compares fresh `user_points` / `user_grades` answers with stored nodes,
 * - [diff] compares the stored nodes before and after a refresh,
 * - [buildNotification] turns the changes into one grouped notification.
 */
object CrstestsChangeDetector {
    const val MAX_LINES_IN_BODY = 3

    private fun isValueNode(node: UsosTestNode): Boolean {
        val type = node.nodeType.trim().lowercase()
        return type == "task" || type == "grade"
    }

    /** Roots whose stored points / grade symbols differ from the fresh answers. */
    fun changedRootIds(
        stored: List<UsosTestNode>,
        freshPoints: Map<String, UsosTestPointDto>,
        freshGrades: Map<String, UsosTestPointDto>,
        queriedRootIds: Set<String>,
    ): Set<String> {
        val changed = linkedSetOf<String>()
        for (node in stored) {
            if (node.rootId !in queriedRootIds || node.rootId in changed || !isValueNode(node)) continue
            val isGrade = node.nodeType.trim().equals("grade", ignoreCase = true)
            val differs = if (isGrade) {
                val fresh = freshGrades[node.id]?.resolvedGradeSymbol() ?: freshPoints[node.id]?.resolvedGradeSymbol()
                normalizeSymbol(fresh) != normalizeSymbol(node.gradeSymbol)
            } else {
                !samePoints(node.points, freshPoints[node.id]?.points)
            }
            if (differs) changed += node.rootId
        }
        return changed
    }

    fun diff(before: List<UsosTestNode>, after: List<UsosTestNode>): List<CrstestsChange> {
        val beforeById = before.associateBy { it.id }
        val changes = mutableListOf<CrstestsChange>()
        for (node in after) {
            if (!isValueNode(node)) continue
            val old = beforeById[node.id]
            val isGrade = node.nodeType.trim().equals("grade", ignoreCase = true)
            if (isGrade) {
                val symbol = normalizeSymbol(node.gradeSymbol) ?: continue
                if (normalizeSymbol(old?.gradeSymbol) == symbol) continue
                changes += CrstestsChange(node.id, node.courseName, "nowa ocena: ${symbol.replace('.', ',')}")
            } else {
                val points = node.points ?: continue
                if (old != null && samePoints(old.points, points)) continue
                changes += CrstestsChange(node.id, node.courseName, pointsText(node, points))
            }
        }
        return changes
    }

    fun buildNotification(changes: List<CrstestsChange>): CrstestsNotificationText? {
        if (changes.isEmpty()) return null
        if (changes.size == 1) {
            return CrstestsNotificationText("Sprawdziany: nowy wpis", changes.first().line)
        }
        val shown = changes.take(MAX_LINES_IN_BODY).joinToString(" • ") { it.line }
        val rest = changes.size - MAX_LINES_IN_BODY
        val body = if (rest > 0) "$shown • …i $rest więcej" else shown
        return CrstestsNotificationText("Sprawdziany: ${changes.size} ${changesWord(changes.size)}", body)
    }

    private fun changesWord(n: Int): String = when {
        n == 1 -> "zmiana"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "zmiany"
        else -> "zmian"
    }

    private fun pointsText(node: UsosTestNode, points: Double): String {
        val name = node.name.trim()
        val lower = name.lowercase()
        return when {
            Regex("\\bplus").containsMatchIn(lower) -> "nowy plus"
            Regex("\\bminus").containsMatchIn(lower) -> "nowy minus"
            else -> {
                val max = node.maxPoints
                val value = if (max != null) "${formatNumber(points)}/${formatNumber(max)} pkt" else "${formatNumber(points)} pkt"
                "$name: $value"
            }
        }
    }

    internal fun formatNumber(value: Double): String {
        val rounded = kotlin.math.round(value * 100.0) / 100.0
        val text = if (rounded == kotlin.math.floor(rounded) && kotlin.math.abs(rounded) < 1e9) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
        return text.replace('.', ',')
    }

    private fun normalizeSymbol(symbol: String?): String? = symbol?.trim()?.takeIf { it.isNotEmpty() }

    private fun samePoints(a: Double?, b: Double?): Boolean =
        if (a == null || b == null) a == b else kotlin.math.abs(a - b) < 1e-6
}
