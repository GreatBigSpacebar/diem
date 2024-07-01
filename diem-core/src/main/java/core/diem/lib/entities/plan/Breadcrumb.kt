package core.diem.lib.entities.plan


class BreadcrumbTrail private constructor() {
    private val trail = mutableListOf<Breadcrumb>()
    fun push(breadcrumb: Breadcrumb) = trail.add(0, breadcrumb)
    fun pop(): Breadcrumb? = if (trail.isNotEmpty()) trail.removeAt(0) else null
    fun peek(): Breadcrumb? = trail.firstOrNull()
    fun isEmpty(): Boolean = trail.isEmpty()
    fun getAll() = trail.toList()

    companion object {
        internal fun of(items: List<Any>, breadcrumb: (Any) -> Breadcrumb): BreadcrumbTrail {
            return BreadcrumbTrail().apply {
                items.forEach { item ->
                    push(breadcrumb(item))
                }
            }
        }
    }
}

data class Breadcrumb(
    val key: Any,
    val title: String,
)

fun trailOf(vararg items: Any, breadcrumb: (Any) -> Breadcrumb) =
    BreadcrumbTrail.of(items.toList(), breadcrumb)