package net.vernearth.shader

import java.nio.file.Path
import java.util.zip.ZipFile

/** The shaders of the game. They belong to Mojang, so they do not come with this library: they are read from a copy of the game. */
object GameShaders {
  /** By path (`core/item.fsh`), from the jar of the game, such as `.minecraft/versions/26.3/26.3.jar`. */
  fun read(jar: Path): Map<String, String> = ZipFile(jar.toFile()).use { zip ->
    Surface.entries.flatMap { it.files }.associateWith { path ->
      val entry = zip.getEntry("assets/minecraft/shaders/$path") ?: throw ShaderMistake("$jar has no $path: it has to be the jar of the game, ${ShaderPack.GAME}")
      zip.getInputStream(entry).use { it.readBytes().decodeToString() }
    }
  }
}
