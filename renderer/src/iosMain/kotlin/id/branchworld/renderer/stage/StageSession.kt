package id.branchworld.renderer.stage

import id.branchworld.game.platform.DevLog
import id.branchworld.game.platform.viewport.ViewportMessage
import id.branchworld.renderer.WorldStage
import id.branchworld.renderer.camera.FocusFraming
import id.branchworld.renderer.camera.PreviewController
import id.branchworld.renderer.camera.VIEW_FOV_Y_DEGREES
import id.branchworld.renderer.camera.ViewportStatus
import id.branchworld.renderer.camera.clipRangeFor
import id.branchworld.renderer.camera.eye
import id.branchworld.renderer.creature.critterDesign
import id.branchworld.renderer.creature.pose
import id.branchworld.renderer.geometry.MAX_SIGNS
import id.branchworld.renderer.geometry.Mat4
import id.branchworld.renderer.geometry.PlacedSign
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.geometry.SignKind
import id.branchworld.renderer.geometry.SurfaceMesh
import id.branchworld.renderer.geometry.TREE_VARIANTS
import id.branchworld.renderer.geometry.TreeVariant
import id.branchworld.renderer.geometry.YOUNG_PINE
import id.branchworld.renderer.geometry.archipelago
import id.branchworld.renderer.geometry.canopyShade
import id.branchworld.renderer.geometry.cellPosition
import id.branchworld.renderer.geometry.drawnAsSapling
import id.branchworld.renderer.geometry.forageTuft
import id.branchworld.renderer.geometry.forageTufts
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.renderer.geometry.inlandWaterSurface
import id.branchworld.renderer.geometry.instanced
import id.branchworld.renderer.geometry.meadowBlades
import id.branchworld.renderer.geometry.meadowFlowers
import id.branchworld.renderer.geometry.mushrooms
import id.branchworld.renderer.geometry.pinePlacements
import id.branchworld.renderer.geometry.pitchQuaternion
import id.branchworld.renderer.geometry.placeSigns
import id.branchworld.renderer.geometry.placementPeg
import id.branchworld.renderer.geometry.quaternionProduct
import id.branchworld.renderer.geometry.reedBanks
import id.branchworld.renderer.geometry.sapling
import id.branchworld.renderer.geometry.seaBackstop
import id.branchworld.renderer.geometry.seaSurface
import id.branchworld.renderer.geometry.selectionRing
import id.branchworld.renderer.geometry.showsTufts
import id.branchworld.renderer.geometry.skySphere
import id.branchworld.renderer.geometry.terrainChunks
import id.branchworld.renderer.geometry.thoughtSign
import id.branchworld.renderer.geometry.warrensAndDens
import id.branchworld.renderer.geometry.weatheredStones
import id.branchworld.renderer.geometry.wornGround
import id.branchworld.renderer.geometry.yawQuaternion
import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.renderer.lighting.coastalLight
import id.branchworld.renderer.motion.CreatureMotion
import id.branchworld.renderer.motion.CreaturePacing
import id.branchworld.renderer.motion.villageGround
import id.branchworld.renderer.motion.villageScale
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.fire.Succession
import id.branchworld.simulation.projection.ForagePose
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.PlaceTool
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.projection.WorldRenderSource
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.sin

/**
 * Draws the world the [controller] shows on a RealityKit [stage], once per display frame on the main thread: builds the
 * island when a world opens, moves the camera toward its focus, lights it for the weather and poses the animals. The
 * same shared geometry, lighting and creature motion as the Kool renderer, so iOS shows the same island.
 */
internal class StageSession(private val stage: WorldStage, private val controller: PreviewController) {
    private val ids = StageIds()
    private val batch = TransformBatch()
    private val framing = FocusFraming()
    private var shown: WorldRenderSource? = null
    private var scene: IslandStage? = null
    private var lastNanos = 0L
    private var seconds = 0f
    private var timedFrames = 0
    private var timedSince = 0L

    @Suppress("TooGenericExceptionCaught") // A 3D start-up failure is shown to the player, never a crash.
    fun frame(nanos: Long) {
        val dt = if (lastNanos == 0L) 0f else ((nanos - lastNanos) / 1e9f).coerceIn(0f, 0.1f)
        lastNanos = nanos
        seconds += dt
        // A frame-rate line every ten seconds while a world is shown, like the Kool renderer's timing logs.
        if (scene != null) {
            if (timedSince == 0L) timedSince = nanos
            timedFrames++
            if (nanos - timedSince >= 10_000_000_000L) {
                DevLog.info {
                    "BranchWorldRenderer ios fps=${(timedFrames * 1e9 / (nanos - timedSince) * 10).toInt() / 10.0} creatures=${controller.renderWorld?.poses?.value?.creatures?.size}"
                }
                timedFrames = 0
                timedSince = nanos
            }
        }
        val world = controller.renderWorld
        if (world == null) {
            if (shown != null) clear()
            return
        }
        if (world !== shown) {
            clear()
            shown = world
            scene = try {
                IslandStage(stage, ids, world).also { controller.status.value = ViewportStatus.Loading }
            } catch (error: Throwable) {
                DevLog.warn("BranchWorldRenderer iosAssetsFailed", error)
                controller.status.value = ViewportStatus.Failed(ViewportMessage.AssetsFailed)
                null
            }
        }
        val island = scene ?: return
        if (!controller.foreground.value) return
        val request = controller.presentation.value
        val snapshot = world.poses.value
        if (request.focus !is WorldCamera.Focus.Creature) framing.release()
        val framed = if (request.openingShot != null && request.focus is WorldCamera.Focus.Creature) {
            framing.target(
                request,
                snapshot,
                world.terrain,
                controller.camera.value,
                narrow = controller.aspect.value < 0.8f,
                manualOrbit = controller.manualOrbit.value,
            )
        } else {
            null
        }
        val filming = controller.advanceOpening(dt, world.terrain, framed)
        if (!filming && controller.tracking) {
            val previous = controller.camera.value
            val target = framing.target(
                request,
                snapshot,
                world.terrain,
                previous,
                narrow =
                controller.aspect.value < 0.8f,
                manualOrbit = controller.manualOrbit.value,
            )
            if (target != null) {
                controller.camera.compareAndSet(
                    previous,
                    if (request.reducedMotion) {
                        target
                    } else {
                        previous.toward(target, (dt * 5.5f).coerceIn(0f, 1f))
                    },
                )
            }
        }
        val pose = controller.camera.value
        val eye = pose.eye()
        val range = clipRangeFor(pose.distance)
        stage.setCamera(
            eye.x,
            eye.y,
            eye.z,
            pose.targetX,
            pose.targetY,
            pose.targetZ,
            VIEW_FOV_Y_DEGREES,
            range.near,
            range.far,
        )
        island.sky(Point3(eye.x, eye.y, eye.z), range.sky, batch)
        island.light(snapshot, request, controller.openingLight)
        island.show(snapshot, request, pose.distance, Point3(eye.x, eye.y, eye.z), dt, seconds, nanos, batch)
        if (!batch.isEmpty) stage.setTransforms(batch.drain())
        if (controller.status.value == ViewportStatus.Loading) controller.status.value = ViewportStatus.Ready
    }

    private fun clear() {
        scene = null
        shown = null
        framing.release()
        stage.clearScene()
        ids.reset()
    }
}

/** One open island on the stage: its land, sea, pines, plants, markers and animals. */
private class IslandStage(private val stage: WorldStage, private val ids: StageIds, world: WorldRenderSource) {
    private val terrain: TerrainMap = world.terrain
    private val creatures = StageCreatures(stage, ids, terrain)
    private val pines = StagePines(stage, ids, terrain)
    private val forage = StageForage(stage, ids, terrain, world.poses.value.wildlife != null)
    private val markers = StageMarkers(stage, ids, terrain)
    private val signs = StageSigns(stage, ids)
    private val atmosphere = StageAtmosphere(stage, ids, terrain)
    private val fire = StageFire(stage, ids, terrain)
    private var light: CoastalLight? = null
    private var lightMotion = false
    private var recharge = -1f
    private val fineGrass: Int
    private val skyBall: Int

    init {
        val land = ids.take().also { stage.defineMaterial(it, StageShading.LAND, -1, 1f, 1f, 1f, 1f, 0) }
        // The island's own land, then the archipelago round it (scenery only).
        for (surface in terrain.terrainChunks().map { it.mesh } + terrain.archipelago().land) {
            val mesh = ids.take()
            stage.define(mesh, surface)
            stage.addEntity(ids.take(), -1, mesh, land)
        }
        val sea = ids.take().also { stage.defineMaterial(it, StageShading.SEA, -1, 1f, 1f, 1f, 1f, 0) }
        val seaMesh = ids.take().also { stage.define(it, terrain.seaSurface()) }
        stage.addEntity(ids.take(), -1, seaMesh, sea)
        val backstop = ids.take().also { stage.define(it, seaBackstop()) }
        stage.addEntity(ids.take(), -1, backstop, sea)
        val skyMaterial = ids.take().also { stage.defineMaterial(it, StageShading.SKY, -1, 1f, 1f, 1f, 1f, 0) }
        val skyMesh = ids.take().also { stage.define(it, skySphere()) }
        skyBall = ids.take().also { stage.addEntity(it, -1, skyMesh, skyMaterial) }
        val plain = ids.take().also { stage.defineMaterial(it, StageShading.PLAIN, -1, 1f, 1f, 1f, 1f, 0) }
        val shade = ids.take().also { stage.defineMaterial(it, StageShading.TRANSLUCENT, -1, 1f, 1f, 1f, 1f, 0) }
        val wind = ids.take().also { stage.defineMaterial(it, StageShading.WIND, -1, 1f, 1f, 1f, 1f, 0) }
        fun add(mesh: SurfaceMesh, material: Int): Int {
            val id = ids.take().also { stage.define(it, mesh) }
            return ids.take().also { stage.addEntity(it, -1, id, material) }
        }
        add(terrain.weatheredStones(), land)
        add(terrain.meadowFlowers(), land)
        add(terrain.mushrooms(), land)
        add(terrain.canopyShade(), shade)
        fineGrass = add(terrain.meadowBlades(), wind)
        if (terrain.watershed != null) {
            add(
                terrain.inlandWaterSurface(),
                ids.take().also {
                    stage.defineMaterial(it, StageShading.RIVER, -1, 1f, 1f, 1f, 1f, 0)
                },
            )
            // Phones draw the compact reed banks, as the Kool renderer does on phones and the web.
            add(terrain.reedBanks(compact = true), wind)
        }
    }

    /** Centres the sky ball on the [eye], [radius] units out. */
    fun sky(eye: Point3, radius: Float, batch: TransformBatch) {
        batch.put(skyBall, eye.x, eye.y, eye.z, IDENTITY_TURN, radius, radius, radius, visible = true)
    }

    /** Lights the island for its weather, or with [film]'s light while the opening film runs. */
    fun light(snapshot: WorldRenderProjection, request: WorldCamera, film: CoastalLight?) {
        val fire = snapshot.fire
        val dryStorm = !fire?.storm.isNullOrEmpty() && snapshot.climate?.weather == Weather.Dry
        val flash = if (!request.reducedMotion && fire?.lightning != null) {
            0.22f * (1f - fire.lightningAge / 5f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val next = film ?: coastalLight(snapshot.climate, request.opening, dryStorm, flash, request.titleDay)
        val level = (snapshot.climate?.watershed?.recharge ?: 64) / 255f
        if (next == light && request.reducedMotion == lightMotion && level == recharge) return
        light = next
        lightMotion = request.reducedMotion
        recharge = level
        stage.setLighting(
            lightingTexels(next, request.reducedMotion, level).data(),
            next.haze.r,
            next.haze.g,
            next.haze.b,
        )
    }

    fun show(
        snapshot: WorldRenderProjection,
        request: WorldCamera,
        cameraDistance: Float,
        eye: Point3,
        dt: Float,
        seconds: Float,
        nanos: Long,
        batch: TransformBatch,
    ) {
        // The fine blades are subpixel at survey height.
        batch.put(fineGrass, 0f, 0f, 0f, TransformBatch.identity, 1f, 1f, 1f, visible = cameraDistance < 12.4f)
        pines.show(snapshot)
        forage.show(snapshot)
        creatures.show(snapshot, request.reducedMotion, dt, nanos, batch)
        markers.show(request, request.selected?.let { creatures.shownAt(it) }, snapshot, seconds, batch)
        signs.show(
            if (!request.signs) {
                emptyList()
            } else {
                placeSigns(snapshot.creatures, creatures::shownAt, eye, seconds, request.reducedMotion)
            },
            batch,
        )
        atmosphere.show(snapshot, light, seconds, request.reducedMotion, batch)
        fire.show(snapshot.fire, seconds, request.reducedMotion, targeting = request.targetSites.isNotEmpty(), batch)
    }
}

/** The island's trees, baked per shared variant into one swaying mesh and rebuilt when fire takes or returns a stand. */
private class StagePines(private val stage: WorldStage, private val ids: StageIds, private val terrain: TerrainMap) {
    // The archipelago's trees have negative props, so no fire or settlement on the island ever takes them.
    private val placements = terrain.pinePlacements() + terrain.archipelago().pines
    private val material = ids.take().also { stage.defineMaterial(it, StageShading.FOLIAGE, -1, 1f, 1f, 1f, 1f, 0) }
    private val meshes = TREE_VARIANTS.associateWith { variant ->
        ids.take().also { mesh ->
            stage.addEntity(ids.take(), -1, mesh, material).also {
                stage.define(mesh, bake(variant, emptyMap(), emptySet()))
            }
        }
    }
    private var shownStands: Map<Int, Succession>? = null
    private var shownCells: Set<Long>? = null

    fun show(snapshot: WorldRenderProjection) {
        val stands = snapshot.fire?.stands.orEmpty()
        val cells = buildSet {
            for (site in snapshot.settlements.orEmpty()) {
                val village = site.village ?: continue
                for (ground in village.structures.map { it.ground } + village.center) {
                    for (dz in -1..1) {
                        for (dx in -1..1) {
                            add(((ground.x + dx).toLong() shl 32) or ((ground.z + dz).toLong() and 0xffffffffL))
                        }
                    }
                }
            }
        }
        if (stands == shownStands && cells == shownCells) return
        val first = shownStands == null
        shownStands = stands
        shownCells = cells
        if (first && stands.isEmpty() && cells.isEmpty()) return
        for ((variant, mesh) in meshes) stage.define(mesh, bake(variant, stands, cells))
    }

    /** Every standing tree of [variant], its crown swaying by the vertex alpha the shared mesh carries. */
    private fun bake(variant: TreeVariant, stands: Map<Int, Succession>, cells: Set<Long>) = instanced(
        variant.mesh,
        placements.filter { it.variant == variant && it.cell !in cells }
            .filter {
                stands[it.prop].let { stage ->
                    stage == null || stage == Succession.Scrub ||
                        stage == Succession.Grove
                }
            }
            .map { tree ->
                val young = stands[tree.prop] == Succession.Scrub
                val q = yawQuaternion(tree.yawDegrees)
                val s = tree.scale * if (young) YOUNG_PINE else 1f
                Mat4.trs(tree.x, tree.y, tree.z, q[0], q[1], q[2], q[3], s, s, s)
            },
    )
}

/** Meadow grass, berry bushes and planted trees, each kind merged into one mesh and rebuilt when the patches change. */
private class StageForage(
    private val stage: WorldStage,
    private val ids: StageIds,
    private val terrain: TerrainMap,
    wildlife: Boolean,
) {
    private val material = ids.take().also { stage.defineMaterial(it, StageShading.LAND, -1, 1f, 1f, 1f, 1f, 0) }
    private val shapes = ForageKind.entries.associateWith { forageTuft(it, wildlife) }
    private val tree = sapling()
    private val bare = wornGround()
    private val meshes = (ForageKind.entries.map { it.name } + "Planted" + "Worn").associateWith { ids.take() }
    private val entities = meshes.mapValues { (_, mesh) -> ids.take().also { stage.addEntity(it, -1, mesh, material) } }
    private var shown: List<ForagePose>? = null

    fun show(snapshot: WorldRenderProjection) {
        val patches = snapshot.forage
        if (patches == shown) return
        shown = patches
        for (kind in ForageKind.entries) {
            update(
                kind.name,
                checkNotNull(shapes[kind]),
                patches.filter { it.kind == kind && it.showsTufts },
                snapshot,
            )
        }
        update("Planted", tree, patches.filter { it.drawnAsSapling }, snapshot)
        update("Worn", bare, patches.filter { it.worn && !it.planted }, snapshot, flat = true)
    }

    private fun update(
        key: String,
        shape: id.branchworld.renderer.geometry.SurfaceMesh,
        visible: List<ForagePose>,
        snapshot: WorldRenderProjection,
        flat: Boolean = false,
    ) {
        val placements = visible.flatMap { patch ->
            val p = cellPosition(patch.ground.x, patch.ground.z, patch.ground.elevationTwice)
            // A patch shows as many tufts as its biomass allows (see forageTufts), as the Kool renderer does.
            if (!flat && !patch.drawnAsSapling) {
                return@flatMap forageTufts(patch).map { tuft ->
                    val x = p.x + tuft.dx
                    val z = p.z + tuft.dz
                    Mat4.trs(x, terrain.heightAt(x, z), z, 0f, 0f, 0f, 1f, 1f, tuft.height, 1f)
                }
            }
            val height = when {
                flat -> 1f
                !patch.planted -> patch.biomassTier / 4f
                snapshot.shaping != null -> 0.22f + patch.biomassTier * 0.25f
                else -> 0.6f + patch.biomassTier * 0.13f
            }
            listOf(Mat4.trs(p.x, terrain.heightAt(p.x, p.z), p.z, 0f, 0f, 0f, 1f, 1f, height, 1f))
        }
        stage.define(checkNotNull(meshes[key]), instanced(shape, placements))
    }
}

/** The placement pegs, the ring under a picked creature, and the warrens and dens the animals dug. */
private class StageMarkers(private val stage: WorldStage, private val ids: StageIds, private val terrain: TerrainMap) {
    private val material = ids.take().also { stage.defineMaterial(it, StageShading.PLAIN, -1, 1f, 1f, 1f, 1f, 0) }
    private val valid = entity(placementPeg(Rgba(0.33f, 0.66f, 0.27f), Rgba(0.98f, 0.95f, 0.84f)))
    private val invalid = entity(placementPeg(Rgba(0.82f, 0.29f, 0.2f), Rgba(0.99f, 0.88f, 0.82f)))
    private val ring = entity(selectionRing())
    private val homesMesh = ids.take()
    private var homes: Pair<List<GroundPoint>, List<GroundPoint>>? = null

    init {
        stage.addEntity(ids.take(), -1, homesMesh, material)
    }

    private fun entity(mesh: id.branchworld.renderer.geometry.SurfaceMesh): Int {
        val meshId = ids.take().also { stage.define(it, mesh) }
        return ids.take().also { stage.addEntity(it, -1, meshId, material) }
    }

    fun show(
        request: WorldCamera,
        selected: id.branchworld.renderer.geometry.Point3?,
        snapshot: WorldRenderProjection,
        seconds: Float,
        batch: TransformBatch,
    ) {
        val placement = request.placement
        val bob = if (request.reducedMotion) 0f else sin(seconds * 4.2f) * 0.012f
        if (placement != null) {
            val p = cellPosition(placement.ground.x, placement.ground.z, placement.ground.elevationTwice)
            val y = terrain.heightAt(p.x, p.z).coerceAtLeast(0f)
            // Plants mark a smaller patch than animals.
            val size = if (placement.tool == PlaceTool.Tree || placement.tool == PlaceTool.Meadow) 0.8f else 1f
            val shownPeg = if (placement.valid) valid else invalid
            batch.put(shownPeg, p.x, y - 0.01f + bob, p.z, TransformBatch.identity, size, size, size, visible = true)
            batch.hide(if (placement.valid) invalid else valid)
        } else {
            batch.hide(valid)
            batch.hide(invalid)
        }
        if (selected != null) {
            val turn = (seconds * 0.6f) % 6.2831855f
            batch.put(
                ring, selected.x, selected.y + 0.025f, selected.z,
                yawQuaternion(turn * 57.29578f),
                1f, 1f, 1f, visible = true,
            )
        } else {
            batch.hide(ring)
        }
        val life = snapshot.life
        val warrens = life?.warrens.orEmpty()
        val dens = life?.packs?.map { it.den }.orEmpty()
        if (homes != warrens to dens) {
            homes = warrens to dens
            stage.define(homesMesh, warrensAndDens(terrain, warrens, dens))
        }
    }
}

/** Small signs over animals doing something worth noticing (see `placeSigns`): a pool of entities for each kind. */
private class StageSigns(private val stage: WorldStage, private val ids: StageIds) {
    private val material = ids.take().also { stage.defineMaterial(it, StageShading.PLAIN, -1, 1f, 1f, 1f, 1f, 0) }
    private val pools = SignKind.entries.associateWith { kind ->
        val mesh = ids.take().also { stage.define(it, thoughtSign(kind)) }
        List(MAX_SIGNS) { ids.take().also { entity -> stage.addEntity(entity, -1, mesh, material) } }
    }

    fun show(signs: List<PlacedSign>, batch: TransformBatch) {
        for ((kind, pool) in pools) {
            val mine = signs.filter { it.kind == kind }
            for ((index, entity) in pool.withIndex()) {
                val sign = mine.getOrNull(index)
                if (sign == null) {
                    batch.hide(entity)
                } else {
                    batch.put(
                        entity, sign.x, sign.y, sign.z,
                        yawQuaternion(sign.yaw * 57.29578f),
                        sign.scale, sign.scale, sign.scale, visible = true,
                    )
                }
            }
        }
    }
}

/** The animals: one entity tree per creature from its species' shared rounded rig, posed by the shared motion. */
private class StageCreatures(
    private val stage: WorldStage,
    private val ids: StageIds,
    private val terrain: TerrainMap,
) {
    private val material = ids.take().also { stage.defineMaterial(it, StageShading.LAND, -1, 1f, 1f, 1f, 1f, 0) }

    /** Each species' design and the stage mesh for each of its parts. */
    private val models = Species.entries.associateWith { species ->
        val design = critterDesign(species)
        design to design.nodes.map { node -> ids.take().also { stage.define(it, node.mesh) } }
    }
    private val pacing = CreaturePacing()
    private val active = mutableMapOf<Long, Body>()
    private val unused = mutableMapOf<Species, MutableList<Body>>()

    /** One animal's entities: [root] placed by the motion, [parts] posed by the shared rig in design order. */
    private class Body(val species: Species, val root: Int, val parts: IntArray, val motion: CreatureMotion)

    private fun build(species: Species): Body {
        val (design, meshes) = models.getValue(species)
        val root = ids.take().also { stage.addEntity(it, -1, -1, -1) }
        val parts = IntArray(design.nodes.size)
        for ((index, node) in design.nodes.withIndex()) {
            val parent = if (node.parent < 0) root else parts[node.parent]
            parts[index] = ids.take().also { stage.addEntity(it, parent, -1, -1) }
            stage.addEntity(ids.take(), parts[index], meshes[index], material)
        }
        return Body(species, root, parts, CreatureMotion(species, terrain))
    }

    fun shownAt(id: Long) = active[id]?.motion?.shown()

    fun show(world: WorldRenderProjection, reducedMotion: Boolean, dt: Float, nanos: Long, batch: TransformBatch) {
        pacing.frame(world, reducedMotion, nanos, dt)?.let { continuous ->
            retarget(world, continuous, reducedMotion, batch)
        }
        val rate = pacing.rate
        for (body in active.values) {
            body.motion.animate(dt, rate, reducedMotion)
            place(body, batch)
        }
    }

    private fun retarget(
        world: WorldRenderProjection,
        continuous: Boolean,
        reducedMotion: Boolean,
        batch: TransformBatch,
    ) {
        val village = villageGround(world)
        val arrivals = world.life?.arrivals.orEmpty()
        val speciesById = world.creatures.associate { it.id to it.species }
        val iterator = active.iterator()
        while (iterator.hasNext()) {
            val (id, body) = iterator.next()
            if (speciesById[id] == body.species) continue
            batch.hide(body.root)
            unused.getOrPut(body.species, ::mutableListOf).add(body)
            iterator.remove()
        }
        for (pose in world.creatures) {
            val previous = active[pose.id]
            val body = active.getOrPut(pose.id) {
                unused[pose.species]?.removeLastOrNull() ?: build(pose.species)
            }
            body.motion.retarget(
                world.tick,
                pose,
                continuous && previous != null,
                reducedMotion,
                villageScale(pose, village),
                dropIn = previous == null && pose.id in arrivals && !reducedMotion,
            )
        }
    }

    private fun place(body: Body, batch: TransformBatch) {
        val m = body.motion
        val rotation = quaternionProduct(yawQuaternion(m.yaw), pitchQuaternion(m.lean))
        batch.put(body.root, m.x, m.y, m.z, rotation, m.scale, m.scale, m.scale, visible = true)
        val pose = models.getValue(body.species).first.pose(m.look())
        for (index in pose.indices) {
            val t = pose[index]
            batch.put(
                body.parts[index], t.tx, t.ty, t.tz,
                floatArrayOf(
                    t.rx,
                    t.ry,
                    t.rz,
                    t.rw,
                ),
                t.sx, t.sy, t.sz, visible = true,
            )
        }
    }
}

/** No turn at all. */
private val IDENTITY_TURN = floatArrayOf(0f, 0f, 0f, 1f)
