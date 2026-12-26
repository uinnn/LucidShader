package net.vernearth.shader

/** What the game draws with each of its programs. */
enum class Surface(internal val files: List<String>) {
  ITEM(listOf("core/item.fsh")),
  MOB(listOf("core/entity.fsh")),
  TEXT(listOf("core/text.fsh", "core/text.vsh")),
  SCREEN(listOf("core/position_tex_color.fsh")),
  BLOCK(listOf("core/terrain.fsh", "core/terrain.vsh"));

  companion object {
    /** Where the picture of a `path` such as `entity/creeper/creeper` is drawn. */
    fun of(path: String): Set<Surface> = when (path.substringBefore('/')) {
      "entity" -> setOf(MOB)
      "block" -> setOf(BLOCK, ITEM)
      "font", "glyph" -> setOf(TEXT)
      "misc", "gui" -> setOf(SCREEN)
      else -> setOf(ITEM)
    }
  }
}

/**
 * Puts effects in a pack. First [paint] each picture, then [write] the shaders, which have only what was used.
 *
 * Each pixel says its effect with a color that no picture has, and that color also tells how the pixel was: how bright, or which of 32 colors.
 * So the picture stays opaque, and the pixels of everything else only pay for one comparison.
 */
class ShaderPack(private val shaders: Map<String, Shader>) {

  private class Row(val shader: Shader, val colors: LinkedHashSet<Int>?)

  private val rows = arrayOfNulls<Row>(ROWS)
  private val used = java.util.EnumMap<Surface, LinkedHashSet<String>>(Surface::class.java)
  private val ids = shaders.keys.withIndex().associate { it.value to it.index }
  private val textColors = LinkedHashMap<String, Int>()

  init {
    shaders.values.filter { it.isForText }.forEach { shader ->
      var seed = shader.name.hashCode()
      var color: Int
      do {
        seed = seed * 1103515245 + 12345
        val mix = seed xor (seed ushr 15)
        // Never dark, so it is not taken for the shadow of another.
        color = (72 + (mix and 127) shl 16) or (72 + (mix shr 7 and 127) shl 8) or (72 + (mix shr 14 and 127))
      } while (textColors.values.any { near(it, color) })
      textColors[shader.name] = color
      use(Surface.TEXT, shader.name)
    }
  }

  private fun near(a: Int, b: Int) = (0..16 step 8).all { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) < 9 }

  /** The color that a text must have, exactly, to be drawn with this effect. It is always the same for the same name. */
  fun textColor(name: String): Int? = textColors[name]

  val textColorsByName: Map<String, Int> get() = textColors

  private fun use(surface: Surface, name: String) { used.getOrPut(surface) { LinkedHashSet() } += name }

  /**
   * The picture with its opaque pixels marked, as ARGB. [part] chooses some of them.
   * Null when there is no space for one more, or the effect does not exist.
   */
  fun paint(name: String, surfaces: Set<Surface>, pixels: IntArray, part: (index: Int) -> Boolean = { true }): IntArray? {
    val shader = shaders[name] ?: return null
    val marked = pixels.indices.filter { pixels[it] ushr 24 == 255 && part(it) }
    val out = pixels.copyOf()
    if (marked.isEmpty()) return out
    if (shader.needsColors) {
      val to = Palette.reduce(marked.map { pixels[it] and 0xFFFFFF }, SHADES)
      val colors = to.values.toSortedSet()
      val row = rows.indices.firstOrNull { i -> rows[i]?.let { it.shader === shader && (it.colors!! + colors).size <= SHADES } == true } ?: free(shader, LinkedHashSet()) ?: return null
      val palette = rows[row]!!.colors!!.also { it += colors }.toList()
      val places = palette.withIndex().associate { it.value to it.index }
      marked.forEach { out[it] = mark(row * SHADES + places.getValue(to.getValue(pixels[it] and 0xFFFFFF))) }
    } else {
      val row = rows.indices.firstOrNull { rows[it]?.shader === shader } ?: free(shader, null) ?: return null
      marked.forEach { out[it] = mark(row * SHADES + Math.round(light(pixels[it]) * (SHADES - 1))) }
    }
    // The game only mixes with what is behind the pictures that have a pixel that is not whole. This one is too faint to be drawn.
    if (shader.isClear) (out.indices.firstOrNull { out[it] ushr 24 == 0 } ?: pixels.indices.last()).let { if (out[it] ushr 24 == 0) out[it] = 0x01000000 }
    surfaces.forEach { use(it, name) }
    return out
  }

  private fun free(shader: Shader, colors: LinkedHashSet<Int>?): Int? =
    rows.indices.firstOrNull { rows[it] == null && it !in TAKEN }?.also { rows[it] = Row(shader, colors) }

  private fun light(color: Int) = ((color shr 16 and 255) * 0.3f + (color shr 8 and 255) * 0.59f + (color and 255) * 0.11f) / 255f

  val surfaces: Set<Surface> get() = used.keys

  /**
   * The shaders of the pack with the effects inside, by path (`core/item.fsh`). Only the programs that draw some effect are written.
   * [base] gives the one that the pack already has, or null for the one of the game.
   */
  fun write(base: (path: String) -> String? = { null }): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    used.forEach { (surface, names) ->
      val files = surface.files.associateWith { path ->
        (base(path) ?: ShaderPack::class.java.getResource("/vernearth-shaders/$GAME/${path.substringAfter('/')}")!!.readText()).replace("\r\n", "\n")
      }
      files.values.forEach { if ("dreamMark" in it) throw ShaderMistake("the shaders of the pack already have effects inside") }
      out += Places(surface, files, code(names)).write(names.filter { it in textColors }.map { ids.getValue(it) to textColors.getValue(it) }, names.joinToString("") { name -> shaders.getValue(name).letters.takeIf { it.isNotEmpty() }?.let { "if (dreamText == ${ids.getValue(name) + 1} || dreamText == ${-1 - ids.getValue(name)}) $it" }.orEmpty() })
    }
    return out
  }

  /** `dreamMark` tells if a pixel is of an effect and `dreamRun` draws it. */
  private fun code(names: Set<String>): String = buildString {
    append(Words.TOOLS)
    val mine = rows.indices.filter { rows[it]?.shader?.name in names }
    val colored = mine.filter { rows[it]!!.colors != null }
    // Close together, so the list is short.
    if (colored.isNotEmpty()) append("const int dreamColors[${colored.size * SHADES}] = int[${colored.size * SHADES}](${colored.flatMap { row -> rows[row]!!.colors!!.toList().let { all -> List(SHADES) { all.getOrElse(it) { 0 } } } }.joinToString(",")});\n")
    append("int dreamMark(ivec4 m) { return (m.g & 240) != $GREEN || m.a != 255 || m.b != ((m.r * $BY_RED + m.g * $BY_GREEN + $BY_ALL) & 255) ? -1 : ((m.g & 15) << 8) | m.r; }\n")
    for (name in names) {
      append("vec4 dream_$name(vec2 p, vec4 c, float t, vec3 w, float side) {\nfloat gray = dot(c.rgb, vec3(0.3, 0.59, 0.11));\n")
      append(shaders.getValue(name).body).append("return c;\n}\n")
    }
    append("vec4 dreamRun(int id, vec2 p, vec4 c, float t, vec3 w, float side) {\n")
    names.forEachIndexed { i, name -> append(if (i == names.size - 1) "" else "if (id == ${ids.getValue(name)}) ").append("return dream_$name(p, c, t, w, side);\n") }
    append("}\n")
    append("vec4 dreamPixel(int mark, vec2 p, float t, vec3 w, float side) {\nint row = mark >> 5, shade = mark & 31, id = 0, at = -1;\n")
    mine.forEachIndexed { i, row -> append(if (i > 0) "else " else "").append("if (row == $row) { id = ${ids.getValue(rows[row]!!.shader.name)}; at = ${colored.indexOf(row)}; }\n") }
    append("vec3 c = vec3(float(shade) / 31.0);\n")
    if (colored.isNotEmpty()) append("if (at >= 0) { int v = dreamColors[at * 32 + shade]; c = vec3(ivec3(v >> 16, v >> 8, v) & 255) / 255.0; }\n")
    append("return dreamRun(id, p, vec4(c, 1.0), t, w, side);\n}\n")
  }

  companion object {
    const val GAME = "26.3"
    internal const val SHADES = 32
    internal const val ROWS = 128
    // Colors that neither the game nor the pack of Vernearth use, apart from the ones in TAKEN (looked for on 2026-12-26).
    private const val GREEN = 240
    private const val BY_RED = 111
    private const val BY_GREEN = 195
    private const val BY_ALL = 148
    private val TAKEN = setOf(23, 39, 43, 47, 79, 87, 95, 111, 119, 125, 127)

    internal fun mark(value: Int): Int {
      val red = value and 255
      val green = GREEN or (value shr 8)
      return (255 shl 24) or (red shl 16) or (green shl 8) or (red * BY_RED + green * BY_GREEN + BY_ALL and 255)
    }

    /** The value of a marked pixel, or null. */
    internal fun unmark(color: Int): Int? {
      val value = (color shr 8 and 15 shl 8) or (color shr 16 and 255)
      return value.takeIf { mark(it) == color }
    }
  }
}

/** Few colors in the place of many, each one the middle of the ones that look like it. */
internal object Palette {
  fun reduce(colors: List<Int>, most: Int): Map<Int, Int> {
    val counts = HashMap<Int, Int>()
    colors.forEach { counts.merge(it, 1, Int::plus) }
    if (counts.size <= most) return counts.keys.associateWith { it }
    val boxes = arrayListOf(counts.keys.sorted())
    fun part(color: Int, channel: Int) = color shr channel and 255
    fun width(box: List<Int>, channel: Int) = box.maxOf { part(it, channel) } - box.minOf { part(it, channel) }
    while (boxes.size < most) {
      val box = boxes.filter { it.size > 1 }.maxByOrNull { box -> (0..16 step 8).maxOf { width(box, it) } } ?: break
      val channel = (0..16 step 8).maxBy { width(box, it) }
      val sorted = box.sortedBy { part(it, channel) }
      boxes.remove(box)
      boxes += sorted.subList(0, sorted.size / 2)
      boxes += sorted.subList(sorted.size / 2, sorted.size)
    }
    return boxes.flatMap { box ->
      val total = box.sumOf { counts.getValue(it) }
      val middle = (0..16 step 8).fold(0) { out, channel -> out or (box.sumOf { part(it, channel) * counts.getValue(it) } / total shl channel) }
      box.map { it to middle }
    }.toMap()
  }
}
