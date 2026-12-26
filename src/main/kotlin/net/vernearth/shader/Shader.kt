package net.vernearth.shader

/** Something wrong in a text. [isWarning] when the effect works all the same. */
data class ShaderProblem(val line: Int, val message: String, val hint: String? = null, val isWarning: Boolean = false)

/**
 * An effect that was written with words, ready to become GLSL.
 * [weight] is what each pixel of it costs to the video card. A pixel that is not of an effect costs almost nothing.
 */
class Shader internal constructor(
  val name: String,
  internal val body: String,
  /** The same in few steps. */
  internal val simple: String,
  /** What moves the letters, only when it is for texts. */
  internal val letters: String,
  val weight: Int,
  /** Can be used in the color of a text. */
  val isForText: Boolean,
  /** Pictures of the pack, such as `minecraft:entity/creeper/creeper`, that have this effect. */
  val paints: List<String>,
  /** Needs the colors of the picture, and not only its light and shadow. */
  internal val needsColors: Boolean,
  /** Lets see through it. */
  val isClear: Boolean,
  /** The color that people remember of it. */
  internal val main: Int,
) {
  private val all = body + simple + letters
  /** Listens to [Sent.level], and shows all of it when nothing was sent. */
  val usesLevel: Boolean get() = "dreamSent.x" in all
  /** Listens to [Sent.moment], and has already ended when nothing was sent. */
  val usesMoment: Boolean get() = "dreamSent.y" in all
  internal val usesFace: Boolean get() = "dreamFace" in all || "dreamSide" in all
  /** Not only how much it looks at the player, that costs less. */
  internal val usesPlace: Boolean get() = "dreamSide" in all || Regex("""dreamFace(?!\.z)""") in all
  internal val shines: Boolean get() = "dreamGlow" in all
  internal val usesHurt: Boolean get() = "dreamHurt" in all
}

class ShaderBook(val shaders: Map<String, Shader>, val problems: List<ShaderProblem>) {

  companion object {
    /** Above this, an effect is told to be heavy. */
    const val HEAVY = 110

    fun isShader(text: String): Boolean = text.lineSequence().map { it.substringBefore('#').trim() }.firstOrNull { it.isNotEmpty() }?.startsWith("shader ") == true

    /** Reads one or more effects. The ones with a mistake are left out, and the others still work. */
    fun read(text: String): ShaderBook {
      val shaders = LinkedHashMap<String, Shader>()
      val problems = ArrayList<ShaderProblem>()
      var now: ShaderReader? = null
      fun close() {
        val reader = now ?: return
        now = null
        if (reader.isBroken) return
        val shader = reader.build()
        if (shader == null) problems += ShaderProblem(reader.line, "the shader ${reader.name} has no effect", "write one below it, such as: fire")
        else if (shaders.putIfAbsent(shader.name, shader) != null) problems += ShaderProblem(reader.line, "the shader ${reader.name} already exists", "change one of the names")
        else if (shader.weight > HEAVY) problems += ShaderProblem(reader.line, "the shader ${reader.name} is heavy: ${shader.weight} of $HEAVY", "take away a cloud, nebula or warp, or use noise instead of cloud", true)
      }
      text.lineSequence().forEachIndexed { index, raw ->
        // `#ff8800` is a color and `# note` is a note
        val line = raw.replace(NOTE, "").trim()
        if (line.isEmpty()) return@forEachIndexed
        val words = split(line)
        if (words[0] == "shader") {
          close()
          val name = words.getOrNull(1).orEmpty()
          now = ShaderReader(name, index + 1)
          if (words.size != 2 || !NAME.matches(name)) {
            problems += ShaderProblem(index + 1, "a shader needs one name, with a-z, 0-9 and _", "shader ember")
            now?.isBroken = true
          }
          return@forEachIndexed
        }
        val reader = now ?: return@forEachIndexed Unit.also { problems += ShaderProblem(index + 1, "the first line must be: shader <name>") }
        try {
          reader.add(line, words)
        } catch (e: ShaderMistake) {
          reader.isBroken = true
          val (message, hint) = e.message!!.split(", did you mean ", limit = 2).let { it[0] to it.getOrNull(1)?.let { word -> "did you mean $word" } }
          problems += ShaderProblem(index + 1, message, hint)
        }
      }
      close()
      return ShaderBook(shaders, problems)
    }

    private val NAME = Regex("[a-z0-9_]+")
    private val NOTE = Regex("""(^|\s)#(?![0-9a-fA-F]{6}\b).*$""")

    /** By spaces, except inside parentheses. */
    internal fun split(line: String): List<String> {
      val out = ArrayList<String>()
      val word = StringBuilder()
      var depth = 0
      for (letter in line) {
        if (letter == '(') depth++
        if (letter == ')') depth--
        if (letter.isWhitespace() && depth <= 0) { if (word.isNotEmpty()) out += word.toString(); word.clear() } else word.append(letter)
      }
      if (word.isNotEmpty()) out += word.toString()
      return out
    }
  }
}

/** The lines of one effect, from the first that is drawn to the last. */
internal class ShaderReader(val name: String, val line: Int) {
  var isBroken = false
  private val body = StringBuilder()
  private val simple = StringBuilder()
  private var main: Int? = null
  private val letters = StringBuilder()
  private val names = LinkedHashSet<String>()
  private val paints = ArrayList<String>()
  private var weight = 0
  private var count = 0
  private var isForText = false
  private var isClear = false
  /** Everything of the picture was already covered, so its colors do not matter any more. */
  private var isCovered = false
  private var needsColors = false

  fun build(): Shader? = if (count == 0) null else Shader(name, body.toString(), simple.toString(), letters.toString(), weight, isForText, paints, needsColors || !isCovered, isClear, main ?: 0xC8C8D8)

  private fun write(text: String, few: String = text) { body.append(text); simple.append(few) }

  fun add(line: String, words: List<String>) {
    val first = words[0]
    ASSIGN.matchEntire(line)?.let { return assign(it.groupValues[1], it.groupValues[2]) }
    when (first) {
      "for" -> {
        if (words.size != 2 || words[1] != "text") throw ShaderMistake("only 'for text' exists: the rest is known by where the effect is used")
        isForText = true
      }
      "paints" -> if (words.size < 2) throw ShaderMistake("say which picture it paints, such as minecraft:entity/creeper/creeper") else paints += words.drop(1)
      in Words.LETTERS -> letter(words)
      else -> effect(Words.ALL[first] ?: throw ShaderMistake("'$first' is not an effect${Formula.near(first, Words.ALL.keys + Words.LETTERS.keys + listOf("for", "paints", "let"))}"), words.drop(1))
    }
  }

  private fun formula(text: String): Glsl {
    val out = Formula.read(text, Formula.VARIABLES.keys + names)
    weight += out.weight
    if (!isCovered && COLORS.containsMatchIn(text)) needsColors = true
    return out
  }

  private fun assign(to: String, source: String) {
    val name = to.removePrefix("let ").trim()
    val value = formula(source).number
    if (to.startsWith("let ")) {
      if (name in Formula.VARIABLES || name in Formula.CONSTANTS || name in Formula.FUNCTIONS) throw ShaderMistake("'$name' already means something, choose another name")
      write(if (names.add(name)) "float v_$name = $value;\n" else "v_$name = $value;\n")
      return
    }
    val target = when (name) {
      "r", "g", "b", "a" -> "c.$name"
      "x", "y" -> "p.$name"
      else -> throw ShaderMistake("'$name' cannot be changed, write: let $name = ...")
    }
    if (name == "a") isClear = true
    if (name in "rgb" && !isCovered) needsColors = true
    write("$target = $value;\n")
    count++
  }

  private fun letter(words: List<String>) {
    var size = 1.5
    var speed = 1.0
    var i = 1
    while (i < words.size) {
      if (words[i] == "speed") speed = number(words.getOrNull(++i), "speed") else size = number(words[i], words[0])
      i++
    }
    isForText = true
    count++
    letters.append("{ float s = t * ${Formula.number(speed)}; ${Words.LETTERS.getValue(words[0]).second.replace("N1", Formula.number(size))} }\n")
  }

  private fun number(word: String?, of: String): Double =
    word?.removeSuffix("%")?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: throw ShaderMistake("$of needs a number${if (word == null) "" else ", not '$word'"}")

  private fun effect(word: Word, rest: List<String>) {
    val colors = ArrayList<Int>()
    val numbers = ArrayList<String>()
    val options = HashMap<String, String>()
    var i = 0
    while (i < rest.size) {
      val part = rest[i++]
      when {
        COLOR.matches(part) -> colors += part.drop(1).toInt(16)
        part in Words.OPTIONS -> options[part] = rest.getOrNull(i++) ?: throw ShaderMistake("'$part' is missing its value: ${Words.OPTIONS[part]}")
        part.startsWith("(") -> numbers += formula(part).number
        part.removeSuffix("%").toDoubleOrNull()?.isFinite() == true -> numbers += Formula.number(part.removeSuffix("%").toDouble())
        part.startsWith("#") -> throw ShaderMistake("'$part' is not a color, write six letters or numbers such as #ff8800")
        else -> throw ShaderMistake("'$part' was not expected here${Formula.near(part, Words.OPTIONS.keys)}")
      }
    }
    if (colors.size > word.colors.size) throw ShaderMistake("this effect takes ${word.colors.size} colors, not ${colors.size}")
    if (numbers.size > word.numbers.size) throw ShaderMistake("this effect takes ${word.numbers.size} numbers, not ${numbers.size}")
    if ("BY" in word.code && "by" !in options) options["by"] = "bright"
    if ("WHEN" in word.code && "when" !in options) throw ShaderMistake("say when, such as: hide when (y % 2 < 1)")
    for (only in listOf("by", "when")) if (only in options && only.uppercase() !in word.code) throw ShaderMistake("'$only' does not work with this effect")

    val size = options["size"]?.let { value(it, "size", 1.0) } ?: "1.0"
    val hue = word.code.contains("dreamHue") || word.code.contains("dreamTurn")
    // Those stay still by default, since they are also used to turn once.
    val speed = options["speed"]?.let { number(it, "speed") } ?: if (hue) 0.0 else 1.0
    val strength = options["strength"]?.let { value(it, "strength", 0.01) }
    val on = options["on"]?.let {
      when (it) {
        "bright" -> "smoothstep(0.42, 0.68, gray)"
        "dark" -> "(1.0 - smoothstep(0.32, 0.58, gray))"
        else -> "clamp(${formula(it).number}, 0.0, 1.0)"
      }
    }
    val glow = options["glow"]?.let { value(it, "glow", 0.01) } ?: Formula.number(word.glow)
    val k = listOfNotNull(strength, on).joinToString(" * ").ifEmpty { "1.0" }
    var code = word.code
    val all = word.numbers.mapIndexed { n, value -> numbers.getOrNull(n) ?: if (value.isNaN()) "(dreamSent.x * 100.0)" else Formula.number(value) }
    var few = word.simple ?: code
    fun change(from: Regex, to: String) { code = code.replace(from) { to }; few = few.replace(from) { to } }
    all.forEachIndexed { n, value -> change(Regex("\\bN${n + 1}\\b"), value) }
    options["by"]?.let { by -> change(Regex("BY"), formula(by).number) }
    options["when"]?.let { by -> change(Regex("WHEN"), formula(by).condition) }

    val changesPlace = word.code.startsWith("p ")
    val isWhole = strength == null && on == null
    if (word.kind != Word.Kind.COVER && !changesPlace && "c.rgb" in word.code && !isCovered) needsColors = true
    if (word.kind == Word.Kind.LIGHT && !isCovered) needsColors = true
    if (word.kind == Word.Kind.COVER && !isWhole && !isCovered) needsColors = true
    if (word.kind == Word.Kind.COVER && isWhole) isCovered = true
    if ("c.a" in word.code) isClear = true

    write("{\n")
    word.colors.forEachIndexed { n, usual -> write("const vec3 ${"ABD"[n]} = ${rgb(colors.getOrElse(n) { usual })};\n") }
    write("vec2 q = p / max($size, 0.01); float s = t * ${Formula.number(speed)}, k = $k;\n")
    // Where nothing would be seen, nothing is worked out.
    if (on != null) write("if (k > 0.004) {\n")
    when (word.kind) {
      Word.Kind.COVER -> "c.rgb = mix(c.rgb, n, k); dreamGlow = mix(dreamGlow, $glow, k);\n".let { after -> write("vec3 n; $code\n$after", "vec3 n; $few\n$after") }
      Word.Kind.LIGHT -> "n *= k; c.rgb += n; dreamGlow = max(dreamGlow, $glow * clamp(max(n.r, max(n.g, n.b)), 0.0, 1.0));\n".let { after -> write("vec3 n; $code\n$after", "vec3 n; $few\n$after") }
      Word.Kind.CHANGE -> write("$code\n${if ("glow" in options) "dreamGlow = max(dreamGlow, $glow * k);\n" else ""}", "$few\n${if ("glow" in options) "dreamGlow = max(dreamGlow, $glow * k);\n" else ""}")
    }
    if (on != null) write("}\n")
    write("}\n")
    if (main == null && word.kind != Word.Kind.CHANGE && word.colors.isNotEmpty())
      main = word.colors.indices.map { colors.getOrElse(it) { n -> word.colors[n] } }.maxBy { color -> (0..16 step 8).map { color shr it and 255 }.let { it.max() * 2 - it.min() } }
    weight += word.weight + 2
    count++
  }

  private fun value(text: String, of: String, scale: Double): String =
    if (text.startsWith("(")) formula(text).number.let { if (scale == 1.0) it else "($it * ${Formula.number(scale)})" } else Formula.number(number(text, of) * scale)

  private fun rgb(color: Int) = "vec3(${listOf(color shr 16 and 255, color shr 8 and 255, color and 255).joinToString(", ") { Formula.number(it / 255.0) }})"

  private companion object {
    val ASSIGN = Regex("""(let\s+[a-z_][a-z0-9_]*|[a-z]+)\s*=(?!=)\s*(.+)""")
    val COLOR = Regex("#[0-9a-fA-F]{6}")
    val COLORS = Regex("""(?<![\w.])[rgb](?!\w)""")
  }
}
