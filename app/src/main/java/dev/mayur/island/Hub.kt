package dev.mayur.island

// Declaration order is priority: first wins
enum class Kind { CALL, TIMER, NAVIGATION, DELIVERY, MEDIA, CHARGING, MESSAGE }
class Act(val label: String, val run: () -> Unit)
data class Live(
    val id: String, val kind: Kind, val title: String, val text: String = "",
    val progress: Int? = null, val since: Long? = null, val countDown: Boolean = false,
    val actions: List<Act> = emptyList(), val open: (() -> Unit)? = null, val until: Long = Long.MAX_VALUE,
)
object Hub {
    private val items = LinkedHashMap<String, Live>()
    var onChange: () -> Unit = {}
    fun put(l: Live) { items[l.id] = l; onChange() }
    fun remove(id: String) { if (items.remove(id) != null) onChange() }
    fun active(now: Long): List<Live> {
        items.values.removeAll { it.until <= now }
        return items.values.sortedBy { it.kind.ordinal }
    }
}
