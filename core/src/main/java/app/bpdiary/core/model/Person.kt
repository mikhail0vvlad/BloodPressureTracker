package app.bpdiary.core.model

/** Чей замер. Записи без поля `person` (сделанные до разделения) считаются мамиными. */
enum class Person(val firestoreValue: String, val labelRu: String, val genitiveRu: String) {
    MOTHER("mother", "Мама", "мамы"),
    FATHER("father", "Папа", "папы");

    companion object {
        val DEFAULT = MOTHER

        /** `null` для отсутствующего поля — это старая мамина запись; неизвестное значение — `null`. */
        fun fromFirestore(v: Any?): Person? = when (v) {
            null -> DEFAULT
            else -> entries.firstOrNull { it.firestoreValue == v }
        }
    }
}
