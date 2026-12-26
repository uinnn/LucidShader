package net.vernearth.shader

/** What the game draws with each of its programs. */
enum class Surface(internal val files: List<String>) {
  ITEM(listOf("core/item.fsh", "core/item.vsh")),
  MOB(listOf("core/entity.fsh", "core/entity.vsh")),
  TEXT(listOf("core/text.fsh", "core/text.vsh")),
  SCREEN(listOf("core/position_tex_color.fsh", "core/position_tex_color.vsh")),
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

  /** The colors that mean an effect in a text: only one, or many when a number goes in them. */
  private class Range(val red: Int, val green: IntRange, val blue: IntRange, val near: Int) {
    fun meets(o: Range): Boolean {
      val space = maxOf(near, o.near)
      return kotlin.math.abs(red - o.red) <= space && green.first <= o.green.last + space && o.green.first <= green.last + space && blue.first <= o.blue.last + space && o.blue.first <= blue.last + space
    }
  }
  private val ranges = ArrayList<Range>()

  init {
    shaders.values.filter { it.isForText }.forEach { shader ->
      var seed = shader.name.hashCode()
      var tries = 0
      // Close to the color of the effect, for who does not have it. Never dark, so it is not taken for the shadow of another.
      fun part(shift: Int): Int {
        seed = seed * 1103515245 + 12345
        val wide = 6 + tries / 4
        return ((shader.main shr shift and 255) + Math.floorMod(seed ushr 16, wide * 2 + 1) - wide).coerceIn(72, 251)
      }
      do {
        val (red, green, blue) = Triple(part(16), part(8), part(0))
        val range = when {
          shader.usesMoment -> Range(red, (green and 240)..(green or 15), 0..255, 0)
          shader.usesLevel -> Range(red, green..green, Sent.LEVEL_START..Sent.LEVEL_START + Sent.LEVEL_STEPS, 0)
          else -> Range(red, green..green, blue..blue, 8)
        }
        tries++
        val isFree = ranges.none(range::meets)
        if (isFree) {
          ranges += range
          textColors[shader.name] = (red shl 16) or (range.green.first shl 8) or range.blue.first
        }
      } while (!isFree)
      use(Surface.TEXT, shader.name)
    }
  }

  /**
   * The color that a text must have, exactly, to be drawn with this effect. It is always the same for the same name.
   * With [Shader.usesLevel] or [Shader.usesMoment] the numbers go inside it, and the text must have no shadow.
   */
  fun textColor(name: String, level: Double? = null, moment: Long? = null): Int? {
    val color = textColors[name] ?: return null
    val shader = shaders.getValue(name)
    return when {
      shader.usesMoment -> color or (moment?.let(Sent::momentPart) ?: Sent.PAST)
      shader.usesLevel -> color - Sent.LEVEL_START + Sent.levelPart(level ?: 1.0)
      else -> color
    }
  }

  val textColorsByName: Map<String, Int> get() = textColors.keys.associateWith { textColor(it)!! }

  /** Some picture is of blocks, and the game keeps smaller copies of those, with the colors mixed. */
  private var isMixed = false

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
    if (Surface.BLOCK in surfaces) isMixed = true
    return out
  }

  /**
   * The picture with the effect in the empty pixels beside its drawing, as an outline. It is cut where the drawing touches the border of the picture.
   * Null when there is no space for one more, or the effect does not exist.
   */
  fun paintAround(name: String, surfaces: Set<Surface>, pixels: IntArray, width: Int): IntArray? {
    fun isDrawn(x: Int, y: Int) = x in 0 until width && y in 0 until pixels.size / width && pixels[y * width + x] ushr 24 > 1
    val around = pixels.indices.filterTo(HashSet()) { at ->
      val x = at % width
      val y = at / width
      !isDrawn(x, y) && (isDrawn(x - 1, y) || isDrawn(x + 1, y) || isDrawn(x, y - 1) || isDrawn(x, y + 1))
    }
    val light = pixels.copyOf()
    around.forEach { light[it] = -1 }
    return paint(name, surfaces, light) { it in around }
  }

  private fun free(shader: Shader, colors: LinkedHashSet<Int>?): Int? =
    rows.indices.firstOrNull { rows[it] == null && it !in TAKEN }?.also { rows[it] = Row(shader, colors) }

  private fun light(color: Int) = ((color shr 16 and 255) * 0.3f + (color shr 8 and 255) * 0.59f + (color and 255) * 0.11f) / 255f

  val surfaces: Set<Surface> get() = used.keys

  /**
   * The shaders of the pack with the effects inside, by path (`core/item.fsh`). Only the programs that draw some effect are written.
   * With [Quality.MINIMUM] there are no effects, only what hides the numbers inside colors, and the pictures must be the ones from before [paint].
   * [base] gives the one that the pack already has, or null for the one of the game.
   */
  fun write(quality: Quality = Quality.MAXIMUM, base: (path: String) -> String? = { null }): Map<String, String> {
    if (quality == Quality.MINIMUM) return plain(base)
    val out = LinkedHashMap<String, String>()
    used.forEach { (surface, names) ->
      val files = surface.files.associateWith { path ->
        (base(path) ?: original(path)!!).replace("\r\n", "\n")
      }
      files.values.forEach { if ("dreamMark" in it) throw ShaderMistake("the shaders of the pack already have effects inside") }
      val mine = names.map(shaders::getValue)
      val texts = names.filter { it in textColors }.map { Places.Text(ids.getValue(it), textColors.getValue(it), shaders.getValue(it)) }
      val isTwoWays = quality != Quality.LOW && mine.any { it.simple != it.body }
      // A program that the effects did not need to change is not written.
      out += Places(surface, files, code(names, quality), mine, isMixed, quality.far.takeIf { isTwoWays }).write(texts).filter { it.value != files[it.key] }
    }
    return out
  }

  /** Without effects, the color that tells how much of one there is must still not be seen on the models. */
  private fun plain(base: (path: String) -> String?): Map<String, String> {
    if (used[Surface.ITEM].orEmpty().none { shaders.getValue(it).usesLevel }) return emptyMap()
    val path = "core/item.vsh"
    val source = (base(path) ?: original(path)!!).replace("\r\n", "\n")
    val place = "    texCoord0 = UV0;\n"
    if (place !in source) throw ShaderMistake("$path has another way of drawing, and the effects do not know it")
    return mapOf(path to source.replaceFirst(place, place + "    ivec3 dreamColor = ivec3(round(Color.rgb * 255.0));\n" +
      "    if (dreamColor.r == 252 && dreamColor.g == 3 && dreamColor.b >= ${Sent.LEVEL_START} && dreamColor.b <= ${Sent.LEVEL_START + Sent.LEVEL_STEPS})\n" +
      "        vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, vec4(1.0, 1.0, 1.0, Color.a));\n"))
  }

  /** `dreamMark` tells if a pixel is of an effect and `dreamRun` draws it. */
  private fun code(names: Set<String>, quality: Quality): String = buildString {
    append("#define DREAM_LEVEL ${quality.ordinal}\n").append(Words.TOOLS)
    if (names.any { shaders.getValue(it).usesFace }) append(SIDE)
    val mine = rows.indices.filter { rows[it]?.shader?.name in names }
    val colored = mine.filter { rows[it]!!.colors != null }
    // Close together, so the list is short.
    if (colored.isNotEmpty()) append("const int dreamColors[${colored.size * SHADES}] = int[${colored.size * SHADES}](${colored.flatMap { row -> rows[row]!!.colors!!.toList().let { all -> List(SHADES) { all.getOrElse(it) { 0 } } } }.joinToString(",")});\n")
    // Of each row, the effect and where its colors are.
    val last = mine.maxOrNull() ?: 0
    append("const int dreamRows[${last + 1}] = int[${last + 1}](${(0..last).joinToString(",") { row -> if (row in mine) "${ids.getValue(rows[row]!!.shader.name) or (colored.indexOf(row) + 1 shl 12)}" else "0" }});\n")
    append("int dreamMark(ivec4 m) { return (m.g & 240) != $GREEN || m.a != 255 || m.b != ((m.r * $BY_RED + m.g * $BY_GREEN + $BY_ALL) & 255) ? -1 : ((m.g & 15) << 8) | m.r; }\n")
    for (name in names) {
      append(function(shaders.getValue(name), quality))
    }
    append("vec4 dreamRun(int id, vec2 p, vec4 c, float t, vec3 w) {\nswitch (id) {\n")
    names.forEach { append("case ${ids.getValue(it)}: return dream_$it(p, c, t, w);\n") }
    append("}\nreturn c;\n}\n")
    append("vec4 dreamPixel(int mark, vec2 p, float t, vec3 w) {\nint shade = mark & 31, row = dreamRows[min(mark >> 5, $last)];\n")
    append("vec3 c = vec3(float(shade) / 31.0);\n")
    if (colored.isNotEmpty()) append("if (row >= 4096) { int v = dreamColors[((row >> 12) - 1) * 32 + shade]; c = vec3(ivec3(v >> 16, v >> 8, v) & 255) / 255.0; }\n")
    append("return dreamRun(row & 4095, p, vec4(c, 1.0), t, w);\n}\n")
  }

  companion object {
    private const val SIDE = "float dreamSide() { vec2 e = min(dreamFace.xy, 1.0 - dreamFace.xy); return min(e.x, e.y); }\n"

    private fun function(shader: Shader, quality: Quality): String = buildString {
      append("vec4 dream_${shader.name}(vec2 p, vec4 c, float t, vec3 w) {\nfloat gray = dot(c.rgb, vec3(0.3, 0.59, 0.11));\n")
      when {
        quality == Quality.LOW -> append(shader.simple)
        shader.simple == shader.body -> append(shader.body)
        else -> append("if (dreamNear) {\n").append(shader.body).append("} else {\n").append(shader.simple).append("}\n")
      }
      append("return c;\n}\n")
    }

    /**
     * One effect alone, for a page or a tool that draws it outside the game: `vec4 dream_name(vec2 pixel, vec4 color, float seconds, vec3 world)`.
     * Before it, the program must have `vec3 dreamFace` (the place in the picture, from 0 to 1, and how much it looks at who sees it) and
     * `vec3 dreamSent` (the level, the seconds since it started, 0).
     */
    fun alone(shader: Shader, quality: Quality = Quality.HIGH): String = "#define DREAM_LEVEL ${quality.ordinal}\n${Words.TOOLS}$SIDE${function(shader, quality)}"

    /** The program of the game, as it is without any pack. Null when effects never change it. */
    fun original(path: String): String? = ShaderPack::class.java.getResource("/vernearth-shaders/$GAME/${path.substringAfter('/')}")?.readText()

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
