package net.vernearth.shader

/**
 * A word of the language: [code] changes `c`, the color of the pixel, or leaves in `n` the color that is mixed over it.
 * It can use `q` (the place, with `size`), `s` (the time, with `speed`), `A`, `B`, `D` (the colors), `N1`, `N2` (the numbers) and `k` (the strength).
 */
internal class Word(
  val about: String,
  /** What the video card pays, in the same measure of the formulas. */
  val weight: Int,
  val code: String,
  val colors: List<Int> = emptyList(),
  val numbers: List<Double> = emptyList(),
  /** 0 is lit by the world and 1 shines by itself. */
  val glow: Double = 0.0,
  val kind: Kind = Kind.COVER,
) {
  enum class Kind {
    /** Mixes `n` over the color. */
    COVER,
    /** Adds `n` as light. */
    LIGHT,
    /** Changes `c` or `p` by itself. */
    CHANGE,
  }
}

internal object Words {
  private val COVER = Word.Kind.COVER
  private val LIGHT = Word.Kind.LIGHT
  private val CHANGE = Word.Kind.CHANGE

  val ALL: Map<String, Word> = linkedMapOf(
    // Materials that move
    "fire" to Word("flames that go up", 26, "n = dreamRamp(A, B, D, dreamNoise(vec2(q.x * 0.5, q.y * 0.35 + s * 2.5)) * 0.65 + dreamNoise(vec2(q.x, q.y * 0.8 + s * 5.0)) * 0.35);", listOf(0x99140D, 0xFF7A14, 0xFFF4B0), glow = 1.0),
    "lava" to Word("thick rock that melts and turns", 28, "float bend = dreamNoise(q * 0.3 + s * 0.4); n = dreamRamp(A, B, D, dreamNoise(q * 0.45 + bend * 3.0 - vec2(0.0, s * 0.8)));", listOf(0x240A08, 0xD9360B, 0xFFC94A), glow = 0.9),
    "nebula" to Word("clouds of the space, with stars", 60, "float bend = dreamNoise(q * 0.16 + s * 0.2), gas = dreamCloud(q * 0.22 + bend * 2.2 - vec2(s * 0.25, 0.0)); n = dreamRamp(A, B, D, gas * 0.7 + bend * 0.3) + dreamStars(q, s, 0.985);", listOf(0x08051A, 0x52198C, 0x3FA9E0), glow = 1.0),
    "water" to Word("light that dances under the water", 34, "vec2 e = q * 0.35; e += vec2(dreamNoise(e + s * 0.7), dreamNoise(e + 9.0 - s * 0.6)) * 1.4; float net = 1.0 - abs(dreamNoise(e) - 0.5) * 2.0; n = mix(mix(A, B, net), D, smoothstep(0.8, 1.0, net));", listOf(0x0B3A66, 0x2A8FC2, 0xD8FBFF), glow = 0.3),
    "ice" to Word("cracks and a shine that passes", 30, "float body = dreamNoise(q * 0.4), crack = 1.0 - smoothstep(0.0, 0.09, abs(dreamNoise(q * 0.6 + 4.0) - 0.5)); n = mix(mix(A, B, body), D, clamp(crack * 0.7 + pow(dreamWave((q.x + q.y) * 0.35 - s * 1.6), 10.0) * 0.6, 0.0, 1.0));", listOf(0x5FA8E0, 0xA8DCFF, 0xFFFFFF), glow = 0.35),
    "smoke" to Word("slow clouds", 38, "float bend = dreamNoise(q * 0.2 + s * 0.5); n = mix(A, B, smoothstep(0.32, 0.62, dreamCloud(vec2(q.x * 0.28 + bend * 1.8, q.y * 0.17 + s * 0.9))));", listOf(0x14121A, 0xA9A4BA)),
    "plasma" to Word("soft colors that mix", 14, "float v = sin(q.x * 0.5 + s) + sin(q.y * 0.4 - s * 1.3) + sin((q.x + q.y) * 0.3 + s * 0.7) + sin(length(q - 8.0) * 0.6 - s); n = dreamRamp(A, B, D, v * 0.125 + 0.5);", listOf(0x3A0CA3, 0xF72585, 0x4CC9F0), glow = 0.8),
    "energy" to Word("lightning that never stops", 28, "float bolt = abs(dreamNoise(vec2(q.x * 0.35, q.y * 0.35 - s * 1.5) + dreamNoise(q * 0.8 + s * 2.0) * 0.8) - 0.5); n = mix(mix(A, B, smoothstep(0.3, 0.05, bolt)), D, smoothstep(0.07, 0.0, bolt));", listOf(0x0A0F2E, 0x2F6BFF, 0xE8F6FF), glow = 1.0),
    "rainbow" to Word("every color, one after the other", 7, "n = 0.55 + 0.45 * cos((q.x + q.y) * 0.3 - s * 2.0 + vec3(0.0, 2.1, 4.2));", glow = 0.6),
    "metal" to Word("polished metal with a light that slides", 8, "float m = dreamWave((q.x - q.y) * 0.5 + s) * 0.5 + gray * 0.7; n = dreamRamp(A, B, D, m);", listOf(0x3B4252, 0xA9B4C6, 0xFFFFFF), glow = 0.2),
    // Light over what is drawn
    "stars" to Word("small lights that blink", 9, "n = A * dreamStars(q, s, 1.0 - N1 * 0.01);", listOf(0xFFFFFF), listOf(6.0), 1.0, LIGHT),
    "shine" to Word("a band of light that passes", 6, "n = A * pow(dreamWave((q.x + q.y) * 0.3 - s * 3.0), N1);", listOf(0xFFFFFF), listOf(12.0), 0.8, LIGHT),
    "pulse" to Word("a light that breathes", 4, "n = A * dreamWave(s * 3.0) * 0.6;", listOf(0xFFFFFF), glow = 0.8, kind = LIGHT),
    // Color
    "ramp" to Word("from one color to the others, as `by` goes from 0 to 1 (the brightness of the drawing without it)", 5, "n = dreamRamp(A, B, D, BY);", listOf(0x101018, 0x8888AA, 0xFFFFFF)),
    "tint" to Word("one color, keeping the light and shadow of the drawing", 3, "n = A * (0.35 + gray * 1.1);", listOf(0x7FB4FF)),
    "paint" to Word("one flat color", 1, "n = A;", listOf(0xFFFFFF)),
    "brightness" to Word("lighter or darker, in %", 1, "c.rgb *= mix(1.0, N1 * 0.01, k);", numbers = listOf(130.0), kind = CHANGE),
    "contrast" to Word("in %", 1, "c.rgb = mix(c.rgb, (c.rgb - 0.5) * N1 * 0.01 + 0.5, k);", numbers = listOf(130.0), kind = CHANGE),
    "saturation" to Word("in %, 0 is gray", 2, "c.rgb = mix(c.rgb, mix(vec3(dot(c.rgb, vec3(0.3, 0.59, 0.11))), c.rgb, N1 * 0.01), k);", numbers = listOf(150.0), kind = CHANGE),
    "hue" to Word("turns the colors, in degrees; with `speed` alone it never stops", 6, "c.rgb = mix(c.rgb, dreamHue(c.rgb, N1 * 0.01745 + s), k);", numbers = listOf(0.0), kind = CHANGE),
    "steps" to Word("few tones, like an old drawing", 2, "c.rgb = mix(c.rgb, floor(c.rgb * N1 + 0.5) / N1, k);", numbers = listOf(4.0), kind = CHANGE),
    // Presence
    "hologram" to Word("projected light, with lines and faults", 14, "float line = 0.8 + 0.2 * sin(q.y * 3.1416 - s * 6.0), fault = dreamHash(vec2(floor(s * 12.0), 3.0)) > 0.93 ? 0.45 : 1.0; n = (A * (0.6 + gray * 1.1) * line + smoothstep(0.8, 1.0, sin(q.y * 0.35 - s * 2.0)) * 0.55) * fault; c.a *= mix(1.0, 0.82, k);", listOf(0x3FE0FF), glow = 1.0),
    "lines" to Word("lines of a screen that go down", 3, "c.rgb *= 1.0 - k * 0.45 * step(0.5, fract(q.y * 0.5 - s * 2.0));", kind = CHANGE),
    "flicker" to Word("a lamp about to fail", 4, "c.rgb *= 1.0 - k * 0.7 * step(0.7, dreamHash(vec2(floor(s * 14.0), 7.0)));", kind = CHANGE),
    "dissolve" to Word("goes away and comes back, with a bright edge. The number is how much goes, in %", 27, "float gone = 0.5 - 0.62 * cos(s * 1.2); gone = N1 < 0.0 ? gone : N1 * 0.01; float rest = dreamNoise(q * 0.7) * 0.7 + dreamNoise(q * 1.9) * 0.3 - gone; if (rest < 0.0) return vec4(0.0); float rim = 1.0 - smoothstep(0.0, 0.13, rest); c.rgb = mix(c.rgb, mix(A, B, rim), rim * k); dreamGlow = max(dreamGlow, rim);", listOf(0xBF26FF, 0xFFD9FF), listOf(-1.0), kind = CHANGE),
    "fade" to Word("how much can be seen, in %", 1, "c.a *= mix(1.0, clamp(N1 * 0.01, 0.0, 1.0), k);", numbers = listOf(50.0), kind = CHANGE),
    "hide" to Word("takes away the pixels where `when` holds", 1, "if (WHEN) return vec4(0.0);", kind = CHANGE),
    "border" to Word("only near the borders of the screen, with this size in %", 3, "c.a *= 1.0 - smoothstep(0.0, N1 * 0.01, side);", numbers = listOf(35.0), kind = CHANGE),
    // Place: changes the ones that come after
    "pixels" to Word("bigger pixels", 1, "p = floor(p / N1) * N1;", numbers = listOf(2.0), kind = CHANGE),
    "warp" to Word("bends all that comes after", 24, "p += (vec2(dreamNoise(q * 0.4 + s), dreamNoise(q * 0.4 + 31.0 - s)) - 0.5) * N1;", numbers = listOf(4.0), kind = CHANGE),
    "turn" to Word("turns all that comes after, in degrees", 3, "p = dreamTurn(p, N1 * 0.01745 + s);", numbers = listOf(0.0), kind = CHANGE),
    "move" to Word("slides all that comes after, in pixels for each second", 1, "p -= vec2(N1, N2) * t;", numbers = listOf(1.0, 0.0), kind = CHANGE),
  )

  /** Only for letters: moves them. `l` is the place of the letter. */
  val LETTERS: Map<String, Pair<String, String>> = linkedMapOf(
    "bounce" to ("the letters go up and down in a wave" to "o.y += sin(l.x * 0.12 - s * 5.0) * N1;"),
    "shake" to ("the letters tremble" to "o += (vec2(dreamHash(vec2(floor(l.x * 0.17), floor(s * 18.0))), dreamHash(vec2(floor(s * 18.0), floor(l.x * 0.17)))) - 0.5) * 2.0 * N1;"),
    "swing" to ("the letters go from side to side" to "o.x += sin(l.y * 0.2 + s * 3.0) * N1;"),
  )

  val OPTIONS = linkedMapOf(
    "speed" to "how fast (1)", "size" to "how big the drawing of the effect is (1)", "strength" to "how much of it, in % (100)", "glow" to "how much it shines in the dark, in %",
    "on" to "`bright`, `dark`, or a formula from 0 to 1: only there", "by" to "the formula of a `ramp`", "when" to "the condition of a `hide`",
  )

  /** Used by the words and the formulas. The hash has no sine, which is slow and different in each video card. */
  const val TOOLS = """float dreamGlow = 0.0;
bool dreamNear = true;
float dreamHash(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float dreamNoise(vec2 p) {
    vec2 i = floor(p), f = p - i;
    f *= f * (3.0 - 2.0 * f);
    return mix(mix(dreamHash(i), dreamHash(i + vec2(1.0, 0.0)), f.x), mix(dreamHash(i + vec2(0.0, 1.0)), dreamHash(i + vec2(1.0, 1.0)), f.x), f.y);
}
// From far nobody sees the small parts, so they are not made.
float dreamCloud(vec2 p) { return dreamNear ? dreamNoise(p) * 0.55 + dreamNoise(p * 2.1 + 7.0) * 0.3 + dreamNoise(p * 4.3 + 19.0) * 0.15 : dreamNoise(p) * 0.55 + 0.225; }
float dreamWave(float v) { return 0.5 + 0.5 * sin(v); }
float dreamAngle(float x, float y) { return x == 0.0 && y == 0.0 ? 0.0 : atan(y, x); }
vec3 dreamRamp(vec3 a, vec3 b, vec3 d, float v) { return mix(mix(a, b, smoothstep(0.2, 0.52, v)), d, smoothstep(0.5, 0.8, v)); }
float dreamStars(vec2 q, float s, float few) { vec2 cell = floor(q); return step(few, dreamHash(cell)) * dreamWave(s * 3.0 + dreamHash(cell + 3.0) * 40.0); }
vec2 dreamTurn(vec2 p, float a) { float u = sin(a), v = cos(a); return vec2(p.x * v - p.y * u, p.x * u + p.y * v); }
vec3 dreamHue(vec3 c, float a) { const vec3 k = vec3(0.57735); float v = cos(a); return c * v + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - v); }
"""
}
