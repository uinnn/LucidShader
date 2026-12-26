package net.vernearth.shader

/** How much the video card works for the effects. Each one costs less than the next. */
enum class Quality(
  /** From this many blocks away, an effect becomes simple. */
  internal val far: Double,
) {
  /** No effects: the pictures and the shaders stay as they were. */
  MINIMUM(0.0),
  /** Every heavy effect in its simple way. */
  LOW(0.0),
  /** Without the small parts, and simple when not close. */
  MEDIUM(8.0),
  HIGH(16.0),
  /** All that the effect has, simple only when it is small. */
  MAXIMUM(40.0);

  companion object {
    fun of(name: String): Quality? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
  }
}

/** Numbers that the server sends to an effect inside a color: the tint of an item, or the color of a text. */
object Sent {
  /** The time of the game goes around in this many ticks, so an effect that starts now is right for more than 3 minutes. */
  internal const val WINDOW = 4000
  /** In the place of a moment: it was long ago. */
  internal const val PAST = 4095
  internal const val LEVEL_START = 40
  internal const val LEVEL_STEPS = 200

  /** The tint that sends [amount], from 0 to 1, as `level`. */
  fun level(amount: Double): Int = 0xFC0300 or levelPart(amount)

  /** The tint that sends the moment when something started, in ticks of the world (`gameTime`), as `since`. */
  fun moment(tick: Long): Int = 0xFD5000 or momentPart(tick)

  internal fun levelPart(amount: Double) = LEVEL_START + Math.round(amount.coerceIn(0.0, 1.0) * LEVEL_STEPS).toInt()
  // The clock of the players goes from 0 to 24000.
  internal fun momentPart(tick: Long) = Math.floorMod(Math.floorMod(tick, 24000L), WINDOW.toLong()).toInt()
}
