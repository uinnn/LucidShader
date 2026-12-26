package net.vernearth.shader

/**
 * A word of the language: [code] changes `c`, the color of the pixel, or leaves in `n` the color that is mixed over it.
 * It can use `q` (the place, with `size`), `s` (the time, with `speed`), `A`, `B`, `D` (the colors), `N1`, `N2` (the numbers) and `k` (the strength).
 * [simple] is the same in few steps, for who asked for light effects and for what is far away.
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
  val simple: String? = null,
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
  /** As a number of an effect: the `level` that the server sends, in %. */
  private const val LEVEL = Double.NaN
  private val COVER = Word.Kind.COVER
  private val LIGHT = Word.Kind.LIGHT
  private val CHANGE = Word.Kind.CHANGE

  val ALL: Map<String, Word> = linkedMapOf(
    // Materials that move
    "fire" to Word("flames that go up", 26, "n = dreamRamp(A, B, D, dreamNoise(vec2(q.x * 0.5, q.y * 0.35 + s * 2.5)) * 0.65 + dreamFine(vec2(q.x, q.y * 0.8 + s * 5.0)) * 0.35);", listOf(0x99140D, 0xFF7A14, 0xFFF4B0), glow = 1.0, simple = "n = dreamRamp(A, B, D, dreamNoise(vec2(q.x * 0.5, q.y * 0.35 + s * 2.5)));"),
    "lava" to Word("thick rock that melts and turns", 28, "float bend = dreamNoise(q * 0.3 + s * 0.4); n = dreamRamp(A, B, D, dreamNoise(q * 0.45 + bend * 3.0 - vec2(0.0, s * 0.8)));", listOf(0x240A08, 0xD9360B, 0xFFC94A), glow = 0.9, simple = "n = dreamRamp(A, B, D, dreamNoise(q * 0.45 - vec2(0.0, s * 0.5)));"),
    "nebula" to Word("clouds of the space, with stars", 60, "float bend = dreamNoise(q * 0.16 + s * 0.2), gas = dreamCloud(q * 0.22 + bend * 2.2 - vec2(s * 0.25, 0.0)); n = dreamRamp(A, B, D, gas * 0.7 + bend * 0.3) + dreamStars(q, s, 0.985);", listOf(0x08051A, 0x52198C, 0x3FA9E0), glow = 1.0, simple = "n = dreamRamp(A, B, D, dreamNoise(q * 0.22 - vec2(s * 0.25, 0.0)));"),
    "water" to Word("light that dances under the water", 34, "vec2 e = q * 0.35; e += vec2(dreamNoise(e + s * 0.7), dreamFine(e + 9.0 - s * 0.6)) * 1.4; float net = 1.0 - abs(dreamNoise(e) - 0.5) * 2.0; n = mix(mix(A, B, net), D, smoothstep(0.8, 1.0, net));", listOf(0x0B3A66, 0x2A8FC2, 0xD8FBFF), glow = 0.3, simple = "n = mix(A, B, 1.0 - abs(dreamNoise(q * 0.35 + s * 0.5) - 0.5) * 2.0);"),
    "ice" to Word("cracks and a shine that passes", 30, "float body = dreamNoise(q * 0.4), crack = 1.0 - smoothstep(0.0, 0.09, abs(dreamNoise(q * 0.6 + 4.0) - 0.5)); n = mix(mix(A, B, body), D, clamp(crack * 0.7 + pow(dreamWave((q.x + q.y) * 0.35 - s * 1.6), 10.0) * 0.6, 0.0, 1.0));", listOf(0x5FA8E0, 0xA8DCFF, 0xFFFFFF), glow = 0.35, simple = "n = mix(A, B, dreamNoise(q * 0.4));"),
    "smoke" to Word("slow clouds", 38, "float bend = dreamNoise(q * 0.2 + s * 0.5); n = mix(A, B, smoothstep(0.32, 0.62, dreamCloud(vec2(q.x * 0.28 + bend * 1.8, q.y * 0.17 + s * 0.9))));", listOf(0x14121A, 0xA9A4BA), simple = "n = mix(A, B, smoothstep(0.32, 0.68, dreamNoise(vec2(q.x * 0.28, q.y * 0.17 + s * 0.9))));"),
    "plasma" to Word("soft colors that mix", 14, "float v = sin(q.x * 0.5 + s) + sin(q.y * 0.4 - s * 1.3) + sin((q.x + q.y) * 0.3 + s * 0.7) + sin(length(q - 8.0) * 0.6 - s); n = dreamRamp(A, B, D, v * 0.125 + 0.5);", listOf(0x3A0CA3, 0xF72585, 0x4CC9F0), glow = 0.8, simple = "n = dreamRamp(A, B, D, dreamWave(q.x * 0.4 + s) * 0.5 + dreamWave(q.y * 0.35 - s * 1.3) * 0.5);"),
    "energy" to Word("lightning that never stops", 28, "float bolt = abs(dreamNoise(vec2(q.x * 0.35, q.y * 0.35 - s * 1.5) + dreamFine(q * 0.8 + s * 2.0) * 0.8) - 0.5); n = mix(mix(A, B, smoothstep(0.3, 0.05, bolt)), D, smoothstep(0.07, 0.0, bolt));", listOf(0x0A0F2E, 0x2F6BFF, 0xE8F6FF), glow = 1.0, simple = "float bolt = abs(dreamNoise(vec2(q.x * 0.35, q.y * 0.35 - s * 1.5)) - 0.5); n = mix(mix(A, B, smoothstep(0.3, 0.05, bolt)), D, smoothstep(0.07, 0.0, bolt));"),
    "rainbow" to Word("every color, one after the other", 7, "n = 0.55 + 0.45 * cos((q.x + q.y) * 0.3 - s * 2.0 + vec3(0.0, 2.1, 4.2));", glow = 0.6),
    "metal" to Word("polished metal with a light that slides", 8, "float m = dreamWave((q.x - q.y) * 0.5 + s) * 0.5 + gray * 0.7; n = dreamRamp(A, B, D, m);", listOf(0x3B4252, 0xA9B4C6, 0xFFFFFF), glow = 0.2),
    // Light over what is drawn
    "stars" to Word("small lights that blink", 9, "n = A * dreamStars(q, s, 1.0 - N1 * 0.01);", listOf(0xFFFFFF), listOf(6.0), 1.0, LIGHT),
    "shine" to Word("a band of light that passes", 6, "n = A * pow(dreamWave((q.x + q.y) * 0.3 - s * 3.0), N1);", listOf(0xFFFFFF), listOf(12.0), 0.8, LIGHT),
    "pulse" to Word("a light that breathes", 4, "n = A * dreamWave(s * 3.0) * 0.6;", listOf(0xFFFFFF), glow = 0.8, kind = LIGHT),
    // With a number that the server sends: how hot, how broken, how full
    "heat" to Word("warms up, red and then white. The number is how hot, in %", 8, "float h = clamp(N1 * 0.01, 0.0, 1.0); n = dreamRamp(A, B, D, h * (0.8 + 0.2 * dreamWave(s * 4.0 + q.y * 0.4))) * h;", listOf(0x5A0A00, 0xFF5A10, 0xFFF0B0), listOf(LEVEL), 1.0, LIGHT),
    "cracks" to Word("breaks and shines through the cracks. The number is how broken, in %", 16, "float h = clamp(N1 * 0.01, 0.0, 1.0), net = min(abs(dreamNoise(q * 0.45) - 0.5), abs(dreamFine(q * 0.9 + 17.0) - 0.5) + 0.02); n = A * (1.0 - smoothstep(0.0, 0.02 + 0.09 * h, net)) * h * (0.75 + 0.25 * dreamWave(s * 5.0));", listOf(0xFFB347), listOf(LEVEL), 1.0, LIGHT),
    "frost" to Word("ice that grows over it. The number is how much, in %", 16, "float h = N1 * 0.01, grown = smoothstep(1.0 - h - 0.12, 1.0 - h + 0.12, dreamNoise(q * 0.5) * 0.7 + dreamFine(q * 1.3) * 0.3); n = mix(c.rgb, mix(A, B, gray), grown);", listOf(0x4F9BD8, 0xF2FCFF), listOf(LEVEL), 0.15),
    "liquid" to Word("a liquid that swings inside, from the bottom. The number is how full, in %", 12, "float deep = 1.0 - dreamFace.y, top = N1 * 0.01 * 1.06 + 0.025 * (sin(dreamFace.x * 9.0 + s * 3.0) + sin(dreamFace.x * 15.0 - s * 4.3)) - 0.03; n = deep < top ? mix(A, B, clamp(deep / max(top, 0.05), 0.0, 1.0)) * (0.6 + gray * 0.6) + D * smoothstep(0.06, 0.0, top - deep) * 0.7 : c.rgb;", listOf(0x7A0B1E, 0xE8364F, 0xFFC0C8), listOf(LEVEL), 0.5),
    "bar" to Word("a bar with a liquid that runs, from the left. The number is how full, in %", 16, "float front = N1 * 0.01 - dreamFace.x + 0.012 * sin(dreamFace.y * 9.0 + s * 4.0); n = front > 0.0 ? mix(A, B, dreamNoise(vec2(q.x * 0.3 - s * 2.0, q.y * 0.5))) * (0.55 + gray * 0.7) + D * smoothstep(0.05, 0.0, front) * 0.6 : c.rgb * 0.35;", listOf(0x9E1030, 0xFF4A5E, 0xFFE0E0), listOf(LEVEL), 0.6),
    "clock" to Word("what is left is dark, as a clock. The number is how much is left, in %", 8, "float left = N1 * 0.01, at = dreamAround(vec2(0.5 - dreamFace.y, dreamFace.x - 0.5)); c.rgb = mix(c.rgb, at < left ? c.rgb * 0.28 : c.rgb, k); c.rgb += A * k * smoothstep(0.03, 0.0, abs(at - left)) * step(0.001, left);", listOf(0xFFFFFF), listOf(LEVEL), kind = CHANGE),
    // Light that knows from where it is seen, or where it is in the picture
    "jewel" to Word("a stone whose light changes with the side you see it from", 9, "vec2 e = floor(dreamFace.xy * 16.0) / 16.0 - 0.47; float cut = step(0.055, dot(e, e)), side = dreamHash(vec2(floor(dreamAround(e) * (5.0 + cut * 3.0) + cut * 0.5), cut * 7.0)); n = A * (pow(dreamWave((dreamFace.z * 2.0 + side) * 6.2832 + s * 0.7), N1) * 0.7 + side * 0.25);", listOf(0xFFFFFF), listOf(8.0), 0.9, LIGHT),
    "rim" to Word("light only at the edges of the body, as seen from you", 3, "n = A * pow(1.0 - dreamFace.z, N1);", listOf(0x7FD4FF), listOf(2.0), 0.9, LIGHT),
    "shield" to Word("a field of energy with six sides, that flashes when hurt", 14, "vec2 h = q * 0.22, e = mod(h, vec2(1.0, 1.732)) - vec2(0.5, 0.866), g = mod(h - vec2(0.5, 0.866), vec2(1.0, 1.732)) - vec2(0.5, 0.866); if (dot(g, g) < dot(e, e)) e = g; e = abs(e); n = A * (smoothstep(0.4, 0.5, max(e.x, dot(e, vec2(0.5, 0.866)))) * (0.25 + 0.5 * dreamWave(s * 2.0 + q.y * 0.3)) + (1.0 - dreamFace.z) * 0.6 + dreamHurt * 0.7);", listOf(0x3FA8FF), glow = 1.0, kind = LIGHT),
    "frame" to Word("a light that runs around the border of the picture. The number is how wide, in %", 9, "float at = fract(dreamAround(dreamFace.xy - 0.5) - s * 0.25); n = A * (1.0 - smoothstep(N1 * 0.005, N1 * 0.01, dreamSide())) * (0.25 + pow(at, 6.0) * 1.4);", listOf(0xFFD27A), listOf(12.0), 1.0, LIGHT),
    "sweep" to Word("a radar that turns", 9, "vec2 e = dreamFace.xy - 0.5; float far = length(e); n = A * (pow(fract(dreamAround(e) - s * 0.25), 5.0) * 0.8 + smoothstep(0.02, 0.0, abs(fract(far * 6.0) - 0.5) * 0.17) * 0.25) * step(far, 0.5);", listOf(0x4CFF7A), glow = 1.0, kind = LIGHT),
    "runes" to Word("small signs that light one after the other. The number is how many", 5, "vec2 at = floor(q), sign = floor(at / 4.0), dot4 = at - sign * 4.0; float beat = fract(s * 0.3 - (sign.x + sign.y * 4.0) / N1); n = max(dot4.x, dot4.y) < 2.5 && (int[8](149, 170, 403, 151, 313, 186, 381, 303)[int(dreamHash(sign + 3.0) * 7.99)] >> int(dot4.x + dot4.y * 3.0) & 1) == 1 ? A * smoothstep(0.0, 0.06, beat) * (1.0 - smoothstep(0.12, 0.7, beat)) : vec3(0.0);", listOf(0x7CF0FF), listOf(6.0), 1.0, LIGHT),
    "veins" to Word("thin veins with a light that beats", 12, "n = mix(A, B, dreamWave(s * 2.5 + q.y * 0.15)) * (1.0 - smoothstep(0.0, 0.08, abs(dreamNoise(q * 0.35) - 0.5)));", listOf(0xC22A08, 0xFFC04A), glow = 1.0, kind = LIGHT),
    "rain" to Word("drops that fall", 9, "float line = floor(q.x), off = dreamHash(vec2(line, 1.0)); n = A * smoothstep(0.86, 1.0, fract(s * (0.7 + off * 0.5) - q.y * 0.02 + off * 7.0)) * step(0.5, dreamHash(vec2(line, 5.0))) * 0.9;", listOf(0x8FC4FF), glow = 0.6, kind = LIGHT),
    "snow" to Word("flakes that fall slowly", 11, "vec2 e = vec2(q.x + sin(s * 0.8 + q.y * 0.08) * 2.0, q.y - s * 7.0) / 7.0, cell = floor(e); vec2 flake = vec2(dreamHash(cell), dreamHash(cell + 9.0)) * 0.7 + 0.15; n = A * smoothstep(0.13, 0.05, length(e - cell - flake)) * step(0.45, dreamHash(cell + 4.0));", listOf(0xFFFFFF), glow = 0.6, kind = LIGHT),
    // Once, since the moment that the server says
    "flash" to Word("a light that goes away. The number is how fast", 3, "n = A * exp(-max(dreamSent.y, 0.0) * N1) * step(0.0, dreamSent.y);", listOf(0xFFFFFF), listOf(3.0), 1.0, LIGHT),
    "ring" to Word("a wave that opens from the middle. The number is how fast, in % for each second", 6, "float at = dreamSent.y * N1 * 0.01; n = A * smoothstep(0.07, 0.0, abs(length(dreamFace.xy - 0.5) - at)) * clamp(1.0 - at * 1.4, 0.0, 1.0) * step(0.0, at);", listOf(0xFFFFFF), listOf(90.0), 1.0, LIGHT),
    "appear" to Word("comes in small pieces. The number is how many seconds it takes", 4, "c.a *= mix(1.0, step(dreamHash(floor(q / 3.0)) * N1, dreamSent.y), k);", numbers = listOf(0.6), kind = CHANGE),
    "typing" to Word("each letter comes at its time. The number is how fast it lights up", 2, "c.a *= clamp(dreamSent.y * N1, 0.0, 1.0);", numbers = listOf(8.0), kind = CHANGE),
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
    "dissolve" to Word("goes away and comes back, with a bright edge. The number is how much goes, in %", 27, "float gone = 0.5 - 0.62 * cos(s * 1.2); gone = N1 < 0.0 ? gone : N1 * 0.01; float rest = dreamNoise(q * 0.7) * 0.7 + dreamFine(q * 1.9) * 0.3 - gone; if (rest < 0.0) return vec4(0.0); float rim = (1.0 - smoothstep(0.0, 0.13, rest)) * clamp(gone * 15.0, 0.0, 1.0); c.rgb = mix(c.rgb, mix(A, B, rim), rim * k); dreamGlow = max(dreamGlow, rim);", listOf(0xBF26FF, 0xFFD9FF), listOf(-1.0), kind = CHANGE),
    "ghost" to Word("almost not there, with waves. The number is how much can be seen, in %", 14, "c.a *= mix(1.0, clamp(N1 * 0.01 * (1.0 + sin(q.y * 0.6 - s * 2.0 + dreamNoise(q * 0.3 + s * 0.5) * 5.0)), 0.0, 1.0), k);", numbers = listOf(30.0), kind = CHANGE),
    "glitch" to Word("faults of a broken screen", 9, "float cut = dreamHash(vec2(floor(q.y * 0.5), floor(s * 9.0))); if (cut > 0.8) c.rgb = mix(c.rgb, c.rgb * mix(A, B, step(0.9, cut)) * 1.6, k); c.a *= 1.0 - k * step(0.965, cut);", listOf(0xFF2A6D, 0x05D9E8), kind = CHANGE),
    "clear" to Word("the darker it is, the more can be seen through", 2, "c.a *= mix(1.0, clamp(max(c.r, max(c.g, c.b)), 0.0, 1.0), k);", kind = CHANGE),
    "fade" to Word("how much can be seen, in %", 1, "c.a *= mix(1.0, clamp(N1 * 0.01, 0.0, 1.0), k);", numbers = listOf(50.0), kind = CHANGE),
    "hide" to Word("takes away the pixels where `when` holds", 1, "if (WHEN) return vec4(0.0);", kind = CHANGE),
    "border" to Word("only near the borders of the screen, with this size in %", 3, "c.a *= 1.0 - smoothstep(0.0, N1 * 0.01, dreamSide());", numbers = listOf(35.0), kind = CHANGE),
    // Place: changes the ones that come after
    "pixels" to Word("bigger pixels", 1, "p = floor(p / N1) * N1;", numbers = listOf(2.0), kind = CHANGE),
    "warp" to Word("bends all that comes after", 24, "p += (vec2(dreamNoise(q * 0.4 + s), dreamFine(q * 0.4 + 31.0 - s)) - 0.5) * N1;", numbers = listOf(4.0), kind = CHANGE),
    "turn" to Word("turns all that comes after, in degrees", 3, "p = dreamTurn(p, N1 * 0.01745 + s);", numbers = listOf(0.0), kind = CHANGE),
    "move" to Word("slides all that comes after, in pixels for each second", 1, "p -= vec2(N1, N2) * t;", numbers = listOf(1.0, 0.0), kind = CHANGE),
  )

  /** Only for letters: moves them. `l` is the place of the letter. */
  val LETTERS: Map<String, Pair<String, String>> = linkedMapOf(
    "bounce" to ("the letters go up and down in a wave" to "o.y += sin(l.x * 0.12 - s * 5.0) * N1;"),
    "shake" to ("the letters tremble" to "o += (vec2(dreamHash(vec2(floor(l.x * 0.17), floor(s * 18.0))), dreamHash(vec2(floor(s * 18.0), floor(l.x * 0.17)))) - 0.5) * 2.0 * N1;"),
    "jolt" to ("from time to time the letters jump out of place" to "o.x += (dreamHash(vec2(floor(s * 10.0), floor(l.x * 0.1))) - 0.5) * 4.0 * N1 * step(0.75, dreamHash(vec2(floor(s * 6.0), 3.0)));"),
    "swing" to ("the letters go from side to side" to "o.x += sin(l.y * 0.2 + s * 3.0) * N1;"),
  )

  val OPTIONS = linkedMapOf(
    "speed" to "how fast (1)", "size" to "how big the drawing of the effect is (1)", "strength" to "how much of it, in % (100)", "glow" to "how much it shines in the dark, in %",
    "on" to "`bright`, `dark`, or a formula from 0 to 1: only there", "by" to "the formula of a `ramp`", "when" to "the condition of a `hide`",
  )

  /** Used by the words and the formulas. The hash has no sine, which is slow and different in each video card. */
  const val TOOLS = """float dreamGlow = 0.0, dreamHurt = 0.0;
bool dreamNear = true;
float dreamHash(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
// The four corners share their steps, which is most of the cost of an effect.
float dreamNoise(vec2 p) {
    vec2 i = floor(p), f = p - i;
    f *= f * (3.0 - 2.0 * f);
    vec4 a = 17.0 * fract(vec4(i, i + 1.0) * 0.3183099 + vec4(0.71, 0.113, 0.71, 0.113));
    vec4 h = fract(a.xzxz * a.yyww * (a.xzxz + a.yyww));
    return mix(mix(h.x, h.y, f.x), mix(h.z, h.w, f.x), f.y);
}
// The small parts, that only the higher qualities have.
#if DREAM_LEVEL >= 3
#define dreamFine(p) dreamNoise(p)
#else
#define dreamFine(p) 0.5
#endif
#if DREAM_LEVEL >= 4
float dreamCloud(vec2 p) { return dreamNoise(p) * 0.55 + dreamNoise(p * 2.1 + 7.0) * 0.3 + dreamNoise(p * 4.3 + 19.0) * 0.15; }
#elif DREAM_LEVEL >= 3
float dreamCloud(vec2 p) { return dreamNoise(p) * 0.65 + dreamNoise(p * 2.3 + 7.0) * 0.35; }
#else
float dreamCloud(vec2 p) { return dreamNoise(p) * 0.8 + 0.1; }
#endif
float dreamWave(float v) { return 0.5 + 0.5 * sin(v); }
// The part of a turn, from 0 to 1. It misses by less than a thousandth, and costs a fraction of `atan`.
float dreamAround(vec2 e) {
    vec2 a = abs(e);
    float m = min(a.x, a.y) / max(max(a.x, a.y), 0.00001), r = m * (0.16845 - 0.04345 * m);
    if (a.y > a.x) r = 0.25 - r;
    if (e.x < 0.0) r = 0.5 - r;
    return e.y < 0.0 ? 1.0 - r : r;
}
float dreamAngle(float x, float y) { return x == 0.0 && y == 0.0 ? 0.0 : atan(y, x); }
vec3 dreamRamp(vec3 a, vec3 b, vec3 d, float v) { return mix(mix(a, b, smoothstep(0.2, 0.52, v)), d, smoothstep(0.5, 0.8, v)); }
float dreamStars(vec2 q, float s, float few) { vec2 cell = floor(q); return step(few, dreamHash(cell)) * dreamWave(s * 3.0 + dreamHash(cell + 3.0) * 40.0); }
vec2 dreamTurn(vec2 p, float a) { float u = sin(a), v = cos(a); return vec2(p.x * v - p.y * u, p.x * u + p.y * v); }
vec3 dreamHue(vec3 c, float a) { const vec3 k = vec3(0.57735); float v = cos(a); return c * v + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - v); }
"""
}
