package data.diem.lib.utils.resultstransformer

private class TransformerIterator<E, P> constructor(
    private val rawIterator: Iterator<E>,
    val transform: (E) -> P
) : Iterator<P> {
    override fun hasNext(): Boolean = rawIterator.hasNext()
    override fun next(): P = transform(rawIterator.next())
}

private class TransformerListIterator<E, P> constructor(
    private val rawListIterator: ListIterator<E>,
    val transform: (E) -> P
) : ListIterator<P> {
    override fun hasNext(): Boolean = rawListIterator.hasNext()
    override fun hasPrevious(): Boolean = rawListIterator.hasPrevious()
    override fun next(): P = transform(rawListIterator.next())
    override fun nextIndex(): Int = rawListIterator.nextIndex()
    override fun previous(): P = transform(rawListIterator.previous())
    override fun previousIndex(): Int = rawListIterator.previousIndex()
}


class ListTransformer<P, T> internal constructor(
    val rawResults: List<T>,
    val transform: (T) -> P,
    val match: (P, T) -> Boolean
) : List<P> {


    override val size: Int
        get() = rawResults.size

    fun first(): P {
        return transform(rawResults.first())
    }

    override fun get(index: Int): P {
        return transform(rawResults[index])
    }

    override fun isEmpty(): Boolean {
        return rawResults.isEmpty()
    }

    override fun iterator(): Iterator<P> {
        return TransformerIterator(rawResults.iterator(), transform)
    }

    override fun listIterator(): ListIterator<P> {
        return TransformerListIterator(rawResults.listIterator(), transform)
    }

    override fun listIterator(index: Int): ListIterator<P> {
        return TransformerListIterator(rawResults.listIterator(index), transform)
    }

    override fun subList(fromIndex: Int, toIndex: Int): List<P> {
        return ListTransformer(rawResults.subList(fromIndex, toIndex), transform, match)
    }

    override fun lastIndexOf(element: P): Int {

        return rawResults.lastIndexOf(rawResults.first { match(element, it) })
    }

    override fun indexOf(element: P): Int {
        return rawResults.indexOf(rawResults.first { match(element, it) })
    }

    override fun containsAll(elements: Collection<P>): Boolean {
        elements.forEach {
            if (!contains(it)) return false
        }
        return true
    }

    override fun contains(element: P): Boolean {
        return rawResults.any { match(element, it) }
    }
}