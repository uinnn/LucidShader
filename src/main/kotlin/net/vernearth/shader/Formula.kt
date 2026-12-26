package net.vernearth.shader

import java.util.Locale

/** A mistake in what somebody wrote, said in a way that helps to fix it. */
class ShaderMistake(message: String) : Exception(message)

/** A formula written as GLSL. [weight] tells how much work it gives to the video card. */
internal class Glsl(val code: String, val isCondition: Boolean, val weight: Int) {
  val number: String get() = if (isCondition) "float($code)" else code
  val condition: String get() = if (isCondition) code else "($code != 0.0)"
}

/** Turns `noise(x, y + t) * 0.5` into GLSL. All is a number or a condition, so what comes out always compiles. */
internal class FormulaReader(source: String, private val names: Set<String>) {

  private val tokens = TOKEN.findAll(source).map { it.value }.filter { it.isNotBlank() }.toList()
  private var at = 0
  private var weight = 0

  fun read(): Glsl {
    if (tokens.isEmpty()) throw ShaderMistake("a formula is missing")
    val out = choice()
    if (at < tokens.size) throw ShaderMistake("'${tokens[at]}' was not expected in the formula")
    return Glsl(out.code, out.isCondition, weight)
  }

  private class Part(val code: String, val isCondition: Boolean) {
    val number get() = if (isCondition) "float($code)" else code
    val condition get() = if (isCondition) code else "($code != 0.0)"
  }

  private fun next(vararg wanted: String): String? = tokens.getOrNull(at)?.takeIf { it in wanted }?.also { at++ }

  private fun need(token: String) { next(token) ?: throw ShaderMistake("'$token' is missing in the formula" + (tokens.getOrNull(at)?.let { ", before '$it'" } ?: "")) }

  private fun choice(): Part {
    val test = join(0)
    next("?") ?: return test
    val yes = choice()
    need(":")
    return Part("(${test.condition} ? ${yes.number} : ${choice().number})", false)
  }

  /** From what is read last to what is read first. */
  private fun join(level: Int): Part {
    if (level == LEVELS.size) return power()
    var left = join(level + 1)
    while (true) {
      val sign = next(*LEVELS[level]) ?: return left
      val right = join(level + 1)
      weight++
      left = when (sign) {
        "&&", "||" -> Part("(${left.condition} $sign ${right.condition})", true)
        "<", ">", "<=", ">=", "==", "!=" -> Part("(${left.number} $sign ${right.number})", true)
        "%" -> Part("mod(${left.number}, ${right.number})", false)
        else -> Part("(${left.number} $sign ${right.number})", false)
      }
    }
  }

  private fun power(): Part {
    val base = single()
    next("^") ?: return base
    weight += 2
    return Part("pow(max(${base.number}, 0.0), ${power().number})", false)
  }

  private fun single(): Part {
    val token = tokens.getOrNull(at++) ?: throw ShaderMistake("the formula ends too soon")
    return when {
      token == "-" -> Part("(-${power().number})", false)
      token == "+" -> single()
      token == "!" -> Part("(!${single().condition})", true)
      token == "(" -> choice().also { need(")") }
      token[0].isDigit() || token[0] == '.' -> Part(Formula.number(token.toDouble()), false)
      token in Formula.CONSTANTS -> Part(Formula.CONSTANTS.getValue(token), false)
      token in names -> Part(if (token in Formula.VARIABLES) Formula.VARIABLES.getValue(token) else "v_$token", false)
      tokens.getOrNull(at) == "(" -> call(token)
      token[0].isLetter() -> throw ShaderMistake("'$token' is not known in a formula${Formula.near(token, names + Formula.CONSTANTS.keys + Formula.FUNCTIONS.keys)}")
      else -> throw ShaderMistake("'$token' was not expected in the formula")
    }
  }

  private fun call(name: String): Part {
    val function = Formula.FUNCTIONS[name] ?: throw ShaderMistake("the function '$name' does not exist${Formula.near(name, Formula.FUNCTIONS.keys)}")
    need("(")
    val given = ArrayList<Part>()
    if (next(")") == null) {
      do given += choice() while (next(",") != null)
      need(")")
    }
    if (given.size != function.inputs) throw ShaderMistake("$name asks for ${function.inputs} values, not ${given.size}")
    weight += function.weight
    var out = function.code
    given.forEachIndexed { i, part -> out = out.replace("$${i + 1}", if (name == "if" && i == 0) part.condition else part.number) }
    return Part(out, false)
  }

  private companion object {
    val TOKEN = Regex("""\s+|\d+\.?\d*|\.\d+|[A-Za-z_][A-Za-z0-9_]*|&&|\|\||<=|>=|==|!=|.""")
    val LEVELS = arrayOf(arrayOf("||"), arrayOf("&&"), arrayOf("<", ">", "<=", ">=", "==", "!="), arrayOf("+", "-"), arrayOf("*", "/", "%"))
  }
}

internal object Formula {
  fun read(source: String, names: Set<String>): Glsl = FormulaReader(source, names).read()

  class Function(val inputs: Int, val weight: Int, val code: String)

  val CONSTANTS = mapOf("pi" to "3.14159265", "tau" to "6.2831853")

  /** What each name is inside the shader. */
  val VARIABLES = mapOf(
    "x" to "p.x", "y" to "p.y", "t" to "t", "r" to "c.r", "g" to "c.g", "b" to "c.b", "a" to "c.a", "bright" to "gray",
    "side" to "dreamSide()", "level" to "dreamSent.x", "since" to "dreamSent.y", "hurt" to "dreamHurt", "facing" to "dreamFace.z", "px" to "dreamFace.x", "py" to "dreamFace.y",
    "wx" to "w.x", "wy" to "w.y", "wz" to "w.z",
  )

  val FUNCTIONS = buildMap {
    for (name in listOf("sin", "cos", "tan", "exp")) put(name, Function(1, 2, "$name($1)"))
    for (name in listOf("abs", "floor", "ceil", "fract", "sign")) put(name, Function(1, 1, "$name($1)"))
    put("round", Function(1, 1, "floor($1 + 0.5)"))
    put("sqrt", Function(1, 1, "sqrt(max($1, 0.0))"))
    put("log", Function(1, 2, "log(max($1, 0.00001))"))
    for (name in listOf("min", "max", "step")) put(name, Function(2, 1, "$name($1, $2)"))
    put("mod", Function(2, 1, "mod($1, $2)"))
    put("pow", Function(2, 2, "pow(max($1, 0.0), $2)"))
    put("length", Function(2, 2, "length(vec2($1, $2))"))
    put("angle", Function(2, 4, "dreamAngle($1, $2)"))
    for (name in listOf("clamp", "mix", "smoothstep")) put(name, Function(3, 2, "$name($1, $2, $3)"))
    put("if", Function(3, 1, "($1 ? $2 : $3)"))
    put("wave", Function(1, 3, "(0.5 + 0.5 * sin($1))"))
    put("hash", Function(2, 3, "dreamHash(vec2($1, $2))"))
    put("noise", Function(2, 12, "dreamNoise(vec2($1, $2))"))
    put("cloud", Function(2, 36, "dreamCloud(vec2($1, $2))"))
  }

  fun number(value: Double): String = String.format(Locale.ROOT, "%.5f", value).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }

  /** The known word that looks like the one that was written. */
  fun near(word: String, known: Collection<String>): String =
    known.minByOrNull { distance(word, it) }?.takeIf { distance(word, it) <= 2 }?.let { ", did you mean $it?" } ?: ""

  private fun distance(a: String, b: String): Int {
    var row = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
      val now = IntArray(b.length + 1)
      now[0] = i
      for (j in 1..b.length) now[j] = minOf(now[j - 1] + 1, row[j] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
      row = now
    }
    return row[b.length]
  }
}
