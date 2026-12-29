package net.vernearth.shader

import java.nio.file.Files
import java.nio.file.Path

/** What the tests share: every word, and the shaders of the game when somebody gave their folder. */
object Game {
  val folder: Path? = System.getProperty("game")?.let(Path::of)
  val others: Path? = System.getProperty("others")?.let(Path::of)

  /** A whole pack, already made, to check the way it gets to the players. */
  val pack: Path? = System.getProperty("pack")?.let(Path::of)

  private val EXTRA = mapOf("hide" to "hide when (y % 4 < 1)", "ramp" to "ramp by (cloud(x * 0.3, y * 0.3 + t))", "hue" to "hue speed 2", "turn" to "turn 30 speed 1\nplasma", "move" to "move 3 1\nplasma", "warp" to "warp 6\nplasma", "pixels" to "pixels 3\nplasma")
  val words: Map<String, String> = Words.ALL.keys.associateWith { EXTRA[it] ?: it } + Words.LETTERS.keys.associateWith { "$it\nfire" } + mapOf(
    "own" to "let heat = noise(x * 0.4, y * 0.4 - t * 3) + (wx + wy + wz) * 0.01\nr = heat ^ 2 * 1.4\ng = if(heat > 0.5 && bright < 0.9, heat, 0)\nb = angle(x, y) * 0.1 + side\na = 1 - 0.3 * wave(t)\nstars 4 on (1 - heat) strength (50 + 50 * wave(t))",
    "blend" to "water strength 60 on dark\nshine #ffe0a0 20 speed 0.5 on bright glow 30\ncontrast 120",
  )
  val book = ShaderBook.read(words.entries.joinToString("\n") { "shader ${it.key}\nfor text\n${it.value}" })

  /** For `write`: the program as the game has it. */
  fun core(path: String): String? = folder?.resolve(path)?.let(Files::readString)

  fun included(source: String): String {
    var out = source
    repeat(4) { out = Regex("#include <minecraft:([^>]+)>").replace(out) { Regex.escapeReplacement(Files.readString(folder!!.resolve("include/${it.groupValues[1]}"))).replace("\\", "") } }
    return out
  }
}
