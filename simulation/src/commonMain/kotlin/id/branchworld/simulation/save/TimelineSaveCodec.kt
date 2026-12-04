package id.branchworld.simulation.save

import id.branchworld.simulation.command.CallRainRegion
import id.branchworld.simulation.command.CutFirebreak
import id.branchworld.simulation.command.EndorsePlan
import id.branchworld.simulation.command.ProtectRegion
import id.branchworld.simulation.command.ReforestRegion
import id.branchworld.simulation.command.commandOrder
import id.branchworld.simulation.command.living
import id.branchworld.simulation.core.CIVILIZATION_RULES_VERSION
import id.branchworld.simulation.core.ENVIRONMENTAL_RULES_VERSION
import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.LIVING_CLIMATE_RULES_VERSION
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.core.STEADY_PATH_RULES_VERSION
import id.branchworld.simulation.core.VILLAGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.WILDLIFE_RULES_VERSION
import id.branchworld.simulation.core.canonicalHash
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.canonicalHash
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.legacy.canonicalHash
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.timeline.MAX_BRANCHES
import id.branchworld.simulation.timeline.MAX_BRANCH_NAME_LENGTH
import id.branchworld.simulation.timeline.MAX_COMMANDS
import id.branchworld.simulation.timeline.RETAINED_SNAPSHOTS
import id.branchworld.simulation.timeline.SNAPSHOT_INTERVAL
import id.branchworld.simulation.timeline.Timeline
import id.branchworld.simulation.timeline.TimelineCheckpoint
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class RestoredTimeline(val terrain: TerrainMap, val timeline: Timeline, val sharedOrigin: String? = null)

object TimelineSaveCodec {
    const val MAX_BYTES = 16 * 1024 * 1024
    private const val STEADY_PATH_SCHEMA = 14
    private const val LIVING_CLIMATE_SCHEMA = 13
    private const val LIVING_LAND_SCHEMA = 12
    private const val LARGE_LIFE_SCHEMA = 11
    private const val LIFE_SCHEMA = 10
    private const val FIRE_SCHEMA = 9
    private const val RANGE_SCHEMA = 8
    private const val VILLAGE_SCHEMA = 7
    private const val SHAPING_SCHEMA = 6
    private const val WILDLIFE_SCHEMA = 5
    private const val WATERSHED_SCHEMA = 4
    private const val CIVILIZATION_SCHEMA = 3
    private val json = Json { encodeDefaults = true }

    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
    private data class Envelope(
        val schemaVersion: Int,
        val rulesVersion: Int,
        val worldgenVersion: Int,
        val integrity: String,
        val timeline: TimelineCheckpoint,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val sharedOrigin: String? = null,
    )

    fun encode(timeline: TimelineCheckpoint, sharedOrigin: String? = null): ByteArray {
        val root = timeline.branches.first().start
        val rules = root.rulesVersion
        val worldgen = root.terrain.key.worldgenVersion
        val schema = when (rules) {
            STEADY_PATH_RULES_VERSION -> STEADY_PATH_SCHEMA
            LIVING_CLIMATE_RULES_VERSION -> LIVING_CLIMATE_SCHEMA
            LIVING_LAND_RULES_VERSION -> LIVING_LAND_SCHEMA
            LARGE_LIFE_RULES_VERSION -> LARGE_LIFE_SCHEMA
            LIFE_RULES_VERSION -> LIFE_SCHEMA
            FIRE_RULES_VERSION -> FIRE_SCHEMA
            RANGE_RULES_VERSION -> RANGE_SCHEMA
            VILLAGE_RULES_VERSION -> VILLAGE_SCHEMA
            SHAPING_RULES_VERSION -> SHAPING_SCHEMA
            WILDLIFE_RULES_VERSION -> WILDLIFE_SCHEMA
            WATERSHED_RULES_VERSION -> WATERSHED_SCHEMA
            else -> CIVILIZATION_SCHEMA
        }
        require(isSupported(schema, rules, worldgen))
        val envelope = Envelope(schema, rules, worldgen, integrity(timeline, sharedOrigin), timeline, sharedOrigin)
        return json.encodeToString(envelope).encodeToByteArray().also { require(it.size <= MAX_BYTES) }
    }

    suspend fun restore(bytes: ByteArray): RestoredTimeline {
        require(bytes.size in 1..MAX_BYTES)
        // Dispatch on the envelope before decoding its version-specific payload.
        val source = bytes.decodeToString(throwOnInvalidSequence = true)
        val header = json.parseToJsonElement(source).jsonObject
        val schema = version(header["schemaVersion"]?.jsonPrimitive?.intOrNull)
        when (schema) {
            1 -> {
                val (terrain, engine) = WorldSaveCodec.restore(bytes)
                val checkpoint = Timeline.root(engine.state, engine.pendingCommands())
                return RestoredTimeline(terrain, Timeline.restore(terrain, checkpoint))
            }

            2, CIVILIZATION_SCHEMA, WATERSHED_SCHEMA, WILDLIFE_SCHEMA, SHAPING_SCHEMA, VILLAGE_SCHEMA, RANGE_SCHEMA,
            FIRE_SCHEMA, LIFE_SCHEMA, LARGE_LIFE_SCHEMA, LIVING_LAND_SCHEMA, LIVING_CLIMATE_SCHEMA, STEADY_PATH_SCHEMA,
            -> Unit

            else -> throw IncompatibleSave()
        }
        val rules = version(header["rulesVersion"]?.jsonPrimitive?.intOrNull)
        val worldgen = version(header["worldgenVersion"]?.jsonPrimitive?.intOrNull)
        if (!isSupported(schema, rules, worldgen)) throw IncompatibleSave()
        val envelope = json.decodeFromJsonElement(Envelope.serializer(), header)
        val checkpoint = envelope.timeline
        require(envelope.integrity == integrity(checkpoint, envelope.sharedOrigin))
        val root = requireNotNull(checkpoint.branches.firstOrNull())
        require(root.start.terrain.key.worldgenVersion == worldgen)
        val terrain = IslandGenerator.generate(root.start.terrain.key)
        validate(terrain, checkpoint, rules)
        return RestoredTimeline(terrain, Timeline.restore(terrain, checkpoint), envelope.sharedOrigin)
    }

    private fun version(value: Int?): Int = requireNotNull(value)

    private fun isSupported(schema: Int, rules: Int, worldgen: Int): Boolean = when (schema) {
        2 -> worldgen == 1 && rules == ENVIRONMENTAL_RULES_VERSION

        CIVILIZATION_SCHEMA ->
            worldgen == 1 &&
                (rules == ENVIRONMENTAL_RULES_VERSION || rules == CIVILIZATION_RULES_VERSION)

        WATERSHED_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == WATERSHED_RULES_VERSION

        SHAPING_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == SHAPING_RULES_VERSION

        VILLAGE_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == VILLAGE_RULES_VERSION

        RANGE_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == RANGE_RULES_VERSION

        FIRE_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == FIRE_RULES_VERSION

        LIFE_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == LIFE_RULES_VERSION

        LARGE_LIFE_SCHEMA -> worldgen == LARGE_WATERSHED_WORLDGEN_VERSION && rules == LARGE_LIFE_RULES_VERSION

        LIVING_LAND_SCHEMA -> worldgen == LARGE_WATERSHED_WORLDGEN_VERSION && rules == LIVING_LAND_RULES_VERSION

        LIVING_CLIMATE_SCHEMA ->
            worldgen == LARGE_WATERSHED_WORLDGEN_VERSION && rules == LIVING_CLIMATE_RULES_VERSION

        STEADY_PATH_SCHEMA -> worldgen == LARGE_WATERSHED_WORLDGEN_VERSION && rules == STEADY_PATH_RULES_VERSION

        WILDLIFE_SCHEMA -> worldgen == WATERSHED_WORLDGEN_VERSION && rules == WILDLIFE_RULES_VERSION

        else -> false
    }

    private fun integrity(checkpoint: TimelineCheckpoint, sharedOrigin: String?): String {
        val timeline = json.encodeToString(checkpoint)
        val payload = if (sharedOrigin == null) timeline else "$sharedOrigin\n$timeline"
        return payload.encodeToByteArray().canonicalHash()
    }

    private suspend fun validate(terrain: TerrainMap, timeline: TimelineCheckpoint, rules: Int) {
        val branches = timeline.branches
        require(branches.size in 1..MAX_BRANCHES)
        require(branches.sumOf { it.commands.size.toLong() + it.pending.size } <= MAX_COMMANDS)
        val active = requireNotNull(branches.getOrNull(timeline.activeBranchId - 1))
        require(timeline.viewedTick in active.start.tick..active.head.tick)
        val context = currentCoroutineContext()
        // One island's static habitat serves every saved state; validation runs on this coroutine alone.
        val island = IslandEcology(terrain)
        for ((index, branch) in branches.withIndex()) {
            context.ensureActive()
            require(branch.id == index + 1)
            require(branch.name.length in 1..MAX_BRANCH_NAME_LENGTH && branch.name == branch.name.trim())
            require(branch.head.tick >= branch.start.tick)
            if (index == 0) {
                require(branch.parentId == null)
            } else {
                val parentId = requireNotNull(branch.parentId)
                require(parentId in 1..<branch.id)
                val parent = branches[parentId - 1]
                require(branch.start.tick in parent.start.tick..parent.head.tick)
                val knownFork = (parent.snapshots + parent.start + parent.head).firstOrNull {
                    it.tick ==
                        branch.start.tick
                }
                require(knownFork == null || knownFork == branch.start)
            }
            require(branch.snapshots.size <= RETAINED_SNAPSHOTS)
            require(branch.snapshots.zipWithNext().all { (a, b) -> a.tick < b.tick })
            require(
                branch.snapshots.all {
                    it.tick > branch.start.tick && it.tick <= branch.head.tick && it.tick % SNAPSHOT_INTERVAL == 0L &&
                        (it.tick != branch.head.tick || it == branch.head)
                },
            )
            require(branch.head.tick != branch.start.tick || branch.head == branch.start)
            require(branch.commands.all { it.tick > branch.start.tick && it.tick <= branch.head.tick })
            require(branch.pending.all { it.tick > branch.head.tick })
            if (rules < LIFE_RULES_VERSION) {
                require((branch.commands + branch.pending).none { it.living })
            } else {
                require((branch.commands + branch.pending).all { it.living })
            }
            if (rules in SHAPING_RULES_VERSION..<LIFE_RULES_VERSION) {
                val queued = branch.pending.filter {
                    it is CallRainRegion || it is ReforestRegion || it is ProtectRegion ||
                        it is CutFirebreak
                }
                require(queued.size <= 1 && queued.all { it.tick - branch.head.tick == 1L })
                val endorsed = branch.pending.filterIsInstance<EndorsePlan>()
                require(endorsed.size <= 1 && endorsed.all { it.tick - branch.head.tick == 1L })
            }
            if (rules < VILLAGE_RULES_VERSION) require((branch.commands + branch.pending).none { it is EndorsePlan })
            if (rules < RANGE_RULES_VERSION) require((branch.commands + branch.pending).none { it is ProtectRegion })
            if (rules < FIRE_RULES_VERSION) require((branch.commands + branch.pending).none { it is CutFirebreak })
            val inputs = branch.commands + branch.pending
            require(inputs.zipWithNext().all { (a, b) -> commandOrder.compare(a, b) < 0 })
            for (state in (branch.snapshots + branch.start + branch.head).distinct()) {
                context.ensureActive()
                require(state.rulesVersion == rules)
                val replayInputs = if (state == branch.start) inputs else emptyList()
                EcologyEngine(terrain, state, replayInputs, recordHistory = false, island = island).validateSavedState()
            }
        }
    }
}
