package id.branchworld.simulation.ecology.fire

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.terrain.TerrainGrid

// Fire fixtures up to rules v12 run on the classic 64-cell island.

internal val TILE_COUNT = TerrainGrid.CLASSIC.tileCount
internal val TILE_GRID = TerrainGrid.CLASSIC.tilesAcross
internal fun tileOf(x: Int, z: Int) = TerrainGrid.CLASSIC.tileOf(x, z)
internal fun tileOf(cell: GridCell) = TerrainGrid.CLASSIC.tileOf(cell)
internal fun tileCell(tile: Int): GridCell = TerrainGrid.CLASSIC.tileCell(tile)
