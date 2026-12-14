package com.katami.app.ui.family

import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink

internal fun familyPositions(people: List<Person>, links: List<PersonLink>): Map<Long, Pair<Float, Int>> {
    val root = people.firstOrNull { it.isMe } ?: return emptyMap()
    val generations = mutableMapOf<Long, Int>()
    val available = people.map(Person::id).toSet()
    val adjacency = mutableMapOf<Long, MutableList<Pair<Long, Int>>>()
    for (link in links) {
        if (link.personId !in available || link.relatedPersonId !in available) continue
        val step = if (link.type == PersonLink.PARENT) 1 else 0
        adjacency.getOrPut(link.personId) { mutableListOf() }.add(link.relatedPersonId to step)
        adjacency.getOrPut(link.relatedPersonId) { mutableListOf() }.add(link.personId to -step)
    }
    for (start in listOf(root) + people) {
        if (start.id in generations) continue
        generations[start.id] = 0
        val pending = ArrayDeque(listOf(start.id))
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            for ((neighbor, step) in adjacency[current].orEmpty()) {
                if (neighbor in generations) continue
                generations[neighbor] = generations.getValue(current) + step
                pending.addLast(neighbor)
            }
        }
    }

    val parents = links.filter { it.type == PersonLink.PARENT }.groupBy({ it.relatedPersonId }, { it.personId })
    val spouses = links.filter { it.type == PersonLink.SPOUSE }
        .flatMap { listOf(it.personId to it.relatedPersonId, it.relatedPersonId to it.personId) }.toMap()
    // Order ancestors by the branch they belong to before laying out the oldest row.
    val peopleById = people.associateBy(Person::id)
    val parentOrder = compareBy<Long> {
        when (peopleById[it]?.gender) {
            MALE -> 0
            FEMALE -> 2
            else -> 1
        }
    }.thenBy { it }
    val ancestorOrder = mutableMapOf(root.id to 0)
    val ancestors = ArrayDeque(listOf(root.id))
    while (ancestors.isNotEmpty()) {
        val child = ancestors.removeFirst()
        for (parent in parents[child].orEmpty().filter { it in available }.sortedWith(parentOrder)) {
            if (parent in ancestorOrder) continue
            ancestorOrder[parent] = ancestorOrder.size
            ancestors.addLast(parent)
        }
    }

    val positions = mutableMapOf<Long, Pair<Float, Int>>()
    for ((generation, row) in people.groupBy { generations.getValue(it.id) }.toSortedMap()) {
        val peopleById = row.associateBy(Person::id)
        val sorted = row.sortedWith(compareBy<Person> {
            parents[it.id].orEmpty().mapNotNull { parent -> positions[parent]?.first }.average().let { x ->
                if (x.isNaN()) 0.0 else x
            }
        }.thenBy { ancestorOrder[it.id] ?: Int.MAX_VALUE }.thenBy { it.id })
        val placed = mutableSetOf<Long>()
        val families = linkedMapOf<Float, MutableList<Person>>()
        for (person in sorted) {
            if (!placed.add(person.id)) continue
            val partner = spouses[person.id]?.let(peopleById::get)
            val pair = listOfNotNull(person, partner)
            if (partner != null) placed.add(partner.id)
            val parentPositions = pair.flatMap { parents[it.id].orEmpty() }.distinct()
                .mapNotNull { positions[it]?.first }
            val center = if (parentPositions.isEmpty()) 0f else parentPositions.average().toFloat()
            families.getOrPut(center) { mutableListOf() }.addAll(pair)
        }
        var next = Float.NEGATIVE_INFINITY
        for ((center, group) in families.toSortedMap()) {
            val start = maxOf(next, center - (group.size - 1) / 2f)
            group.forEachIndexed { index, person -> positions[person.id] = start + index to generation }
            next = start + group.size
        }
    }
    val rootColumn = positions.getValue(root.id).first
    return positions.mapValues { (_, position) -> position.first - rootColumn to position.second }
}

internal data class ParentBranch(
    val parents: List<Pair<Float, Int>>,
    val children: List<Pair<Float, Int>>,
    val height: Float
)

internal fun parentBranches(
    positions: Map<Long, Pair<Float, Int>>,
    parentsByChild: Map<Long, List<Long>>
): List<ParentBranch> {
    val childrenByParents = parentsByChild.entries.filter { it.key in positions }
        .groupBy({ (_, parents) -> parents.filter { it in positions }.sorted() }, { positions.getValue(it.key) })
    val branches = childrenByParents.filterKeys { it.isNotEmpty() }.map { (parents, children) ->
        ParentBranch(parents.map(positions::getValue), children, height = 0.5f)
    }
    return branches.groupBy { it.parents.first().second }.values.flatMap { row ->
        val laneEnds = mutableListOf<Float>()
        val assigned = row.sortedBy { branch -> (branch.parents + branch.children).minOf { it.first } }.map { branch ->
            val columns = (branch.parents + branch.children).map { it.first }
            val left = columns.min()
            val right = columns.max()
            val openLane = laneEnds.indexOfFirst { it < left }
            val lane = if (openLane == -1) laneEnds.size else openLane
            if (lane == laneEnds.size) laneEnds.add(right) else laneEnds[lane] = right
            branch to lane
        }
        assigned.map { (branch, lane) -> branch.copy(height = (lane + 1f) / (laneEnds.size + 1f)) }
    }
}
