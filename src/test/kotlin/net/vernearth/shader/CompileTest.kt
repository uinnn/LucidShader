package net.vernearth.shader

import java.nio.file.Files
import java.util.stream.IntStream
import kotlin.test.*
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.lwjgl.util.shaderc.Shaderc.*

/** Every effect, in every program and in every way that the game compiles it, with the same compiler. */
class CompileTest {
  private val modes = mapOf(
    "item" to listOf("", "ALPHA_CUTOUT", "GLINT", "ALPHA_CUTOUT,GLINT", "ALPHA_CUTOUT,GLINT,GLINT_SPECIAL"),
    "terrain" to listOf("", "ALPHA_CUTOUT", "MULTIDRAW_TERRAIN", "MULTIDRAW_TERRAIN,ALPHA_CUTOUT"),
    "entity" to listOf("", "ALPHA_CUTOUT", "ALPHA_CUTOUT,NO_OVERLAY", "ALPHA_CUTOUT,PER_FACE_LIGHTING", "ALPHA_CUTOUT,EMISSIVE", "EMISSIVE,NO_OVERLAY", "ALPHA_CUTOUT,NO_OVERLAY,GLINT", "ALPHA_CUTOUT,PER_FACE_LIGHTING,DISSOLVE"),
    "text" to listOf("", "IS_GUI", "IS_SEE_THROUGH", "IS_GRAYSCALE", "IS_GUI,IS_GRAYSCALE", "IS_SEE_THROUGH,IS_GRAYSCALE"),
    "position_tex_color" to listOf(""),
  )
  private val oit = listOf("", "OIT,OIT_ALPHA_ONLY,OIT_DEPTH_BOUNDS", "OIT,OIT_ALPHA_ONLY,OIT_TRANSMITTANCE", "OIT,OIT_ACCUMULATE")

  private fun compile(source: String, isVertex: Boolean, defines: List<String>): String? {
    val compiler = shaderc_compiler_initialize()
    val options = shaderc_compile_options_initialize()
    shaderc_compile_options_set_auto_bind_uniforms(options, true)
    shaderc_compile_options_set_auto_map_locations(options, true)
    if ("OIT" in defines) for ((name, value) in listOf("OIT_COEFF_COUNT" to "8", "OIT_WAVELET_RANK" to "2", "OIT_COEFF_ATTACHMENT_COUNT" to "2")) shaderc_compile_options_add_macro_definition(options, name, value)
    defines.forEach { shaderc_compile_options_add_macro_definition(options, it, if (it == "ALPHA_CUTOUT") "0.1" else "") }
    // Too long for the stack of LWJGL.
    val text = org.lwjgl.system.MemoryUtil.memUTF8(source, false)
    val result = shaderc_compile_into_spv(compiler, text, if (isVertex) shaderc_vertex_shader else shaderc_fragment_shader, org.lwjgl.system.MemoryUtil.memASCII("shader"), org.lwjgl.system.MemoryUtil.memASCII("main"), options)
    org.lwjgl.system.MemoryUtil.memFree(text)
    val error = if (shaderc_result_get_compilation_status(result) == shaderc_compilation_status_success) null else shaderc_result_get_error_message(result)
    shaderc_result_release(result); shaderc_compile_options_release(options); shaderc_compiler_release(compiler)
    return error
  }

  private fun all(base: (String) -> String?): Int {
    assertEquals(emptyList(), Game.book.problems.filterNot { it.isWarning })
    val pack = ShaderPack(Game.book.shaders)
    val picture = IntArray(256) { (255 shl 24) or it * 65793 }
    Game.words.keys.forEach { assertNotNull(pack.paint(it, Surface.entries.toSet(), picture), it) }
    return Quality.entries.sumOf { compile(pack.write(it, base)) }
  }

  private fun compile(files: Map<String, String>): Int {
    val jobs = files.flatMap { (path, text) ->
      val name = path.substringAfter('/').substringBefore('.')
      val source = Game.included(text)
      modes.getValue(name).flatMap { mode -> (if (name.startsWith("pos")) listOf("") else oit).map { Triple(path, source, (mode.split(",") + it.split(",")).filter(String::isNotEmpty)) } }
    }
    val errors = java.util.concurrent.ConcurrentLinkedQueue<String>()
    IntStream.range(0, jobs.size).parallel().forEach { i -> val (path, source, defines) = jobs[i]; compile(source, path.endsWith("vsh"), defines)?.let { errors += "$path $defines ${it.take(500)}" } }
    assertTrue(errors.isEmpty(), "${errors.size} of ${jobs.size}: ${errors.take(3).joinToString("\n")}")
    return jobs.size
  }

  @Test fun `over the shaders of the game`() { assumeTrue(Game.folder != null); println("game: ${all(Game::core)} ways compiled") }

  @Test fun `over the shaders of a pack`() {
    assumeTrue(Game.folder != null && Game.others != null)
    println("pack: ${all { path -> Game.others!!.resolve(path).takeIf(Files::exists)?.let(Files::readString) ?: Game.core(path) }} ways compiled")
  }

  @Test fun `the shaders of a finished pack`() {
    assumeTrue(Game.folder != null && Game.pack != null)
    val files = Files.walk(Game.pack!!).use { all -> all.filter { "/shaders/core/" in it.toString().replace('\\', '/') }.toList() }.filter { "dream" in Files.readString(it) }
    assertTrue(files.isNotEmpty())
    files.groupBy { it.parent }.forEach { (folder, some) -> println("$folder: ${compile(some.associate { "core/${it.fileName}" to Files.readString(it) })} ways compiled") }
  }
}
