import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("jvm") version "2.4.21"
  id("maven-publish")
}

group = "io.github.vernearth"
version = "0.1.0"

repositories {
  mavenLocal { content { includeGroup("io.github.vernearth") } }
  mavenCentral()
}

dependencies {
  testImplementation(kotlin("test"))
  testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
  // the compiler of shaders that the game uses, and a window that is not shown to draw them
  for (part in listOf("lwjgl", "lwjgl-shaderc", "lwjgl-opengl", "lwjgl-sdl")) {
    testImplementation("org.lwjgl:$part:3.4.3")
    testRuntimeOnly("org.lwjgl:$part:3.4.3:natives-windows")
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
  // `game`: folder with the shaders of the game, `others`: with the ones of a pack, `shots`: where the pictures go
  for (name in listOf("game", "others", "shots", "pack")) System.getProperty(name)?.let { systemProperty(name, it) }
  jvmArgs("--enable-native-access=ALL-UNNAMED")
  testLogging { showStandardStreams = true }
}

publishing {
  publications.create<MavenPublication>("library") {
    artifactId = "shader-library"
    from(components["java"])
  }
}
