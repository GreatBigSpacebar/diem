package data.diem.lib.querydsl

import data.diem.lib.querydsl.RealmDslTokens.Count
import data.diem.lib.querydsl.RealmDslTokens.Links
import data.diem.lib.querydsl.RealmDslTokens.Nil
import data.diem.lib.querydsl.RealmDslTokens.RealmDateTimePattern
import data.diem.lib.querydsl.RealmDslTokens.SubQuery
import data.diem.lib.tag.RealmTag
import io.realm.kotlin.MutableRealm
import io.realm.kotlin.Realm
import io.realm.kotlin.UpdatePolicy
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.RealmQuery
import io.realm.kotlin.query.RealmResults
import io.realm.kotlin.query.TRUE_PREDICATE
import io.realm.kotlin.types.BaseRealmObject
import io.realm.kotlin.types.RealmObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.runBlocking
import org.mongodb.kbson.ObjectId
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.reflect.KClass
import kotlin.reflect.KProperty1

const val DEFAULT_LIST_ITEM_ALIAS = "item"

fun <P : BaseRealmObject> RealmQuery<P>.mapFlow(): Flow<RealmResults<P>> {
    return asFlow().map { it.list }
}

fun <P : BaseRealmObject> RealmQuery<P>.findFirst(): P {
    return find().first()
}


fun <P : BaseRealmObject> MutableRealm.modifyFound(
    query: MutableRealm.() -> RealmQuery<P>,
    callBack: (liveObject: P) -> Unit,
) {
    try {
        val frozenItem = query()
            .find()
            .first()
        findLatest(frozenItem)?.apply(callBack)
    } catch (_: NoSuchElementException) {
    }
}


fun <P : BaseRealmObject> MutableRealm.modifyAllFound(
    query: MutableRealm.() -> RealmQuery<P>,
    callBack: (liveObject: P) -> Unit,
) {
    try {
        val frozenItems = query()
            .find()
            .forEach { frozenItem ->
                findLatest(frozenItem)?.apply(callBack)
            }
    } catch (_: NoSuchElementException) {
    }
}

fun <P : BaseRealmObject, S : BaseRealmObject> RealmQuery<P>.subQuery(
    collection: KProperty1<P, Collection<S>>,
    itemAlias: String = DEFAULT_LIST_ITEM_ALIAS,
    predicate: (itemAlias: String) -> String,
): RealmQuery<P> {
    val alias = "\$$itemAlias"
    return query("$SubQuery(${collection.name}, $alias, ${predicate(alias)}).$Count > 0")
}

fun <P : BaseRealmObject, S : Any> RealmQuery<P>.backlink(
    linkingClass: KClass<P>,
    linkingProperty: KProperty1<P, S>,
    predicate: () -> String,
): RealmQuery<P> {
    return query("$Links.${linkingClass.simpleName}.${linkingProperty.name}.${predicate()}")
}

fun <P : BaseRealmObject, S : BaseRealmObject> RealmQuery<P>.dslFun(): RealmQuery<P> {
    return query("")
}

class RQ(private val realm: Realm) {

    fun ox() {

        realm
            .query<RealmTag>("")
            .subQuery(
                collection = RealmTag::subTags,
                itemAlias = "item",
                predicate = { "$it.${RealmTag::tag.name} == 'gobledygook'" })
    }
}

inline fun <reified P : RealmObject, S : Any> MutableRealm.copyToRealmDistinct(
    instance: P,
    updatePolicy: UpdatePolicy = UpdatePolicy.ERROR,
    property: KProperty1<P, S>,
): P {

    val results = runBlocking {
        query(instance::class, "${property.name} == ${property.get(instance).qF}")
            .find()
    }
    val isUnique = results.isEmpty()

    return if (isUnique) {
        copyToRealm(instance, updatePolicy)
    } else {
        results.first()
    }
}

object RealmDslTokens {

    const val ALL_PASS = TRUE_PREDICATE

    const val And = "AND"
    const val Or = "OR"
    const val Not = "NOT"

    const val Nil = "nil"

    // -- String Operators
    const val EqualToCI = "==[c]"
    const val BeginsWithCI = "BEGINSWITH[c]"
    const val ContainsCI = "CONTAINS[c]"
    const val EndsWithCI = "ENDSWITH[c]"
    const val LikeCI = "LIKE[c]"

    const val EQUAL_TO = "=="
    const val BEGINS_WITH = "BEGINSWITH"
    const val CONTAINS = "CONTAINS"
    const val ENDS_WITH = "ENDSWITH"
    const val LIKE = "LIKE"

    const val SubQuery = "SUBQUERY"
    const val Count = "@count"

    // -- Dictionary Operators
    const val Values = "@values"
    const val Keys = "@keys"
    const val Size = "@size"
    const val Type = "@type"

    // -- Aggregate Operators
    const val Avg = "@avg"
    const val Max = "@max"
    const val Min = "@min"
    const val Sum = "@sum"

    // -- Collection Operators
    const val ALL = "ALL"
    const val ANY = "ANY"
    const val SOME = "SOME"
    const val NONE = "NONE"

    // -- Backlinks Operators
    const val Links = "@links"

    // -- DateTime Pattern
    const val RealmDateTimePattern = "uuuu-MM-d@HH:mm:ss:nn"
}

val Any?.qF: String
    get() = queryFormat(this)

fun queryFormat(value: Any?): String {
    if (value == null) return Nil
    return when (value) {
        is Boolean -> "$value"
        is Number -> "$value"
        is String -> "'$value'"
        is Instant -> DateTimeFormatter
            .ofPattern(RealmDateTimePattern)
            .withLocale(Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(value)

        is ObjectId -> "oid(${value.toHexString()})"
        else -> throw IllegalArgumentException("")
    }
}

inline fun <reified P : RealmObject, S : Any> fox(instance: P, property: KProperty1<P, S>): String {
    return "${property.name} == ${
        queryFormat(property.get(instance))
    }"
}

fun <P : Any, S> bach(
    linkingClass: KClass<P>,
    property: KProperty1<P, S>,
    predicate: () -> String,
): String {
    return "$Links.${linkingClass.simpleName}.${property.name}.${predicate.invoke()}"
}

fun <T : Any> Iterable<T>.serializeCollection(transform: (T) -> CharSequence = { queryFormat(it) }) =
    joinToString(separator = ",", prefix = "{", postfix = "}", transform = transform)

fun <T : Any> Flow<T>.toStateFlow(
    initialValue: T = this.peek(),
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    sharingStarted: SharingStarted = SharingStarted.Eagerly,
): StateFlow<T> {
    return this.stateIn(
        scope = CoroutineScope(dispatcher), // Using a default dispatcher
        started = sharingStarted,           // Start eagerly
        initialValue = initialValue                 // Provide an initial value
    )
}

fun <T : Any> Flow<T>.peek(): T {
    val value = runBlocking {
        take(1)
            .first()
    }
    return value
}

fun <T : Any> StateFlow<T>.peek(): T {
    return value
}

