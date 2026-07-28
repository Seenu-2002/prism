package dev.seenu.prism.ui.creator.filter

import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator

/**
 * Path addressing for nodes of a [FilterExpression] draft tree edited by the chart creator.
 *
 * Paths are ephemeral, zero-based address strings of the form `root`, `root/0`, or
 * `root/0/1`, where each segment after `root` is the child index at that depth. They are
 * regenerated from the current tree shape on every render/validation pass and are never
 * persisted; see the chart-filters design spec for the full addressing rules used by
 * [FilterDraftAction].
 */
internal object FilterDraftPath {

    /** The path of the draft's root group. */
    const val ROOT: String = "root"

    /** Builds the path of the child at [index] within the group addressed by [parentPath]. */
    fun child(parentPath: String, index: Int): String = "$parentPath/$index"

    /** Parses [path] into the list of zero-based child indices from the root group. */
    fun parse(path: String): List<Int> {
        require(path == ROOT || path.startsWith("$ROOT/")) { "Invalid filter draft path: $path" }
        if (path == ROOT) return emptyList()
        return path.removePrefix("$ROOT/").split("/").map { segment ->
            segment.toIntOrNull() ?: error("Invalid filter draft path segment '$segment' in $path")
        }
    }
}

/**
 * Appends [rule] as the last child of the group addressed by [path], creating the root
 * group when the receiver is `null` (see [FilterDraftAction.AddRule]).
 */
internal fun FilterExpression?.addRule(path: String, rule: Filter): FilterExpression = addChild(path, rule)

/**
 * Appends a new, empty `AND` [FilterGroup] as the last child of the group addressed by
 * [path], creating the root group when the receiver is `null` (see [FilterDraftAction.AddGroup]).
 */
internal fun FilterExpression?.addGroup(path: String): FilterExpression =
    addChild(path, FilterGroup(FilterGroupOperator.AND, emptyList()))

private fun FilterExpression?.addChild(path: String, child: FilterExpression): FilterExpression {
    val indices = FilterDraftPath.parse(path)
    if (this == null) {
        require(indices.isEmpty()) { "Cannot add to '$path': the draft has no root group yet" }
        return FilterGroup(FilterGroupOperator.AND, listOf(child))
    }
    val root = this.requireGroupRoot()
    return mutateGroup(root, indices) { group -> group.copy(children = group.children + child) }
}

/**
 * Replaces the rule addressed by [path] with [rule]. Returns the receiver unchanged
 * (`null`) if there is no draft yet, since there is nothing to update.
 */
internal fun FilterExpression?.updateRule(path: String, rule: Filter): FilterExpression? {
    val root = this?.requireGroupRoot() ?: return this
    val indices = FilterDraftPath.parse(path)
    require(indices.isNotEmpty()) { "Path '$path' does not address a rule (it is the root group)" }
    val childIndex = indices.last()
    return mutateGroup(root, indices.dropLast(1)) { group ->
        val children = group.children.toMutableList()
        require(children.getOrNull(childIndex) is Filter) { "Path '$path' does not address a rule" }
        children[childIndex] = rule
        group.copy(children = children)
    }
}

/**
 * Changes the [FilterGroupOperator] of the group addressed by [path]. Returns the receiver
 * unchanged (`null`) if there is no draft yet.
 */
internal fun FilterExpression?.updateGroupOperator(path: String, operator: FilterGroupOperator): FilterExpression? {
    val root = this?.requireGroupRoot() ?: return this
    val indices = FilterDraftPath.parse(path)
    return mutateGroup(root, indices) { group -> group.copy(operator = operator) }
}

/**
 * Removes the rule or group addressed by [path]. Removing `root` clears the whole draft
 * back to `null` (see [FilterDraftAction.RemoveNode]).
 */
internal fun FilterExpression?.removeNode(path: String): FilterExpression? {
    val root = this?.requireGroupRoot() ?: return null
    val indices = FilterDraftPath.parse(path)
    if (indices.isEmpty()) return null
    val childIndex = indices.last()
    return mutateGroup(root, indices.dropLast(1)) { group ->
        val children = group.children.toMutableList()
        if (childIndex in children.indices) {
            children.removeAt(childIndex)
        }
        group.copy(children = children)
    }
}

/**
 * Collapses an empty root group back to `null` so an unfiltered chart is always
 * represented by `filterExpression = null` rather than a saved empty tree.
 */
internal fun FilterExpression?.collapseIfEmpty(): FilterExpression? =
    if (this is FilterGroup && this.children.isEmpty()) null else this

private fun FilterExpression.requireGroupRoot(): FilterGroup =
    this as? FilterGroup ?: error("Filter draft root must be a group, but was $this")

private fun mutateGroup(
    root: FilterGroup,
    indices: List<Int>,
    transform: (FilterGroup) -> FilterGroup
): FilterGroup {
    if (indices.isEmpty()) return transform(root)
    val index = indices.first()
    val child = root.children.getOrNull(index) as? FilterGroup
        ?: error("Filter draft path segment $index does not address a group")
    val updatedChild = mutateGroup(child, indices.drop(1), transform)
    val children = root.children.toMutableList()
    children[index] = updatedChild
    return root.copy(children = children)
}
