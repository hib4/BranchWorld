package id.branchworld.simulation.ecology.fire

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.terrain.TerrainGrid

// Fire fixtures up to rules v12 run on the classic 64-cell island.

internal val TileCount = TerrainGrid.Classic.tileCount
internal val TileGrid = TerrainGrid.Classic.tilesAcross
internal fun tileOf(x: Int, z: Int) = TerrainGrid.Classic.tileOf(x, z)
internal fun tileOf(cell: GridCell) = TerrainGrid.Classic.tileOf(cell)
internal fun tileCell(tile: Int): GridCell = TerrainGrid.Classic.tileCell(tile)
