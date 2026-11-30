package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.terrain.TerrainGrid

// Fixtures for rule sets up to v12 run on the classic 64-cell island; these read its grid without a map in hand.

internal fun cellId(cell: GridCell) = TerrainGrid.Classic.cellId(cell)
internal fun GridCell.region() = TerrainGrid.Classic.region(this)
internal val RegionCount = TerrainGrid.Classic.regionCount
