package net.vernearth.shader

import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode
import kotlin.test.*
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL33C.*
import org.lwjgl.sdl.SDLInit.*
import org.lwjgl.sdl.SDLVideo.*
import org.lwjgl.system.MemoryUtil
import org.lwjgl.util.shaderc.Shaderc.*

/** Runs the examples of the pages. `./gradlew test -Ddocs=write` draws the pictures again, with the video card. */
class PagesTest {
  private fun page(path: String) = File(path).readText().replace("\r", "")
  private val readme = page("README.md")

  /** | <img src="docs/pictures/fire.gif"> | `fire` | : the words of each picture, with `;` between lines. */
  private val gallery = Regex("""pictures/(\w+)\.gif[^`\n]*`([^`]+)`""").findAll(readme).associate { it.groupValues[1] to it.groupValues[2].replace("; ", "\n") }

  // docs: program
  /** A program that draws a picture of 16x16 with one effect, without the game. */
  fun program(shader: Shader) = """
    #version 330
    in vec2 uv;
    uniform sampler2D picture;
    uniform float time;
    out vec4 color;
    vec3 dreamFace;                     // the place in the picture, and how much it looks at you
    vec3 dreamSent = vec3(1, 0, 0);     // the level, and the seconds since it started
    ${ShaderPack.alone(shader, Quality.HIGH)}
    void main() {
      dreamFace = vec3(uv, 0.7);
      color = texture(picture, uv);
      if (color.a == 1) color = dream_${shader.name}(uv * 16, color, time, vec3(0));
    }
  """.trimIndent()
  // docs: end

  @Test fun `the code of the pages is the code that runs`() {
    val source = page("src/test/kotlin/net/vernearth/shader/PagesTest.kt")
    val parts = Regex("(?m)^ *// docs: (?!end)\\w+\\n([\\s\\S]*?)^ *// docs: end").findAll(source).map { it.groupValues[1].trimIndent().trim() }.toList()
    assertTrue(parts.size >= 3)
    for (part in parts) assertContains(readme, part)
  }

  @Test fun `a pack from the jar of the game`() {
    val folder = Files.createTempDirectory("game")
    val jar = folder.resolve("game.jar")
    ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
      for (path in Surface.entries.flatMap { it.files }) { zip.putNextEntry(ZipEntry("assets/minecraft/shaders/$path")); zip.write((Game.core(path) ?: "of $path").toByteArray()) }
    }
    val argb = IntArray(256) { 0xFF808080.toInt() }
    // docs: pack
    val book = ShaderBook.read(File("examples/shaders.dream").readText())
    val pack = ShaderPack(book.shaders)
    val picture = pack.paint("ember", setOf(Surface.ITEM), argb)!!   // the same picture, with marks that the shader looks for
    val burning = pack.textColor("burning")!!                        // the color that a text needs to burn
    val game = GameShaders.read(jar)                                 // .minecraft/versions/26.3/26.3.jar
    // docs: end
    assertEquals(emptyList(), book.problems)
    assertEquals(256, picture.size); assertTrue(burning in 0..0xFFFFFF)
    assertEquals(10, game.size)
    // docs: write
    fun files() = pack.write(Quality.HIGH, game::get)   // `core/item.fsh` to its text, for assets/minecraft/shaders
    // docs: end
    if (Game.folder == null) assertFails { files() } else assertTrue("dreamMark" in files().getValue("core/item.fsh"))
    folder.toFile().deleteRecursively()
  }

  @Test fun `mistakes are the ones of the page`() {
    // docs: mistakes
    val book = ShaderBook.read("""
      shader blade
      fier
      shader aura
      ramp by (nois(x, y))
      shader good
      plasma
    """.trimIndent())
    val told = book.problems.joinToString("\n") { "line ${it.line}: ${it.message}. ${it.hint.orEmpty()}" }
    // docs: end
    assertEquals(setOf("good"), book.shaders.keys)
    println("MISTAKES\n$told\nEND")
    assertContains(readme, "```\n$told\n```")
  }

  /** The compiler needs no video card and no file of the game. */
  @Test fun `each effect alone compiles`() {
    val compiler = shaderc_compiler_initialize()
    val errors = ArrayList<String>()
    for (shader in Game.book.shaders.values) for (quality in Quality.entries.drop(1)) {
      val options = shaderc_compile_options_initialize()
      shaderc_compile_options_set_target_env(options, shaderc_target_env_opengl, shaderc_env_version_opengl_4_5)
      shaderc_compile_options_set_auto_bind_uniforms(options, true); shaderc_compile_options_set_auto_map_locations(options, true)
      val text = MemoryUtil.memUTF8(program(shader).replace(ShaderPack.alone(shader, Quality.HIGH), ShaderPack.alone(shader, quality)).trimStart(), false)
      val result = shaderc_compile_into_spv(compiler, text, shaderc_fragment_shader, MemoryUtil.memASCII("shader"), MemoryUtil.memASCII("main"), options)
      if (shaderc_result_get_compilation_status(result) != shaderc_compilation_status_success) errors += "${shader.name} $quality: ${shaderc_result_get_error_message(result)?.take(300)}"
      shaderc_result_release(result); shaderc_compile_options_release(options); MemoryUtil.memFree(text)
    }
    shaderc_compiler_release(compiler)
    assertTrue(errors.isEmpty(), "${errors.size}: ${errors.take(4).joinToString("\n")}")
  }

  @Test fun `each picture of the page has its words`() {
    assertTrue(gallery.size >= 12)
    for ((name, words) in gallery) {
      assertEquals(emptyList(), ShaderBook.read("shader $name\n$words").problems, name)
      assertTrue(File("docs/pictures/$name.gif").isFile, "$name is missing. Run ./gradlew test -Ddocs=write")
    }
  }

  @Test fun `draws the pictures of the page`() {
    assumeTrue(System.getProperty("docs") == "write")
    assertTrue(SDL_Init(SDL_INIT_VIDEO))
    SDL_GL_SetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION, 3); SDL_GL_SetAttribute(SDL_GL_CONTEXT_MINOR_VERSION, 3); SDL_GL_SetAttribute(SDL_GL_CONTEXT_PROFILE_MASK, SDL_GL_CONTEXT_PROFILE_CORE)
    val window = SDL_CreateWindow("pages", 64, 64, SDL_WINDOW_OPENGL or SDL_WINDOW_HIDDEN)
    val context = SDL_GL_CreateContext(window)
    GL.createCapabilities()
    glBindVertexArray(glGenVertexArrays())
    val size = 128
    glBindFramebuffer(GL_FRAMEBUFFER, glGenFramebuffers())
    glBindTexture(GL_TEXTURE_2D, glGenTextures())
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size, size, 0, GL_BGRA, GL_UNSIGNED_BYTE, null as IntArray?)
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, glGetInteger(GL_TEXTURE_BINDING_2D), 0)
    glViewport(0, 0, size, size)
    glBindTexture(GL_TEXTURE_2D, glGenTextures())
    for (key in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, key, GL_NEAREST)
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 16, 16, 0, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, SWORD)
    glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
    File("docs/pictures").mkdirs()
    val vertex = "#version 330\nout vec2 uv;\nvoid main() { uv = vec2(gl_VertexID & 1, gl_VertexID >> 1); gl_Position = vec4(uv * 2 - 1, 0, 1); }"
    for ((name, words) in gallery) {
      val shader = ShaderBook.read("shader $name\n$words").shaders.getValue(name)
      val program = glCreateProgram()
      for ((type, source) in listOf(GL_VERTEX_SHADER to vertex, GL_FRAGMENT_SHADER to program(shader))) {
        val one = glCreateShader(type); glShaderSource(one, source); glCompileShader(one)
        assertEquals(GL_TRUE, glGetShaderi(one, GL_COMPILE_STATUS), glGetShaderInfoLog(one)); glAttachShader(program, one)
      }
      glLinkProgram(program); glUseProgram(program)
      val frames = List(30) { frame ->
        glUniform1f(glGetUniformLocation(program, "time"), 1f + frame * 0.08f)
        glClearColor(0.09f, 0.10f, 0.13f, 1f); glClear(GL_COLOR_BUFFER_BIT); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        val pixels = IntArray(size * size); glReadPixels(0, 0, size, size, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, pixels)
        BufferedImage(size, size, BufferedImage.TYPE_INT_RGB).also { it.setRGB(0, 0, size, size, pixels, 0, size) }
      }
      assertEquals(GL_NO_ERROR, glGetError(), name)
      gif(File("docs/pictures/$name.gif"), frames, 8)
    }
    SDL_GL_DestroyContext(context); SDL_DestroyWindow(window)
  }

  private fun gif(file: File, frames: List<BufferedImage>, hundredths: Int) {
    file.delete()
    val writer = ImageIO.getImageWritersByFormatName("gif").next()
    ImageIO.createImageOutputStream(file).use { out ->
      writer.output = out
      writer.prepareWriteSequence(null)
      frames.forEachIndexed { at, frame ->
        val meta = writer.getDefaultImageMetadata(ImageTypeSpecifier(frame), null)
        val root = meta.getAsTree(meta.nativeMetadataFormatName) as IIOMetadataNode
        fun node(name: String) = (root.getElementsByTagName(name).item(0) ?: IIOMetadataNode(name).also(root::appendChild)) as IIOMetadataNode
        node("GraphicControlExtension").apply {
          for ((key, value) in listOf("disposalMethod" to "none", "userInputFlag" to "FALSE", "transparentColorFlag" to "FALSE", "delayTime" to "$hundredths", "transparentColorIndex" to "0")) setAttribute(key, value)
        }
        if (at == 0) node("ApplicationExtensions").appendChild(IIOMetadataNode("ApplicationExtension").apply {
          setAttribute("applicationID", "NETSCAPE"); setAttribute("authenticationCode", "2.0"); userObject = byteArrayOf(1, 0, 0)
        })
        meta.setFromTree(meta.nativeMetadataFormatName, root)
        writer.writeToSequence(IIOImage(frame, null, meta), null)
      }
      writer.endWriteSequence()
    }
    writer.dispose()
  }

  private companion object {
    /** A sword: `#` border, `a b c` blade from dark to light, `g` guard, `h` handle. */
    val SWORD: IntArray = """
      .............###
      ............#cb#
      ...........#cba#
      ..........#cba#.
      .........#cba#..
      ........#cba#...
      .......#cba#....
      ......#cba#.....
      .##..#cba#......
      .#g##cba#.......
      ..#ggba#........
      ...#gg#.........
      ..#h#gg#........
      .#h#.##g#.......
      #h#....##.......
      ##..............
    """.trimIndent().lines().joinToString("").map {
      when (it) { '#' -> 0xFF20242C; 'a' -> 0xFF6F7C92; 'b' -> 0xFFA9B6CA; 'c' -> 0xFFE8F0FA; 'g' -> 0xFFC89A3C; 'h' -> 0xFF7A4A28; else -> 0L }.toInt()
    }.toIntArray()
  }
}
