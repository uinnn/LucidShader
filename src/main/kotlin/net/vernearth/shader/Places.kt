package net.vernearth.shader

/** Knows where, inside each program of the game, an effect fits. */
internal class Places(
  private val surface: Surface,
  private val files: Map<String, String>,
  private val code: String,
  shaders: List<Shader>,
  /** The colors of the pictures may come mixed with the ones of their neighbors. */
  private val isMixed: Boolean,
  /** When an effect has a simple way: from how many blocks away it is used. Read in the corners, so it costs nothing. */
  private val far: Double?,
) {
  class Text(val id: Int, val color: Int, val shader: Shader)

  private val out = LinkedHashMap(files)
  private val usesFace = shaders.any { it.usesFace }
  private val usesSent = shaders.any { it.usesLevel || it.usesMoment }
  private val shines = shaders.any { it.shines }
  private val usesHurt = shaders.any { it.usesHurt }
  /** Something has to come from the corners of the shapes. Without it they stay as the game made them. */
  private val usesCorners = usesFace || usesSent || far != null

  private fun put(path: String, old: String, new: String) {
    val text = out.getValue(path)
    if (text.split(old).size != 2) throw ShaderMistake("$path of the pack is not the one of ${ShaderPack.GAME}: '${old.trim().lineSequence().first()}' was not found once")
    out[path] = text.replace(old, new)
  }

  /** The nearest pixel of the picture, without the mix of its smaller copies. */
  private val fetch = "texelFetch(Sampler0, clamp(ivec2(texCoord0 * vec2(textureSize(Sampler0, 0))), ivec2(0), textureSize(Sampler0, 0) - 1), 0)"
  private val time = "#ifdef OIT\n#define DREAM_TIME 0.0\n#else\n#include <minecraft:globals.glsl>\n#define DREAM_TIME (GameTime * 1200.0)\n#endif\n"
  private val near = if (far == null || surface == Surface.BLOCK) "" else "    dreamNear = dreamClose > 0;\n"
  private val face = if (usesFace) "    dreamFace = ${if (shaders.any { it.usesPlace }) "dreamTurn(texCoord0)" else "dreamCorner"};\n" else ""
  private val hurt = if (usesHurt) "        dreamHurt = 1.0 - overlayColor.g;\n" else ""

  /** The two inputs, or outputs with "out", that go from the corners to the pixels. */
  private fun corners(way: String, path: String, vertex: String): String {
    val next = Regex("""layout\(location = (\d+)\)[^;]*\bout\b""").findAll(files.getValue(vertex)).maxOf { it.groupValues[1].toInt() } + 1
    return buildString {
      if (usesFace) append("layout(location = $next) $way vec3 dreamCorner;\n${if (way == "in") FACE else ""}")
      if (usesSent) append("layout(location = ${next + 1}) flat $way vec3 dreamSent;\n")
      if (far != null) append("layout(location = ${next + 2}) flat $way int dreamClose;\n")
    }.also { require(path in files) }
  }

  /**
   * In a corner: the place in the face, and how much it looks at the player. The corners are not always counted
   * from the first one, so [FACE] turns the place to follow the picture.
   * [READ] gives what the server sent in the color: a level, or since when.
   */
  private fun cornerCode(look: String, color: String) = buildString {
    if (usesFace) append("    dreamCorner = vec3(vec2(ivec2(0x0C, 0x06) >> (gl_VertexIndex & 3) & 1), $look);\n")
    if (usesSent) append("    dreamSent = dreamRead(ivec3(round($color.rgb * 255.0)));\n")
    // In menus it is always close.
    if (far != null) append("    dreamClose = ProjMat[3][3] == 1.0 || gl_Position.w < ${Formula.number(far)} ? 1 : 0;\n")
  }

  private fun pixel(light: String, world: String = "vec3(0.0)") = """
    int dreamIs = dreamMark(ivec4(round(${if (isMixed) fetch else "color"} * 255.0)));
    vec2 dreamAt = texCoord0 * vec2(textureSize(Sampler0, 0));
$near$face    if (dreamIs >= 0) {
$hurt        color = dreamPixel(dreamIs, dreamAt, DREAM_TIME, $world);
        if (color.a < 0.01) discard;
$light    }
"""

  /** What shines undoes the light that the game puts later, so the other pixels pay nothing for it. */
  private fun undo(light: String, amount: String) = if (!shines) "" else "        color.rgb *= 1.0 - $amount + $amount / max($light, 0.02);\n"

  fun write(texts: List<Text>): Map<String, String> {
    when (surface) {
      Surface.ITEM -> item()
      Surface.MOB -> mob()
      Surface.SCREEN -> screen()
      Surface.BLOCK -> block()
      Surface.TEXT -> text(texts)
    }
    return out
  }

  private fun item() {
    val path = "core/item.fsh"; val vertex = "core/item.vsh"
    put(path, "uniform sampler2D Sampler0;\n", "uniform sampler2D Sampler0;\n${corners("in", path, vertex)}$time$code")
    put(path, "    vec4 color = texture(Sampler0, texCoord0);\n", "    vec4 color = texture(Sampler0, texCoord0);\n${pixel("        #ifndef OIT_ALPHA_ONLY\n${undo("vertexColor.g * lightMapColor.g", "dreamGlow")}        #endif\n").replace(hurt, if (hurt.isEmpty()) "" else "        #ifndef OIT_ALPHA_ONLY\n$hurt        #endif\n")}")
    if (!usesCorners) return
    put(vertex, "void main() {\n", "${sentTools("#include <minecraft:globals.glsl>\n")}${corners("out", vertex, vertex)}void main() {\n")
    put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n${cornerCode(LOOK, "Color")}" +
      // The color that was only a number is not drawn.
      if (usesSent) "    if (dreamSent.z > 0.5) vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, vec4(1.0, 1.0, 1.0, Color.a));\n" else "")
  }

  private fun mob() {
    val path = "core/entity.fsh"; val vertex = "core/entity.vsh"
    put(path, "uniform sampler2D Sampler0;\n", "uniform sampler2D Sampler0;\n${corners("in", path, vertex)}$time$code")
    // Some of the shape is kept, or a mob that shines would look flat.
    put(path, "    #ifdef OIT_ADDITIVE\n    color.a = min", "${pixel("""        #ifndef EMISSIVE
${undo("lightMapColor.g", "dreamGlow")}        #endif
        #ifdef PER_FACE_LIGHTING
${undo("(gl_FrontFacing ? vertexPerFaceColorFront : vertexPerFaceColorBack).g", "(dreamGlow * 0.65)")}        #else
${undo("vertexColor.g", "(dreamGlow * 0.65)")}        #endif
""").replace(hurt, if (hurt.isEmpty()) "" else "        #if !defined(NO_OVERLAY) && !defined(OIT_ALPHA_ONLY)\n$hurt        #endif\n")}    #ifdef OIT_ADDITIVE\n    color.a = min")
    if (!usesCorners) return
    put(vertex, "void main() {\n", "${sentTools("#include <minecraft:globals.glsl>\n")}${corners("out", vertex, vertex)}void main() {\n")
    put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n${cornerCode(LOOK, "Color")}" + if (usesSent) """    if (dreamSent.z > 0.5) {
        vec4 plain = vec4(1.0, 1.0, 1.0, Color.a);
#ifdef PER_FACE_LIGHTING
        vertexPerFaceColorBack = minecraft_mix_light_separate(-light, plain);
        vertexPerFaceColorFront = minecraft_mix_light_separate(light, plain);
#elif defined(NO_CARDINAL_LIGHTING)
        vertexColor = plain;
#else
        vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, plain);
#endif
    }
""" else "")
  }

  private fun screen() {
    val path = "core/position_tex_color.fsh"; val vertex = "core/position_tex_color.vsh"
    val globals = if ("uniform Globals" in out.getValue(path)) "" else GLOBALS
    put(path, "void main() {\n", "$globals#define DREAM_TIME (GameTime * 1200.0)\n${corners("in", path, vertex)}${code}void main() {\n    int dreamIs = dreamMark(ivec4(round($fetch * 255.0)));\n${face}    if (dreamIs >= 0) {\n" +
      "        fragColor = dreamPixel(dreamIs, texCoord0 * vec2(textureSize(Sampler0, 0)), DREAM_TIME, vec3(0.0)) * ${if (usesSent) "(dreamSent.z > 0.5 ? vec4(vertexColor.rrr, vertexColor.a) : vertexColor)" else "vertexColor"} * ColorModulator;\n" +
      "        if (fragColor.a < 0.01) discard;\n        return;\n    }\n")
    if (!usesCorners) return
    put(vertex, "void main() {\n", "${sentTools(GLOBALS)}${corners("out", vertex, vertex)}void main() {\n")
    put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n${cornerCode("1.0", "Color")}")
  }

  private fun block() {
    val fragment = "core/terrain.fsh"
    val vertex = "core/terrain.vsh"
    // Nothing is sent to a block, and its place is the one of the world.
    val nothing = (if (usesFace) "#define dreamFace vec3(fract(dreamWorld.x + dreamWorld.z), 1.0 - fract(dreamWorld.y), 0.7)\n" else "") + if (usesSent) "#define dreamSent vec3(1.0, 100000.0, 0.0)\n" else ""
    put(vertex, "layout(location = 4) out float chunkVisibility;\n", "layout(location = 4) out float chunkVisibility;\nlayout(location = 5) out vec3 dreamWorld;\n")
    put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n    dreamWorld = Position + vec3(ChunkPosition & ivec3(255));\n")
    put(fragment, "layout(location = 4) in float chunkVisibility;\n", "layout(location = 4) in float chunkVisibility;\nlayout(location = 5) in vec3 dreamWorld;\n$TERRAIN_TIME$nothing$code")
    put(fragment, "    #ifndef OIT_ALPHA_ONLY\n    color = mix(FogColor", "${pixel("", "dreamWorld").replace(hurt, "").replace(face, "").replace("if (color.a < 0.01) discard;", "color *= mix(vertexColor, vec4(1.0), dreamGlow);")}    #ifndef OIT_ALPHA_ONLY\n    color = mix(FogColor")
  }

  private fun text(texts: List<Text>) {
    val fragment = "core/text.fsh"
    val vertex = "core/text.vsh"
    val next = Regex("""layout\(location = (\d+)\)[^;]*\bout\b""").findAll(out.getValue(vertex)).maxOf { it.groupValues[1].toInt() } + 1
    val outs = { way: String ->
      "layout(location = $next) flat $way int dreamText;\nlayout(location = ${next + 1}) $way vec2 dreamAt;\n" +
        (if (usesFace) "layout(location = ${next + 2}) $way vec3 dreamCorner;\n${if (way == "in") FACE else ""}" else "") + (if (usesSent) "layout(location = ${next + 3}) flat $way vec3 dreamSent;\n" else "") + if (far != null) "layout(location = ${next + 4}) flat $way int dreamClose;\n" else ""
    }
    val source = out.getValue(vertex)
    val isOurs = "void vnMain() {" in out.getValue(fragment)
    val globals = if ("<minecraft:globals.glsl>" in source) "" else "#include <minecraft:globals.glsl>\n"
    put(vertex, "void main() {\n", "$globals${outs("out")}${HASH}${sentTools("")}void main() {\n")
    val chosen = buildString {
      append("    ivec3 dreamColor = ivec3(round(Color.rgb * 255.0));\n    dreamText = 0;\n")
      append(cornerCode("1.0", "Color"))
      texts.forEach { text ->
        val (r, g, b) = listOf(text.color shr 16 and 255, text.color shr 8 and 255, text.color and 255)
        val id = text.id
        when {
          text.shader.usesMoment -> append("    if (dreamColor.r == $r && (dreamColor.g & 240) == $g) { dreamText = ${id + 1}; dreamSent = vec3(1.0, dreamSince((dreamColor.g & 15) << 8 | dreamColor.b), 0.0); }\n")
          text.shader.usesLevel -> append("    if (dreamColor.rg == ivec2($r, $g) && dreamColor.b >= ${Sent.LEVEL_START} && dreamColor.b <= ${Sent.LEVEL_START + Sent.LEVEL_STEPS}) { dreamText = ${id + 1}; dreamSent = vec3(float(dreamColor.b - ${Sent.LEVEL_START}) / ${Sent.LEVEL_STEPS}.0, 100000.0, 0.0); }\n")
          // The game draws the shadow with a quarter of the color.
          else -> append("    if (dreamColor == ivec3($r, $g, $b)) dreamText = ${id + 1};\n    if (all(lessThanEqual(abs(dreamColor - ivec3(${r / 4}, ${g / 4}, ${b / 4})), ivec3(1)))) dreamText = ${-1 - id};\n")
        }
      }
      append("#ifdef IS_GUI\n    dreamAt = Position.xy;\n")
      val letters = texts.filter { it.shader.letters.isNotEmpty() }.joinToString("") { "if (abs(dreamText) == ${it.id + 1}) ${it.shader.letters}" }
      if (letters.isNotEmpty()) append("    if (dreamText != 0) {\n        vec2 l = Position.xy, o = vec2(0.0); float t = GameTime * 1200.0;\n        $letters        gl_Position.xy += o * vec2(ProjMat[0][0], ProjMat[1][1]) * gl_Position.w;\n    }\n")
      append("""    if (dreamText != 0 && ProjMat[3][3] == 1.0 && min(abs(gl_Position.x), abs(gl_Position.y)) > 1.2) {
        // A letter bigger than the screen covers it exactly, so nothing is drawn outside and the borders are the ones of the screen.
        vec2 corner = sign(gl_Position.xy);
        gl_Position.xy = corner;
        dreamAt = (vec2(corner.x, -corner.y) * 0.5 + 0.5) * 2.0 / abs(vec2(ProjMat[0][0], ProjMat[1][1]));
    }
""")
      // The light stays, without the color that only said which effect it is.
      append("#else\n    dreamAt = UV0 * vec2(textureSize(Sampler0, 0));\n#endif\n    if (dreamText != 0) {\n        vertexColor = vec4(1.0, 1.0, 1.0, Color.a);\n#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)\n        vertexColor *= sample_lightmap(Sampler2, UV2);\n#endif\n        return;\n    }\n")
    }
    if (isOurs) put(vertex, "    wfxCenter = wfxA = wfxB = wfxC = vec3(0.0);\n", "    wfxCenter = wfxA = wfxB = wfxC = vec3(0.0);\n$chosen")
    else put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n$chosen")
    if (!Regex("""uniform sampler2D Sampler0;""").containsMatchIn(out.getValue(vertex))) put(vertex, outs("out"), "uniform sampler2D Sampler0;\n${outs("out")}")

    val letter = """#define DREAM_TIME (GameTime * 1200.0)
vec4 dreamLetter(vec4 tex) {
$near$face    if (dreamText != 0) {
        vec4 c = dreamRun(abs(dreamText) - 1, dreamAt, vec4(1.0), DREAM_TIME, vec3(0.0));
        c.a *= tex.a * vertexColor.a;
        c.rgb *= mix(vertexColor.rgb, vec3(1.0), dreamGlow) * (dreamText < 0 ? 0.25 : 1.0);
        return c;
    }
#ifndef IS_GRAYSCALE
    int dreamIs = dreamMark(ivec4(round(tex * 255.0)));
    if (dreamIs >= 0) {
        vec4 c = dreamPixel(dreamIs, dreamAt, DREAM_TIME, vec3(0.0));
        vec4 light = ${if (usesSent) "dreamSent.z > 0.5 ? vec4(vertexColor.rrr, vertexColor.a) : vertexColor" else "vertexColor"};
        return c * mix(light, vec4(1.0, 1.0, 1.0, vertexColor.a), dreamGlow);
    }
#endif
    return tex * vertexColor;
}
"""
    val start = if (isOurs) "void vnMain() {\n" else "void main() {\n"
    put(fragment, start, "${if ("<minecraft:globals.glsl>" in out.getValue(fragment)) "" else "#include <minecraft:globals.glsl>\n"}${outs("in")}$code$letter$start")
    if (isOurs) put(fragment, "vec4 color = VN_TEX(texCoord0) * vertexColor * ColorModulator;", "vec4 color = dreamLetter(VN_TEX(texCoord0)) * ColorModulator;")
    else put(fragment, "vec4 color = texColor * vertexColor * ColorModulator;", "vec4 color = dreamLetter(texColor) * ColorModulator;")
  }

  /** Reads what the server put in a color. [globals] has the time of the game. */
  private fun sentTools(globals: String) = if (!usesSent) "" else "$globals$READ"

  private companion object {
    val HASH = Words.TOOLS.lineSequence().first { it.startsWith("float dreamHash") } + "\n"
    // Terrain has the time even in the way that the game draws glass.
    const val TERRAIN_TIME = "#define DREAM_TIME (GameTime * 1200.0)\n"

    /** The place in the face, from left to right and from top to bottom of its picture, whatever corner was the first. */
    const val FACE = """vec3 dreamFace = vec3(0.0);
vec3 dreamTurn(vec2 uv) {
    vec3 f = dreamCorner;
    vec2 u = vec2(dFdx(uv.x), dFdy(uv.x)), v = vec2(dFdx(uv.y), dFdy(uv.y));
    vec2 x = vec2(dFdx(f.x), dFdy(f.x)), y = vec2(dFdx(f.y), dFdy(f.y));
    if (abs(u.x * x.y - u.y * x.x) > abs(u.x * y.y - u.y * y.x)) { f.xy = f.yx; vec2 z = x; x = y; y = z; }
    return vec3(dot(u, x) < 0.0 ? 1.0 - f.x : f.x, dot(v, y) < 0.0 ? 1.0 - f.y : f.y, f.z);
}
"""

    /** In menus the view has no depth, and in the world it goes from the player to the corner. */
    const val LOOK = "abs(ProjMat[3][3] == 1.0 ? normalize(mat3(ModelViewMat) * Normal).z : dot(normalize(Normal), normalize(Position)))"

    /** What starts in the future is up to 10 seconds away, so it is not taken for something long ago. */
    const val READ = """float dreamSince(int at) { return at == ${Sent.PAST} ? 100000.0 : (mod(GameTime * 24000.0 - float(at) + 200.0, ${Sent.WINDOW}.0) - 200.0) / 20.0; }
vec3 dreamRead(ivec3 m) {
    if (m.r == 252 && m.g == 3 && m.b >= ${Sent.LEVEL_START} && m.b <= ${Sent.LEVEL_START + Sent.LEVEL_STEPS}) return vec3(float(m.b - ${Sent.LEVEL_START}) / ${Sent.LEVEL_STEPS}.0, 100000.0, 1.0);
    if (m.r == 253 && (m.g & 240) == 80) return vec3(1.0, dreamSince((m.g & 15) << 8 | m.b), 1.0);
    return vec3(1.0, 100000.0, 0.0);
}
"""
    const val GLOBALS = """layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    float GlintAlpha;
    vec3 CameraOffset;
    float GameTime;
    vec2 ScreenSize;
    int MenuBlurRadius;
    int UseRgss;
};
"""
  }
}
