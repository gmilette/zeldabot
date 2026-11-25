package util

import bot.DirectoryConstants
import bot.state.FramePoint
import bot.state.distTo
import bot.state.map.MapConstants
import bot.state.onHighway
import com.github.doyaaaaaken.kotlincsv.client.CsvWriter

class Map2dSparse<T>(
    val map: List<MutableList<T>>
) {
    private val highwayDivisor = 8

    val mapSparse: List<MutableList<T>>
        // remove rows
    init {
        val map = map.filterIndexed { index, _ -> (index % highwayDivisor) == 0 }
        map.forEach { list ->
            //keep 1, remove 7, until there is no more
            var start = 0
            while (start < list.size) {
                repeat(7) {
                    list.removeAt(start + 1)
                }
                start++
            }
        }
        mapSparse = map
    }

    fun sizeX(): Int = map[0].size * highwayDivisor
    fun sizeY(): Int = map.size * highwayDivisor
    fun getIt(x: Int, y: Int): T =
        mapSparse[y % highwayDivisor][x % highwayDivisor]


    val maxX: Int
        get() = map[0].size

    val maxY: Int
        get() = map.size

    fun copy(): Map2dSparse<T> {
        return this.map { it }
    }

    class Builder<T>(
        private val buildMap: MutableList<MutableList<T>> = mutableListOf()
    ) {
        fun add(numRows: Int, sizeOfRow: Int, value: T): Builder<T> {
            val empty = mutableListOf<T>()
            repeat(sizeOfRow) {
                empty.add(value)
            }

            repeat(numRows) {
                buildMap.add(empty)
            }

            return this
        }

        fun build(): Map2dSparse<T> =
            Map2dSparse(buildMap)
    }

    val empty: Boolean
        get() = map.isEmpty() || map.size == 1

    fun <V> map(transform: (T) -> V): Map2dSparse<V> {
        // change to values
        return Map2dSparse(map.map { it.map { toT -> transform(toT) }.toMutableList() })
    }

    fun <V> mapXy(transform: (Int, Int) -> V): Map2dSparse<V> {
        // change to values
        return Map2dSparse(map.mapIndexed { x, r -> r.mapIndexed { y, c -> transform(x, y) }.toMutableList() })
    }

    fun mapXyCurrent(transform: (Int, Int, T) -> T) {
        map.forEachIndexed { yIndex, row ->
            row.forEachIndexed { xIndex, current ->
                val newVal = transform(xIndex, yIndex, current)
                map[yIndex][xIndex] = newVal
            }
        }
    }

    fun apply(transform: (Int, Int, T) -> Unit) {
        // change to values
        map.mapIndexed { x, r -> r.mapIndexed { y, c -> transform(x, y, c) } }
    }

    fun modify(link: FramePoint, point: FramePoint, sizeWide: Int = 16, sizeTall: Int = 16, how: (Int, T) -> T) {
        for (y in point.y until point.y + sizeTall) {
            for (x in point.x until point.x + sizeWide) {
                try {
                    val dist = link.distTo(FramePoint(x, y))
                    val newVal = how(dist, map[y][x])
                    map[y][x] = newVal
                } catch (e: IndexOutOfBoundsException) {
                    // just ignore this for now
                }
            }
        }
    }

    fun set(point: FramePoint, newVal: T) {
        try {
            map[point.y][point.x] = newVal
        } catch (e: IndexOutOfBoundsException) {
            // just ignore this for now
        }
    }

    fun modifyTo(point: FramePoint, size: Int = 16, newVal: T) {
        for (y in point.y until point.y + size) {
            for (x in point.x until point.x + size) {
                try {
                    map[y][x] = newVal
                } catch (e: IndexOutOfBoundsException) {
                    // just ignore this for now
                }
            }
        }
    }

    fun add(other: Map2dSparse<T>) {
    }

    fun get(point: FramePoint): T =
        get(point.x, point.y)

    fun getOr(point: FramePoint, default: T): T =
        getOr(point.x, point.y, default)

    // - 61?
    fun get(x: Int, y: Int): T =
        map[(y).coerceIn(0, MapConstants.MAX_Y)][x.coerceIn(
            0, MapConstants
                .MAX_X
        )]

    fun getOr(x: Int, y: Int, default: T): T = try {
        map[(y).coerceIn(0, MapConstants.MAX_Y)][x.coerceIn(
            0, MapConstants
                .MAX_X
        )]
    } catch (e: IndexOutOfBoundsException) {
        default
    }

    fun write(name: String, render: (T, x: Int, y: Int) -> String) {
        writeAt(DirectoryConstants.file("navdebug", "map_${name}.csv"), render)
    }

    fun writeAt(name: String, render: (T, x: Int, y: Int) -> String) {
        val csvWriter2 = CsvWriter()
        csvWriter2.open(name, false) {
            // how many rows to read for the first set
            map.forEachIndexed { y, row ->
                val rowData = mutableListOf<String>()
                row.forEachIndexed { x, item ->
                    rowData.add(render(item, x, y))
                }
                writeRow(rowData)
            }
            this.close()
        }
    }

    fun writeAtCondensed(name: String, render: (T, x: Int, y: Int) -> String) {
        val csvWriter2 = CsvWriter()
        csvWriter2.open(name, false) {
            // how many rows to read for the first set
            map.forEachIndexed { y, row ->
                val rowData = mutableListOf<String>()
                row.forEachIndexed { x, item ->
                    if (FramePoint(x, y).onHighway) {
                        rowData.add(render(item, x, y))
                    }
                }
                writeRow(rowData)
            }
            this.close()
        }
    }
}