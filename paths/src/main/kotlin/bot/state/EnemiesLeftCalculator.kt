package bot.state

import bot.state.oam.EnemyObjectTypes
import nintaco.api.API
import util.d

class EnemiesLeftCalculator(api: API) {
    val roomKillCount by lazy { api.readCPU(Addresses.More.objectTypeLinkAndRoomKillCounter) and 0xFF }
    val roomObjCount by lazy { api.readCPU(Addresses.More.roomObjectCount) and 0xFF }

    private val roomAllDead: Int by lazy {
        api.readCPU(Addresses.More.allEnemiesDead) and 0xFF
    }

    private val allDeadInDungeon = roomAllDead != 0

    private fun isLivingMonster(type: Int): Boolean =
        type != 0 && type !in EnemyObjectTypes.bubbles && type < EnemyObjectTypes.trap1

    fun livingMonsters(enemies: List<Agent>): Int =
        enemies.filter { isLivingMonster(it.type) }.distinctBy { it.slot }.size

    private fun allEnemiesDeadInDungeon(tolerance: Int, enemies: List<Agent>): Boolean =
        allDeadInDungeon || (tolerance > 0 && livingMonsters(enemies) <= tolerance)

    /**
     * Note: does not work for Lamnola and a few other enemies. use [allDeadInDungeon] unless you want to
     * take into account tolerance
     * @param tolerance leave this many enemies alive and still mark the room as cleared
     * it should include the number of bubbles and zoras, for example
     */
    private fun allEnemiesDeadInOverworld(tolerance: Int): Boolean {
        d { " roomKillCount $roomKillCount roomObjCount $roomObjCount tolerance $tolerance"}
        return roomObjCount == 0 || roomKillCount + tolerance >= roomObjCount
    }

    fun allDead(enemies: List<Agent>, level: Int = 0, tolerance: Int = 0): Boolean =
        if (level == 0) {
            allEnemiesDeadInOverworld(tolerance)
        } else {
            allEnemiesDeadInDungeon(tolerance, enemies)
        }
}