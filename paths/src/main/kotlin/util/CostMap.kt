package util

import bot.state.FramePoint
import bot.state.map.MapConstants

class CostMap(
    val map: List<IntArray>
) {
    val maxX: Int
        get() = map[0].size

    val maxY: Int
        get() = map.size

    fun copy(): CostMap {
        return CostMap(map.map { it.copyOf() })
    }

//    class Builder<T>(
//        private val buildMap: MutableList<MutableList<T>> = mutableListOf()
//    ) {
//        fun add(numRows: Int, sizeOfRow: Int, value: T): Builder<T> {
//            val empty = mutableListOf<T>()
//            repeat(sizeOfRow) {
//                empty.add(value)
//            }
//
//            repeat(numRows) {
//                buildMap.add(empty)
//            }
//
//            return this
//        }
//
//        fun build(): CostMap<T> =
//            CostMap(buildMap)
//    }

    val empty: Boolean
        get() = map.isEmpty() || map.size == 1

//    fun <V> map(transform: (Int) -> Int): CostMap {
//        // change to values
//        return CostMap(map.map { it.map { toT -> transform(toT) }.toMutableList() })
//    }
//
//    fun <V> mapXy(transform: (Int, Int) -> Int): CostMap {
//        // change to values
//        return CostMap(map.mapIndexed { x, r -> r.mapIndexed { y, c -> transform(x, y) }.toMutableList() })
//    }

    inline fun mapXyCurrent(transform: (Int, Int, Int) -> Int) {
        map.forEachIndexed { yIndex, row ->
            row.forEachIndexed { xIndex, current ->
                val newVal = transform(xIndex, yIndex, current)
                map[yIndex][xIndex] = newVal
            }
        }
    }

    fun apply(transform: (Int, Int, Int) -> Unit) {
        // change to values
        map.mapIndexed { x, r -> r.mapIndexed { y, c -> transform(x, y, c) } }
    }

    fun set(point: FramePoint, newVal: Int) {
        try {
            map[point.y][point.x] = newVal
        } catch (e: IndexOutOfBoundsException) {
            // just ignore this for now
        }
    }

    fun modifyTo(point: FramePoint, size: Int = 16, newVal: Int) {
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

    fun get(point: FramePoint): Int =
        get(point.x, point.y)

    fun getOr(point: FramePoint, default: Int): Int =
        getOr(point.x, point.y, default)

    fun get(x: Int, y: Int): Int =
        map[(y).coerceIn(0, MapConstants.MAX_Y)][x.coerceIn(
            0, MapConstants
                .MAX_X
        )]

    fun getOr(x: Int, y: Int, default: Int): Int = try {
        map[(y).coerceIn(0, MapConstants.MAX_Y)][x.coerceIn(
            0, MapConstants
                .MAX_X
        )]
    } catch (e: IndexOutOfBoundsException) {
        default
    }
}