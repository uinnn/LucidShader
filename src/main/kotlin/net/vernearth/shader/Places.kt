package net.vernearth.shader

/** Knows where, inside each program of the game, an effect fits. */
internal class Places(private val surface: Surface, private val files: Map<String, String>, private val code: String) {

  private val out = LinkedHashMap(files)

  private fun put(path: String, old: String, new: String) {
    val text = out.getValue(path)
    if (text.split(old).size != 2) throw ShaderMistake("$path of the pack is not the one of ${ShaderPack.GAME}: '${old.trim().lineSequence().first()}' was not found once")
    out[path] = text.replace(old, new)
  }

  /** The nearest pixel of the picture, without the mix of its smaller copies. */
  private val fetch = "texelFetch(Sampler0, clamp(ivec2(texCoord0 * vec2(textureSize(Sampler0, 0))), ivec2(0), textureSize(Sampler0, 0) - 1), 0)"
  private val time = "#ifdef OIT\n#define DREAM_TIME 0.0\n#else\n#include <minecraft:globals.glsl>\n#define DREAM_TIME (GameTime * 1200.0)\n#endif\n"

  /** Leaves the color in `color` and the glow in `dreamGlow`. */
  private fun pixel(world: String = "vec3(0.0)") = """
    int dreamIs = dreamMark(ivec4(round($fetch * 255.0)));
    vec2 dreamAt = texCoord0 * vec2(textureSize(Sampler0, 0));
${if (code.split("dreamCloud(").size > 2) "    dreamNear = fwidth(dreamAt.x) + fwidth(dreamAt.y) < 2.0;\n" else ""}    if (dreamIs >= 0) {
        color = dreamPixel(dreamIs, dreamAt, DREAM_TIME, $world, 0.5);
        if (color.a < 0.01) discard;
    }
"""

  fun write(texts: List<Pair<Int, Int>>, letters: String): Map<String, String> {
    when (surface) {
      Surface.ITEM -> item()
      Surface.MOB -> mob()
      Surface.SCREEN -> screen()
      Surface.BLOCK -> block()
      Surface.TEXT -> text(texts, letters)
    }
    return out
  }

  private fun item() = "core/item.fsh".let { path ->
    put(path, "uniform sampler2D Sampler0;\n", "uniform sampler2D Sampler0;\n$time$code")
    put(path, "    color *= lightMapColor;\n", "    color *= mix(lightMapColor, vec4(1.0), dreamGlow);\n")
    put(path, "    vec4 color = texture(Sampler0, texCoord0);\n", "    vec4 color = texture(Sampler0, texCoord0);\n${pixel()}")
    put(path, "    color *= vertexColor * ColorModulator;\n", "    color *= mix(vertexColor, vec4(1.0, 1.0, 1.0, vertexColor.a), dreamGlow) * ColorModulator;\n")
  }

  private fun mob() = "core/entity.fsh".let { path ->
    put(path, "uniform sampler2D Sampler0;\n", "uniform sampler2D Sampler0;\n$time$code")
    put(path, "    color *= lightMapColor;\n", "    color *= mix(lightMapColor, vec4(1.0), dreamGlow);\n")
    put(path, "    #ifdef OIT_ADDITIVE\n    color.a = min", "${pixel()}    #ifdef OIT_ADDITIVE\n    color.a = min")
    // Some of the shape is kept, or a mob that shines would look flat.
    put(path, "    color *= faceVertexColor * ColorModulator;\n", "    color *= mix(faceVertexColor, vec4(1.0, 1.0, 1.0, faceVertexColor.a), dreamGlow * 0.65) * ColorModulator;\n")
  }

  private fun screen() = "core/position_tex_color.fsh".let { path ->
    val globals = if ("uniform Globals" in out.getValue(path)) "" else GLOBALS
    put(path, "void main() {\n", "$globals#define DREAM_TIME (GameTime * 1200.0)\n${code}void main() {\n    int dreamIs = dreamMark(ivec4(round($fetch * 255.0)));\n    if (dreamIs >= 0) {\n" +
      "        vec2 dreamSide = min(texCoord0, 1.0 - texCoord0);\n" +
      "        fragColor = dreamPixel(dreamIs, texCoord0 * vec2(textureSize(Sampler0, 0)), DREAM_TIME, vec3(0.0), min(dreamSide.x, dreamSide.y)) * vertexColor * ColorModulator;\n" +
      "        if (fragColor.a < 0.01) discard;\n        return;\n    }\n")
  }

  private fun block() {
    val fragment = "core/terrain.fsh"
    val vertex = "core/terrain.vsh"
    put(vertex, "layout(location = 4) out float chunkVisibility;\n", "layout(location = 4) out float chunkVisibility;\nlayout(location = 5) out vec3 dreamWorld;\n")
    put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n    dreamWorld = Position + vec3(ChunkPosition & ivec3(255));\n")
    put(fragment, "layout(location = 4) in float chunkVisibility;\n", "layout(location = 4) in float chunkVisibility;\nlayout(location = 5) in vec3 dreamWorld;\n$TERRAIN_TIME$code")
    put(fragment, "    #ifndef OIT_ALPHA_ONLY\n    color = mix(FogColor", "${pixel("dreamWorld").replace("if (color.a < 0.01) discard;", "color *= mix(vertexColor, vec4(1.0), dreamGlow);")}    #ifndef OIT_ALPHA_ONLY\n    color = mix(FogColor")
  }

  private fun text(texts: List<Pair<Int, Int>>, letters: String) {
    val fragment = "core/text.fsh"
    val vertex = "core/text.vsh"
    val next = Regex("""layout\(location = (\d+)\)[^;]*\bout\b""").findAll(out.getValue(vertex)).maxOf { it.groupValues[1].toInt() } + 1
    val outs = { way: String -> "layout(location = $next) flat $way int dreamText;\nlayout(location = ${next + 1}) $way vec2 dreamAt;\n" }
    val source = out.getValue(vertex)
    val isOurs = "void vnMain() {" in out.getValue(fragment)
    val globals = if ("<minecraft:globals.glsl>" in source) "" else "#include <minecraft:globals.glsl>\n"
    put(vertex, "void main() {\n", "$globals${outs("out")}${HASH}void main() {\n")
    val chosen = buildString {
      append("    ivec3 dreamColor = ivec3(round(Color.rgb * 255.0));\n    dreamText = 0;\n")
      texts.forEach { (id, color) ->
        val (r, g, b) = listOf(color shr 16 and 255, color shr 8 and 255, color and 255)
        // The game draws the shadow with a quarter of the color.
        append("    if (dreamColor == ivec3($r, $g, $b)) dreamText = ${id + 1};\n    if (all(lessThanEqual(abs(dreamColor - ivec3(${r / 4}, ${g / 4}, ${b / 4})), ivec3(1)))) dreamText = ${-1 - id};\n")
      }
      append("#ifdef IS_GUI\n    dreamAt = Position.xy;\n")
      if (letters.isNotEmpty()) append("    if (dreamText != 0) {\n        vec2 l = Position.xy, o = vec2(0.0); float t = GameTime * 1200.0;\n        $letters        gl_Position.xy += o * vec2(ProjMat[0][0], ProjMat[1][1]) * gl_Position.w;\n    }\n")
      // The light stays, without the color that only said which effect it is.
      append("#else\n    dreamAt = UV0 * vec2(textureSize(Sampler0, 0));\n#endif\n    if (dreamText != 0) {\n        vertexColor.rgb /= max(Color.rgb, vec3(0.001));\n        return;\n    }\n")
    }
    if (isOurs) put(vertex, "    wfxCenter = wfxA = wfxB = wfxC = vec3(0.0);\n", "    wfxCenter = wfxA = wfxB = wfxC = vec3(0.0);\n$chosen")
    else put(vertex, "    texCoord0 = UV0;\n", "    texCoord0 = UV0;\n$chosen")
    if (!Regex("""uniform sampler2D Sampler0;""").containsMatchIn(out.getValue(vertex))) put(vertex, outs("out"), "uniform sampler2D Sampler0;\n${outs("out")}")

    val letter = """#define DREAM_TIME (GameTime * 1200.0)
vec4 dreamLetter(vec4 tex) {
    if (dreamText != 0) {
        vec4 c = dreamRun(abs(dreamText) - 1, dreamAt, vec4(1.0), DREAM_TIME, vec3(0.0), 0.5);
        c.a *= tex.a * vertexColor.a;
        c.rgb *= mix(vertexColor.rgb, vec3(1.0), dreamGlow) * (dreamText < 0 ? 0.25 : 1.0);
        return c;
    }
#ifndef IS_GRAYSCALE
    int dreamIs = dreamMark(ivec4(round($fetch * 255.0)));
    if (dreamIs >= 0) {
        vec4 c = dreamPixel(dreamIs, dreamAt, DREAM_TIME, vec3(0.0), 0.5);
        return c * mix(vertexColor, vec4(1.0, 1.0, 1.0, vertexColor.a), dreamGlow);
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

  private companion object {
    val HASH = Words.TOOLS.lineSequence().first { it.startsWith("float dreamHash") } + "\n"
    // Terrain has the time even in the way that the game draws glass.
    const val TERRAIN_TIME = "#define DREAM_TIME (GameTime * 1200.0)\n"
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
