package bot.state

import nintaco.api.API

/**
 * usage notes
 * How the code reads it	Byte	Count	Examples
 * Random, X	$0018 + slot	33	Red shooter’s shoot check, item-drop chance, Zol/Gel wait, Peahat/Ghini/Moldorm flight decisions
 * Random+1, X	$0019 + slot	17	Walker turning (the turn-rate check for Moblins, Goriyas etc.), Tektite jumps, Keese and Gleeok head flight, Red Leever, Manhandla, Lamnola, Armos/Flying Ghini spawn
 * Fixed byte	Random+1, +2, +5, +10, or Random itself	8	Chase timer, money-game cave, Moldorm setup
 * Random, Y	varies	2	Picking a random spawn tile, looping through bytes
 *
 * So the Random+1, X pattern means an enemy’s turning decision uses the same byte as the next slot’s own decisions. On a given frame, the Moblin in slot 3 decides whether to turn with byte $001C, and the enemy in slot 4 decides whether to shoot with that same byte $001C. That’s harmless in the game, but it matters for prediction: you have to know which pattern a decision uses.
 */
class RandomPredictor(val current: RandomSnapshot) {

    fun next(): RandomSnapshot = step(current)

    fun future(): Sequence<RandomSnapshot> = generateSequence(step(current)) { step(it) }

    fun at(framesAhead: Int): RandomSnapshot {
        var s = current
        repeat(framesAhead) { s = step(s) }
        return s
    }

    fun upcoming(frames: Int): List<RandomSnapshot> = future().take(frames).toList()

    fun advance(frames: Int): RandomPredictor = RandomPredictor(at(frames))

    fun firstFrame(index: Int, maxFrames: Int, predicate: (Int) -> Boolean): Int? =
        future().take(maxFrames)
            .indexOfFirst { predicate(it[index]) }
            .takeIf { it >= 0 }
            ?.plus(1)

    companion object {
        fun step(snapshot: RandomSnapshot): RandomSnapshot {
            val bytes = snapshot.bytes()
            var carry = ((bytes[0] xor bytes[1]) and 0x02) != 0
            for (i in bytes.indices) {
                val out = (bytes[i] and 0x01) != 0
                bytes[i] = (bytes[i] shr 1) or (if (carry) 0x80 else 0)
                carry = out
            }
            return RandomSnapshot(bytes)
        }

        fun read(api: API): RandomPredictor = RandomPredictor(RandomSnapshot.read(api))
    }
}