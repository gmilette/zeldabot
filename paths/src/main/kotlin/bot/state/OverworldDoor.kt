package bot.state

/** remembers the last cave, shop or level entrance link used, so that he does not walk back in when he moves on */
class OverworldDoor {
    private var room: MapLoc = -1
    private var point: FramePoint? = null

    fun update(gameMode: Int, room: MapLoc, link: FramePoint) {
        if (gameMode == ENTERING) {
            this.room = room
            point = link
        }
    }

    fun inRoom(room: MapLoc): FramePoint? = point.takeIf { this.room == room }

    private companion object {
        const val ENTERING = 16
    }
}
