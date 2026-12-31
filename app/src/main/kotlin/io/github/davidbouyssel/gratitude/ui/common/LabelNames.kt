package io.github.davidbouyssel.gratitude.ui.common

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.domain.Label

/** Translated names of the built-in labels, by id. */
val builtInLabelNames: Map<String, Int> = mapOf(
    "recipient.spouse" to R.string.recipient_spouse,
    "recipient.parent" to R.string.recipient_parent,
    "recipient.child" to R.string.recipient_child,
    "recipient.sibling" to R.string.recipient_sibling,
    "recipient.grandparent" to R.string.recipient_grandparent,
    "recipient.family" to R.string.recipient_family,
    "recipient.friend" to R.string.recipient_friend,
    "recipient.colleague" to R.string.recipient_colleague,
    "recipient.teacher" to R.string.recipient_teacher,
    "recipient.caregiver" to R.string.recipient_caregiver,
    "recipient.neighbor" to R.string.recipient_neighbor,
    "recipient.stranger" to R.string.recipient_stranger,
    "recipient.god" to R.string.recipient_god,
    "recipient.nature" to R.string.recipient_nature,
    "recipient.self" to R.string.recipient_self,
    "recipient.other" to R.string.recipient_other,
    "category.family" to R.string.category_family,
    "category.friendship" to R.string.category_friendship,
    "category.love" to R.string.category_love,
    "category.health" to R.string.category_health,
    "category.work" to R.string.category_work,
    "category.help" to R.string.category_help,
    "category.learning" to R.string.category_learning,
    "category.spirituality" to R.string.category_spirituality,
    "category.nature" to R.string.category_nature,
    "category.food" to R.string.category_food,
    "category.home" to R.string.category_home,
    "category.leisure" to R.string.category_leisure,
    "category.small_joys" to R.string.category_small_joys,
)

@Composable
fun Label.displayName(): String = customName ?: stringResource(builtInLabelNames.getValue(id))

fun Label.displayName(resources: Resources): String = customName ?: resources.getString(builtInLabelNames.getValue(id))
