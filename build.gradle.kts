import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("jvm") version "2.4.21"
  id("maven-publish")
}

group = "io.github.uinnn"
version = "0.1.0"

repositories {
  mavenCentral()
}

val system = System.getProperty("os.name").lowercase()
val natives = "natives-" + (if ("win" in system) "windows" else if ("mac" in system) "macos" else "linux") + (if (System.getProperty("os.arch") == "aarch64") "-arm64" else "")

dependencies {
  testImplementation(kotlin("test"))
  testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
  // the compiler of shaders that the game uses, and a window that is not shown to draw them
  for (part in listOf("lwjgl", "lwjgl-shaderc", "lwjgl-opengl", "lwjgl-sdl")) {
    testImplementation("org.lwjgl:$part:3.4.3")
    testRuntimeOnly("org.lwjgl:$part:3.4.3:$natives")
  }
}

java {
  withSourcesJar()
  sourceCompatibility = JavaVersion.VERSION_25
  targetCompatibility = JavaVersion.VERSION_25
}

kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_25 } }

tasks.test {
  useJUnitPlatform()
  // PagesTest reads them
  inputs.files("README.md")
  inputs.dir("docs")
  inputs.dir("examples")
  // `game`: folder with the shaders of the game, `others`: with the ones of a pack, `shots`: where the pictures go
  for (name in listOf("game", "others", "shots", "pack", "docs")) System.getProperty(name)?.let { systemProperty(name, it) }
  jvmArgs("--enable-native-access=ALL-UNNAMED")
  testLogging { showStandardStreams = true }
}

publishing {
  publications.create<MavenPublication>("library") {
    artifactId = "lucid-shader"
    from(components["java"])
    pom {
      name = "lucid-shader"
      description = "Shaders of Minecraft resource packs written with words, for Kotlin"
      url = "https://github.com/uinnn/LucidShader"
      licenses { license { name = "MIT License"; url = "https://opensource.org/licenses/MIT" } }
      developers { developer { id = "carrara"; name = "carrara" } }
      scm { url = "https://github.com/uinnn/LucidShader" }
    }
  }
}
