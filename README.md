<img src="docs/banner.svg" width="100%" alt="Lucid Shader. Shaders written with words">

# Lucid Shader

Writes shaders of Minecraft resource packs with words: fire, nebulas, holograms and letters that move, on items, mobs, texts, menus, screens and blocks. For Minecraft 26.3, written
in Kotlin, with no dependency.

```
shader ember
brightness 45
fire on bright strength 90
```

Each line is one step over what the line before left. Players need no mod: everything goes inside the resource pack.

**[Gallery](#gallery)** · **[What you get](#what-you-get)** · **[How it works](#how-it-works)** · **[In your program](#in-your-program)** · **[Outside the game](#outside-the-game)** · **[Mistakes](#mistakes)** · **[Install](#using-it)** · **[Every word](docs/shaders.md)**

## Gallery

The same sword, drawn by the video card with the words beside it. In these pictures `;` separates the lines.

| | Words | | Words |
|---|---|---|---|
| <img src="docs/pictures/fire.gif" width="112" alt=""> | `fire` | <img src="docs/pictures/nebula.gif" width="112" alt=""> | `nebula` |
| <img src="docs/pictures/hologram.gif" width="112" alt=""> | `hologram` | <img src="docs/pictures/lava.gif" width="112" alt=""> | `lava on bright` |
| <img src="docs/pictures/dissolve.gif" width="112" alt=""> | `dissolve #BF26FF #FFD9FF` | <img src="docs/pictures/ice.gif" width="112" alt=""> | `ice strength 80` |
| <img src="docs/pictures/rainbow.gif" width="112" alt=""> | `rainbow strength 60` | <img src="docs/pictures/energy.gif" width="112" alt=""> | `energy` |
| <img src="docs/pictures/metal.gif" width="112" alt=""> | `metal #6a3a10 #e0a030 #fff4c0` | <img src="docs/pictures/glitch.gif" width="112" alt=""> | `glitch; lines` |
| <img src="docs/pictures/ember.gif" width="112" alt=""> | `brightness 45; fire on bright strength 90` | <img src="docs/pictures/own.gif" width="112" alt=""> | `ramp #0a1a4a #20c0b0 #f0ffe0 by (cloud(x * 0.25, y * 0.25 + t))` |

## What you get

- **54 effects**, and formulas for your own.
- **Every place that the game draws.** Items, mobs, texts, menus, screens and blocks.
- **Only what you mark.** An effect may take the whole picture, only its light parts, an outline around it, or the pixels that you choose.
- **Numbers from the server.** A text or an armor says how full a bar is, or when a flash starts, inside its color. No mod and no extra packet.
- **Five qualities.** The same effects from maximum to minimum, one pack for each, so each player may have the one that their computer handles.
- **Measured.** [The guide](docs/shaders.md) has the time that each effect takes on a weak video card, and one that costs too much gets a warning.
- **Clear mistakes.** Each one has its line and a hint, and the other effects still work.

## How it works

1. `ShaderBook` reads the words and turns them into GLSL.
2. `paint` gives each opaque pixel a color that no picture has. It says which effect the pixel has, and how the pixel was.
3. `write` puts the effects inside the shaders of the game, only the ones that were used.
4. In the game, a pixel with a mark runs its effect. All the others pay for one comparison.

The shaders of the game belong to Mojang, so they are not here: `GameShaders` reads them from your own copy.

## In your program

```kotlin
val book = ShaderBook.read(File("examples/shaders.dream").readText())
val pack = ShaderPack(book.shaders)
val picture = pack.paint("ember", setOf(Surface.ITEM), argb)!!   // the same picture, with marks that the shader looks for
val burning = pack.textColor("burning")!!                        // the color that a text needs to burn
val game = GameShaders.read(jar)                                 // .minecraft/versions/26.3/26.3.jar
```

`argb` has the pixels of the picture. After all the pictures are painted, write the shaders:

```kotlin
fun files() = pack.write(Quality.HIGH, game::get)   // `core/item.fsh` to its text, for assets/minecraft/shaders
```

When your pack already changes one of these shaders, give yours in place of the one of the game.

## Outside the game

`ShaderPack.alone` gives one effect for any program in GLSL. The gallery is drawn with this:

```kotlin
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
```

## Mistakes

```kotlin
val book = ShaderBook.read("""
  shader blade
  fier
  shader aura
  ramp by (nois(x, y))
  shader good
  plasma
""".trimIndent())
val told = book.problems.joinToString("\n") { "line ${it.line}: ${it.message}. ${it.hint.orEmpty()}" }
```

```
line 2: 'fier' is not an effect. did you mean fire?
line 4: the function 'nois' does not exist. did you mean noise?
```

## Limits

- It knows the shaders of Minecraft 26.3. With another version, `write` stops and says what it did not find.
- Sodium does not run the shaders of blocks. Items, mobs, texts and menus work with it.
- With a shader pack of Iris or OptiFine turned on, that one takes the place of these.

## Using it

It needs Java 25. It is not on Maven Central yet, so build it first:

```sh
git clone https://github.com/uinnn/LucidShader
cd LucidShader
./gradlew publishToMavenLocal
```

```kotlin
repositories {
  mavenLocal()
  mavenCentral()
}

dependencies {
  implementation("io.github.uinnn:lucid-shader:0.1.0")
}
```

The classes are in `net.vernearth.shader`. The version is 0.1, so names may still change.

`./gradlew test` checks the words, compiles each effect alone, and runs the examples of this page. With `-Dgame=<folder>`, the `assets/minecraft/shaders` of an opened jar of the
game, it also compiles every effect in every way that the game does. `-Dshots=<folder>` measures and draws them.

See also [Lucid Paint](https://github.com/uinnn/LucidPaint), that paints textures with words, and [Lucid Sound](https://github.com/uinnn/LucidSound), that makes sounds with them.

## License

[MIT](LICENSE). This project is not from Mojang or Microsoft.
