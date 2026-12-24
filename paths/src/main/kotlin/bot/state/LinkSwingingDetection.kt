package bot.state

import nintaco.api.API

object LinkSwingingDetection {
    fun attacking(linkState: Int, swordState: Int): Boolean =
        linkState != 0 || swordState != 0

    // in its last two states the sword is only put away, the game lets link walk but not swing again
    internal fun canWalkAgain(linkState: Int, swordState: Int): Boolean =
        linkState == 0 && (swordState and 0x0F) in 4..5

    fun notAttacking(api: API): Boolean {
        val attacking = api.readCPU(Addresses.linkDoingAnAttack)
        val sword = api.readCPU(Addresses.More.swordState)
        return (attacking == 0 && sword == 0)
    }
}