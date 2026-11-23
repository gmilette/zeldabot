package bot.state

import nintaco.api.API

class MoneyGame(api: API) {
// in any money cave, if it is the money cave then pick the winning amount
    private val CAVE_FLAGS = 0x0413

    fun isMoneyGameCave(api: API): Boolean =
        api.readCPU(CAVE_FLAGS) and 0x20 != 0

    fun moneyGameWinningOption(api: API): Int? {
        if (!isMoneyGameCave(api)) return null
        return (0..2).firstOrNull { i ->
            val amount = api.readCPU(Addresses.More.moneyGameAmounts + i) and 0xFF
            amount == 20 || amount == 50
        }
    }
}

