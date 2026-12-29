package net.vernearth.shader

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.*
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL33C.*
import org.lwjgl.sdl.SDLInit.*
import org.lwjgl.sdl.SDLVideo.*

/** Draws with the real video card, in a window that is not shown: how each effect looks, and how long it takes. */
class DrawTest {
  private val vertex = """#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) out float d0; layout(location = 1) out float d1; layout(location = 2) out vec4 light; layout(location = 3) out vec4 lightMap; layout(location = 4) out vec4 overlay; layout(location = 5) out vec2 uv; layout(location = 7) out vec3 dreamCorner; layout(location = 8) flat out vec3 dreamSent; layout(location = 9) flat out int dreamClose;
uniform float many; uniform vec3 given; uniform float turned;
void main() { vec2 p = vec2(gl_VertexID & 1, gl_VertexID >> 1); gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); uv = p * many; vec2 q = p; for (int i = 0; i < int(turned); i++) q = vec2(q.y, 1.0 - q.x); dreamCorner = vec3(q, 0.35 + p.x * 0.6); dreamSent = given; dreamClose = 1; d0 = d1 = 1.0; light = lightMap = vec4(1.0); overlay = vec4(1.0); }"""

  private fun program(fragment: String): Int {
    val program = glCreateProgram()
    for ((type, source) in listOf(GL_VERTEX_SHADER to vertex, GL_FRAGMENT_SHADER to fragment)) {
      val shader = glCreateShader(type)
      glShaderSource(shader, source); glCompileShader(shader)
      assertEquals(GL_TRUE, glGetShaderi(shader, GL_COMPILE_STATUS), glGetShaderInfoLog(shader))
      glAttachShader(program, shader)
    }
    glLinkProgram(program)
    assertEquals(GL_TRUE, glGetProgrami(program, GL_LINK_STATUS), glGetProgramInfoLog(program))
    return program
  }

  /** The blocks of numbers that the game gives, all zero but for the ones that matter. */
  private fun fill(program: Int, time: Float) {
    val values = mapOf("ColorModulator" to floatArrayOf(1f, 1f, 1f, 1f), "GameTime" to floatArrayOf(time / 1200f), "FogEnvironmentalStart" to floatArrayOf(1e6f), "FogEnvironmentalEnd" to floatArrayOf(2e6f), "FogRenderDistanceStart" to floatArrayOf(1e6f), "FogRenderDistanceEnd" to floatArrayOf(2e6f))
    for (block in 0 until glGetProgrami(program, GL_ACTIVE_UNIFORM_BLOCKS)) {
      glUniformBlockBinding(program, block, block)
      val buffer = glGenBuffers()
      glBindBuffer(GL_UNIFORM_BUFFER, buffer)
      glBufferData(GL_UNIFORM_BUFFER, ByteArray(glGetActiveUniformBlocki(program, block, GL_UNIFORM_BLOCK_DATA_SIZE)).let { org.lwjgl.BufferUtils.createByteBuffer(it.size) }, GL_DYNAMIC_DRAW)
      values.forEach { (name, value) ->
        val index = glGetUniformIndices(program, name)
        if (index != GL_INVALID_INDEX && glGetActiveUniformsi(program, index, GL_UNIFORM_BLOCK_INDEX) == block) glBufferSubData(GL_UNIFORM_BUFFER, glGetActiveUniformsi(program, index, GL_UNIFORM_OFFSET).toLong(), value)
      }
      glBindBufferBase(GL_UNIFORM_BUFFER, block, buffer)
    }
  }

  private fun texture(pixels: IntArray, size: Int): Int {
    val id = glGenTextures()
    glBindTexture(GL_TEXTURE_2D, id)
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size, size, 0, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, pixels)
    for (side in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, side, GL_NEAREST)
    return id
  }

  private fun target(width: Int, height: Int) {
    glBindFramebuffer(GL_FRAMEBUFFER, glGenFramebuffers())
    val color = glGenTextures()
    glBindTexture(GL_TEXTURE_2D, color)
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, 0L)
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, color, 0)
    glViewport(0, 0, width, height)
  }

  /** Milliseconds to cover a Full HD screen once: the middle of several tries. */
  private fun cost(program: Int, texture: Int): Double {
    glUseProgram(program); fill(program, 5f)
    glUniform1f(glGetUniformLocation(program, "many"), 1f)
    glBindTexture(GL_TEXTURE_2D, texture)
    val query = glGenQueries()
    return List(7) {
      glBeginQuery(GL_TIME_ELAPSED, query)
      repeat(12) { glDrawArrays(GL_TRIANGLE_STRIP, 0, 4) }
      glEndQuery(GL_TIME_ELAPSED)
      glGetQueryObjectui64(query, GL_QUERY_RESULT) / 12e6
    }.sorted()[3]
  }

  @Test fun `draws every word and tells its cost`() {
    val shots = System.getProperty("shots")?.let(Path::of)
    assumeTrue(Game.folder != null && shots != null)
    val (window, context) = open()
    // A gem of 16x16 with light, shadow and two colors, so what is kept of the drawing can be seen.
    val gem = IntArray(256) { i ->
      val x = i % 16 - 7.5; val y = i / 16 - 7.5
      val far = Math.abs(x) + Math.abs(y)
      val light = (0.55 - x * 0.03 + y * 0.03 + if (far < 4) 0.25 else 0.0).coerceIn(0.0, 1.0)
      if (far > 9) 0 else (255 shl 24) or ((light * 230).toInt() shl 16) or ((light * (if (x > 0) 120 else 200)).toInt() shl 8) or (light * 90).toInt()
    }
    val plain = IntArray(256) { (255 shl 24) or 0x808080 }
    val vanilla = program(Game.included(Game.core("core/item.fsh")!!))
    val names = Game.words.keys.filterNot { it in Words.LETTERS }

    // Cost: first the pixels that are of no effect, in a pack that has all of them.
    fun pack() = ShaderPack(Game.book.shaders)
    val full = pack()
    names.forEach { full.paint(it, setOf(Surface.ITEM), gem) }
    val all = program(Game.included(full.write(base = Game::core).getValue("core/item.fsh")))
    target(1920, 1080)
    val untouched = texture(plain, 16)
    cost(vanilla, untouched)
    val before = cost(vanilla, untouched)
    val levels = Quality.entries.drop(1).reversed()
    val common = levels.associateWith { cost(program(Game.included(full.write(it, Game::core).getValue("core/item.fsh"))), untouched) }
    val lines = ArrayList<String>()
    lines += "%-14s".format("ms") + levels.joinToString("") { "%9s".format(it.name.lowercase()) } + "   weight"
    lines += "%-14s %8.3f".format("game", before)
    lines += "%-14s".format("no effect") + common.values.joinToString("") { "%9.3f".format(it) }
    val costs = names.associateWith { name ->
      val pack = pack()
      val marked = texture(pack.paint(name, setOf(Surface.ITEM), plain)!!, 16)
      // Many are the same in more than one quality.
      val known = HashMap<String, Double>()
      levels.map { level -> pack.write(level, Game::core).getValue("core/item.fsh").let { source -> known.getOrPut(source.replace(Regex("DREAM_LEVEL \\d")) { if ("dreamFine(" in source.substringAfter("vec4 dream_") || "dreamCloud(" in source.substringAfter("vec4 dream_")) it.value else "" }) { cost(program(Game.included(source)), marked) } } }
    }
    costs.entries.sortedByDescending { it.value[0] }.forEach { (name, all) -> lines += "%-14s".format(name) + all.joinToString("") { "%9.3f".format(it) } + "%9d".format(Game.book.shaders.getValue(name).weight) }
    val sums = levels.indices.map { n -> costs.values.sumOf { it[n] } }
    lines += "%-14s".format("sum") + sums.joinToString("") { "%9.3f".format(it) }
    Files.createDirectories(shots!!)
    Files.writeString(shots.resolve("cost.txt"), lines.joinToString("\n"))

    // Pictures: a row for each effect, at four times.
    val cell = 96
    val sheet = BufferedImage(3 * (150 + 4 * cell), (names.size + 2) / 3 * cell, BufferedImage.TYPE_INT_RGB)
    val pen = sheet.createGraphics()
    pen.color = java.awt.Color(0x30343C); pen.fillRect(0, 0, sheet.width, sheet.height); pen.color = java.awt.Color.WHITE
    target(cell, cell)
    glUseProgram(all)
    glUniform1f(glGetUniformLocation(all, "many"), 1f)
    val given = glGetUniformLocation(all, "given")
    val blank = HashSet<String>()
    names.forEachIndexed { i, name ->
      val left = i % 3 * (150 + 4 * cell); val top = i / 3 * cell
      pen.drawString(name, left + 8, top + cell / 2)
      glBindTexture(GL_TEXTURE_2D, texture(full.paint(name, setOf(Surface.ITEM), gem)!!, 16))
      var seen = 0
      for ((n, time) in listOf(0.4f, 1.3f, 2.2f, 3.1f).withIndex()) {
        fill(all, time)
        // The level goes down and the moment is the start, to see both.
        if (given >= 0) glUniform3f(given, 1f - time / 4f, time / 4f, 0f)
        glClearColor(0f, 0f, 0f, 0f); glClear(GL_COLOR_BUFFER_BIT)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        val pixels = IntArray(cell * cell)
        glReadPixels(0, 0, cell, cell, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, pixels)
        seen += pixels.count { it ushr 24 > 0 }
        pen.drawImage(BufferedImage(cell, cell, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, cell, cell, pixels, 0, cell) }, left + 150 + n * cell, top, null)
      }
      if (seen == 0) blank += name
    }
    ImageIO.write(sheet, "png", shots.resolve("effects.png").toFile())
    assertEquals(GL_NO_ERROR, glGetError())
    assertEquals(emptySet(), blank, "nothing was drawn")
    // What is not of an effect cannot pay for the ones that exist.
    common.forEach { (level, now) -> assertTrue(now < before * 2.5, "a common pixel went from $before to $now ms in $level") }
    // Each quality has to be worth it.
    val heavy = costs.values.filter { it[0] > 0.9 }
    for ((n, level) in levels.withIndex().drop(1)) {
      val (now, more) = heavy.sumOf { it[n] } to heavy.sumOf { it[n - 1] }
      assertTrue(now < more * 0.985, "the heavy effects cost $now in $level and $more in ${levels[n - 1]}")
      costs.forEach { (name, all) -> assertTrue(all[n] < all[n - 1] * 1.05 + 0.02, "$name costs more in $level: $all") }
    }
    SDL_GL_DestroyContext(context); SDL_DestroyWindow(window); SDL_Quit()
  }

  @Test fun `follows the picture from any corner`() {
    assumeTrue(Game.folder != null)
    val (window, context) = open()
    val pack = ShaderPack(ShaderBook.read("shader a\nr = px\ng = py\nb = 0.2").shaders)
    val marked = texture(pack.paint("a", setOf(Surface.ITEM), IntArray(256) { (255 shl 24) or 0x808080 })!!, 16)
    val program = program(Game.included(pack.write(base = Game::core).getValue("core/item.fsh")))
    target(32, 32); glUseProgram(program); fill(program, 1f)
    glUniform1f(glGetUniformLocation(program, "many"), 1f)
    glBindTexture(GL_TEXTURE_2D, marked)
    val seen = List(4) { turn ->
      glUniform1f(glGetUniformLocation(program, "turned"), turn.toFloat())
      glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
      IntArray(1024).also { glReadPixels(0, 0, 32, 32, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, it) }
    }
    SDL_GL_DestroyContext(context); SDL_DestroyWindow(window)
    println(seen.joinToString { "%06x %06x".format(it[31] and 0xFFFFFF, it[31 * 32] and 0xFFFFFF) })
    assertTrue((seen[0][31] shr 16 and 255) > 200 && (seen[0][31] shr 8 and 255) < 50, "the place is not the one of the picture")
    seen.drop(1).forEach { other -> assertTrue(other.indices.all { i -> (0..16 step 8).all { Math.abs((other[i] shr it and 255) - (seen[0][i] shr it and 255)) < 4 } }) }
  }

  /** A window that nobody sees, only to have the video card. */
  private fun open(): Pair<Long, Long> {
    assertTrue(SDL_Init(SDL_INIT_VIDEO))
    SDL_GL_SetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION, 3); SDL_GL_SetAttribute(SDL_GL_CONTEXT_MINOR_VERSION, 3); SDL_GL_SetAttribute(SDL_GL_CONTEXT_PROFILE_MASK, SDL_GL_CONTEXT_PROFILE_CORE)
    val window = SDL_CreateWindow("effects", 64, 64, SDL_WINDOW_OPENGL or SDL_WINDOW_HIDDEN)
    val context = SDL_GL_CreateContext(window)
    GL.createCapabilities()
    println("video card: ${glGetString(GL_RENDERER)}")
    glBindVertexArray(glGenVertexArrays())
    return window to context
  }

  @Test fun `draws the marked pictures of a finished pack`() {
    val shots = System.getProperty("shots")?.let(Path::of)
    assumeTrue(Game.folder != null && Game.pack != null && shots != null)
    val (window, context) = open()
    val program = program(Game.included(Files.readString(Game.pack!!.resolve("assets/minecraft/shaders/core/item.fsh"))))
    val pictures = Files.walk(Game.pack!!).use { all -> all.filter { it.toString().endsWith(".png") && "item" in it.toString() }.toList() }.map { it to ImageIO.read(it.toFile()) }
      .filter { (_, image) -> image.width == image.height && image.getRGB(0, 0, image.width, image.height, null, 0, image.width).let { all -> all.count { it ushr 24 == 255 && ShaderPack.unmark(it) != null } * 2 > all.count { it ushr 24 == 255 } } }
    assertTrue(pictures.isNotEmpty())
    val cell = 160
    val sheet = BufferedImage(6 * cell, pictures.size * cell, BufferedImage.TYPE_INT_RGB)
    val pen = sheet.createGraphics().also { it.color = java.awt.Color(0x30343C); it.fillRect(0, 0, sheet.width, sheet.height) }
    target(cell, cell); glUseProgram(program); glUniform1f(glGetUniformLocation(program, "many"), 1f)
    pictures.forEachIndexed { row, (path, image) ->
      println("row ${row + 1}: ${path.fileName}")
      glBindTexture(GL_TEXTURE_2D, texture(image.getRGB(0, 0, image.width, image.height, null, 0, image.width), image.width))
      repeat(6) { n ->
        fill(program, 0.4f + n * 0.9f)
        glClearColor(0f, 0f, 0f, 0f); glClear(GL_COLOR_BUFFER_BIT); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        val pixels = IntArray(cell * cell)
        glReadPixels(0, 0, cell, cell, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, pixels)
        val drawn = BufferedImage(cell, cell, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, cell, cell, pixels, 0, cell) }
        pen.drawImage(drawn, n * cell, row * cell, null)
      }
    }
    ImageIO.write(sheet, "png", shots!!.resolve("pack.png").toFile())
    SDL_GL_DestroyContext(context); SDL_DestroyWindow(window)
  }
}
