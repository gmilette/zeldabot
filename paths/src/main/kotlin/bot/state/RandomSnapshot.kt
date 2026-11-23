package bot.state

import nintaco.api.API

class RandomSnapshot(bytes: IntArray) {

    private val state: IntArray = bytes.copyOf(SIZE).map { it and 0xFF }.toIntArray()

    operator fun get(index: Int): Int = state[index]

    fun slotByte(slot: Int): Int = state[slot]

    fun slotNextByte(slot: Int): Int = state[slot + 1]

    fun bytes(): IntArray = state.copyOf()

    override fun equals(other: Any?): Boolean =
        other is RandomSnapshot && state.contentEquals(other.state)

    override fun hashCode(): Int = state.contentHashCode()

    override fun toString(): String = state.joinToString(" ") { "%02X".format(it) }

    companion object {
        const val SIZE = 13

        fun read(api: API): RandomSnapshot =
            RandomSnapshot(IntArray(SIZE) { api.readCPU(Addresses.More.rngBase + it) and 0xFF })
    }
}