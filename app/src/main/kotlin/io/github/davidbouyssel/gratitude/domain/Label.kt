package io.github.davidbouyssel.gratitude.domain

import java.text.Normalizer

enum class LabelKind { RECIPIENT, CATEGORY }

/**
 * A recipient or a category. Built-in labels have a stable id ("recipient.spouse") and no name:
 * the UI translates them. Custom labels carry the name typed by the user.
 */
data class Label(
    val id: String,
    val kind: LabelKind,
    val customName: String? = null,
    val hidden: Boolean = false,
    val sortOrder: Int = 0,
) {
    val isBuiltIn: Boolean get() = customName == null
}

object BuiltInLabels {
    val recipients: List<Label> = build(
        LabelKind.RECIPIENT, "recipient",
        "spouse", "parent", "child", "sibling", "grandparent", "family", "friend", "colleague",
        "teacher", "caregiver", "neighbor", "stranger", "god", "nature", "self", "other",
    )

    val categories: List<Label> = build(
        LabelKind.CATEGORY, "category",
        "family", "friendship", "love", "health", "work", "help", "learning", "spirituality",
        "nature", "food", "home", "leisure", "small_joys",
    )

    val all: List<Label> = recipients + categories

    private fun build(kind: LabelKind, prefix: String, vararg keys: String) =
        keys.mapIndexed { index, key -> Label("$prefix.$key", kind, sortOrder = index) }
}

object LabelRules {
    const val MAX_NAME_LENGTH = 40

    enum class NameError { BLANK, TOO_LONG, DUPLICATE }

    fun clean(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    /** @param existingNames names already shown to the user, translated built-ins included. */
    fun check(name: String, existingNames: Collection<String>): NameError? {
        val cleaned = clean(name)
        return when {
            cleaned.isEmpty() -> NameError.BLANK
            cleaned.length > MAX_NAME_LENGTH -> NameError.TOO_LONG
            existingNames.any { sameName(it, cleaned) } -> NameError.DUPLICATE
            else -> null
        }
    }

    fun sameName(a: String, b: String): Boolean = fold(a) == fold(b)

    private fun fold(name: String) = Normalizer.normalize(clean(name), Normalizer.Form.NFKC).lowercase()
}
