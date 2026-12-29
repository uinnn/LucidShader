package net.vernearth.shader

import kotlin.test.*

class ShaderBookTest {
  private fun problem(text: String) = ShaderBook.read(text).problems.single()

  @Test fun `reads effects with colors, numbers and options`() {
    val book = ShaderBook.read("# a note\nshader ember\nfire #ff0000 #00ff00 speed 2 on bright  # only the blade\nstars 5\n\nshader ghost\nhologram\ndissolve 30%")
    assertEquals(emptyList(), book.problems)
    assertEquals(setOf("ember", "ghost"), book.shaders.keys)
    assertTrue(book.shaders.getValue("ember").needsColors)
    assertTrue(book.shaders.getValue("ghost").isClear)
  }

  @Test fun `only asks for the colors of the picture when they are seen`() {
    fun needs(body: String) = ShaderBook.read("shader a\n$body").shaders.getValue("a").needsColors
    assertFalse(needs("fire"))
    assertFalse(needs("fire\nshine"))
    assertFalse(needs("tint #ff0000"))
    assertTrue(needs("fade 40"))
    assertTrue(needs("hide when (y % 2 < 1)"))
    assertTrue(needs("shine"))
    assertTrue(needs("fire strength 50"))
    assertTrue(needs("r = r * 2"))
    assertTrue(needs("hue speed 1"))
  }

  @Test fun `tells mistakes with the line and a hint`() {
    assertEquals(ShaderProblem(2, "'fier' is not an effect", "did you mean fire?"), problem("shader a\nfier"))
    assertEquals("did you mean noise?", problem("shader a\nramp by (nois(x, y))").hint)
    assertEquals("'speed' needs a number".replace("'", ""), problem("shader a\nfire speed fast").message.substringBefore(", not"))
    assertEquals("this effect takes 3 colors, not 4", problem("shader a\nfire #000000 #000000 #000000 #000000").message)
    assertEquals("noise asks for 2 values, not 1", problem("shader a\nr = noise(x)").message)
    assertEquals("the shader a has no effect", problem("shader a").message)
    assertEquals("the first line must be: shader <name>", problem("fire").message)
    assertTrue(problem("shader a\nnebula\nnebula\nnebula").isWarning)
  }

  @Test fun `one mistake does not take the others away`() {
    val book = ShaderBook.read("shader bad\nfier\nshader good\nfire")
    assertEquals(setOf("good"), book.shaders.keys)
  }

  @Test fun `formulas become glsl`() {
    fun glsl(text: String) = Formula.read(text, Formula.VARIABLES.keys).number
    assertEquals("(p.x + (p.y * 2.0))", glsl("x + y * 2"))
    assertEquals("mod(p.x, 2.0)", glsl("x % 2"))
    assertEquals("float((p.x < 3.0))", glsl("x < 3"))
    assertEquals("(((p.x < 3.0) && (t != 0.0)) ? 1.0 : 0.0)", glsl("x < 3 && t ? 1 : 0"))
    assertEquals("(-pow(max(p.x, 0.0), 2.0))", glsl("-x^2"))
    assertFailsWith<ShaderMistake> { glsl("x +") }
    assertFailsWith<ShaderMistake> { glsl("(x") }
    assertFailsWith<ShaderMistake> { glsl("x y") }
  }

  @Test fun `marks go and come back`() {
    for (value in 0 until ShaderPack.ROWS * ShaderPack.SHADES) assertEquals(value, ShaderPack.unmark(ShaderPack.mark(value)))
    assertNull(ShaderPack.unmark(0xFFFFFFFF.toInt()))
  }

  @Test fun `paints only whole pixels and shares the space`() {
    val pack = ShaderPack(ShaderBook.read("shader a\nshine\nshader b\nfire\nshader c\nfade 40").shaders)
    val picture = intArrayOf(0xFFFF0000.toInt(), 0x80FF0000.toInt(), 0, 0xFF00FF00.toInt())
    val one = pack.paint("a", setOf(Surface.ITEM), picture)!!
    assertEquals(listOf(picture[1], picture[2]), one.slice(1..2))
    assertNotEquals(one[0], one[3])
    assertContentEquals(one, pack.paint("a", setOf(Surface.ITEM), picture))
    assertEquals(0x01000000, pack.paint("c", setOf(Surface.ITEM), picture)!![2])
    assertNull(pack.paint("nobody", setOf(Surface.ITEM), picture))
    assertFailsWith<ShaderMistake> { pack.write { null } }
    if (Game.folder != null) assertEquals(setOf("core/item.fsh"), pack.write(base = Game::core).keys)
  }

  @Test fun `a picture with many colors keeps close ones`() {
    val many = List(1000) { it * 16777 and 0xFFFFFF }
    val few = Palette.reduce(many, 32)
    assertTrue(few.values.toSet().size <= 32)
    assertEquals(many.toSet(), few.keys)
  }

  @Test fun `the color of a text never changes`() {
    val one = ShaderPack(ShaderBook.read("shader a\nfor text\nfire").shaders).textColor("a")
    val two = ShaderPack(ShaderBook.read("shader z\nfor text\nice\nshader a\nfor text\nfire").shaders)
    assertEquals(one, two.textColor("a"))
    assertNotEquals(two.textColor("z"), two.textColor("a"))
  }
}
