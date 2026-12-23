package bot.state

enum class ItemMenuPhase {
    Closed, Moving, Open;

    companion object {
        private const val OPEN_IN_LEVEL = 7
        // the overworld menu has one more step while it opens
        private const val OPEN_IN_OVERWORLD = 8

        fun of(itemMenu: Int, isOverworld: Boolean): ItemMenuPhase = when (itemMenu) {
            0 -> Closed
            if (isOverworld) OPEN_IN_OVERWORLD else OPEN_IN_LEVEL -> Open
            else -> Moving
        }
    }
}
