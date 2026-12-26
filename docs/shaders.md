# Effects of shaders in words

A file that starts with `shader name` has effects, as many as wanted, one after the other. Each line is one step, from the first to the last, over what the line before left.

```
shader ember
brightness 45
fire on bright strength 90        # only on the light parts of the drawing

shader frost
ice size 6 strength 70
border 34                         # only near the borders of the screen
paints minecraft:misc/shader_frost
```

`#` followed by a space starts a comment. Names use a-z, 0-9 and _, and are the same for every pack.

## Effects
The colors and numbers come right after the name, and all of them can be left out. "The level" is what the server sends (see below), and 100 without it. The last columns are the time, in ms, that an RX 550 (a weak card) takes to cover a **whole Full HD screen** with it, on high and on low. An item in the hand covers a small part of that.

| Word | What it does | Colors | Numbers | high | low |
|---|---|---|---|---|---|
| `fire` | flames that go up | #99140D #FF7A14 #FFF4B0 | - | 0.51 | 0.34 |
| `lava` | thick rock that melts and turns | #240A08 #D9360B #FFC94A | - | 0.49 | 0.31 |
| `nebula` | clouds of the space, with stars | #08051A #52198C #3FA9E0 | - | 0.89 | 0.34 |
| `water` | light that dances under the water | #0B3A66 #2A8FC2 #D8FBFF | - | 0.68 | 0.26 |
| `ice` | cracks and a shine that passes | #5FA8E0 #A8DCFF #FFFFFF | - | 0.53 | 0.25 |
| `smoke` | slow clouds | #14121A #A9A4BA | - | 0.59 | 0.21 |
| `plasma` | soft colors that mix | #3A0CA3 #F72585 #4CC9F0 | - | 0.28 | 0.20 |
| `energy` | lightning that never stops | #0A0F2E #2F6BFF #E8F6FF | - | 0.52 | 0.34 |
| `rainbow` | every color, one after the other | - | - | 0.12 | 0.16 |
| `metal` | polished metal with a light that slides | #3B4252 #A9B4C6 #FFFFFF | - | 0.12 | 0.16 |
| `stars` | small lights that blink | #FFFFFF | 6 | 0.21 | 0.25 |
| `shine` | a band of light that passes | #FFFFFF | 12 | 0.13 | 0.17 |
| `pulse` | a light that breathes | #FFFFFF | - | 0.09 | 0.13 |
| `heat` | warms up, red and then white. The number is how hot, in % | #5A0A00 #FF5A10 #FFF0B0 | the level | 0.19 | 0.23 |
| `cracks` | breaks and shines through the cracks. The number is how broken, in % | #FFB347 | the level | 0.56 | 0.40 |
| `frost` | ice that grows over it. The number is how much, in % | #4F9BD8 #F2FCFF | the level | 0.48 | 0.32 |
| `liquid` | a liquid that swings inside, from the bottom. The number is how full, in % | #7A0B1E #E8364F #FFC0C8 | the level | 0.23 | 0.26 |
| `bar` | a bar with a liquid that runs, from the left. The number is how full, in % | #9E1030 #FF4A5E #FFE0E0 | the level | 0.19 | 0.23 |
| `clock` | what is left is dark, as a clock. The number is how much is left, in % | #FFFFFF | the level | 0.26 | 0.29 |
| `jewel` | a stone whose light changes with the side you see it from | #FFFFFF | 8 | 0.45 | 0.48 |
| `rim` | light only at the edges of the body, as seen from you | #7FD4FF | 2 | 0.06 | 0.10 |
| `shield` | a field of energy with six sides, that flashes when hurt | #3FA8FF | - | 0.25 | 0.28 |
| `frame` | a light that runs around the border of the picture. The number is how wide, in % | #FFD27A | 12 | 0.34 | 0.38 |
| `sweep` | a radar that turns | #4CFF7A | - | 0.37 | 0.41 |
| `runes` | small signs that light one after the other. The number is how many | #7CF0FF | 6 | 0.21 | 0.25 |
| `veins` | thin veins with a light that beats | #C22A08 #FFC04A | - | 0.33 | 0.37 |
| `rain` | drops that fall | #8FC4FF | - | 0.20 | 0.24 |
| `snow` | flakes that fall slowly | #FFFFFF | - | 0.35 | 0.39 |
| `flash` | a light that goes away. The number is how fast | #FFFFFF | 3 | 0.07 | 0.11 |
| `ring` | a wave that opens from the middle. The number is how fast, in % for each second | #FFFFFF | 90 | 0.24 | 0.28 |
| `appear` | comes in small pieces. The number is how many seconds it takes | - | 0.6 | 0.00 | 0.00 |
| `typing` | each letter comes at its time. The number is how fast it lights up | - | 8 | 0.00 | 0.00 |
| `ramp` | from one color to the others, as `by` goes from 0 to 1 (the brightness of the drawing without it) | #101018 #8888AA #FFFFFF | - | 0.40 | 0.23 |
| `tint` | one color, keeping the light and shadow of the drawing | #7FB4FF | - | 0.00 | 0.00 |
| `paint` | one flat color | #FFFFFF | - | 0.00 | 0.00 |
| `brightness` | lighter or darker, in % | - | 130 | 0.00 | 0.02 |
| `contrast` | in % | - | 130 | 0.00 | 0.04 |
| `saturation` | in %, 0 is gray | - | 150 | 0.01 | 0.05 |
| `hue` | turns the colors, in degrees; with `speed` alone it never stops | - | 0 | 0.10 | 0.13 |
| `steps` | few tones, like an old drawing | - | 4 | 0.00 | 0.04 |
| `hologram` | projected light, with lines and faults | #3FE0FF | - | 0.22 | 0.26 |
| `lines` | lines of a screen that go down | - | - | 0.00 | 0.04 |
| `flicker` | a lamp about to fail | - | - | 0.03 | 0.07 |
| `dissolve` | goes away and comes back, with a bright edge. The number is how much goes, in % | #BF26FF #FFD9FF | by itself | 0.55 | 0.40 |
| `ghost` | almost not there, with waves. The number is how much can be seen, in % | - | 30 | 0.21 | 0.25 |
| `glitch` | faults of a broken screen | #FF2A6D #05D9E8 | - | 0.03 | 0.07 |
| `clear` | the darker it is, the more can be seen through | - | - | 0.00 | 0.01 |
| `fade` | how much can be seen, in % | - | 50 | 0.00 | 0.00 |
| `hide` | takes away the pixels where `when` holds | - | - | 0.00 | 0.00 |
| `border` | only near the borders of the screen, with this size in % | - | 35 | 0.10 | 0.14 |
| `pixels` | bigger pixels | - | 2 | 0.30 | 0.22 |
| `warp` | bends all that comes after | - | 4 | 0.70 | 0.40 |
| `turn` | turns all that comes after, in degrees | - | 0 | 0.34 | 0.27 |
| `move` | slides all that comes after, in pixels for each second | - | 1 0 | 0.29 | 0.21 |

## Options
| Option | What it does |
|---|---|
| `speed 2` | how fast it moves (1) |
| `size 3` | how big its drawing is (1) |
| `strength 60` | how much of it is seen, in %. Also a formula |
| `glow 50` | how much it shines in the dark, in %. Also a formula |
| `on bright`, `on dark`, `on (formula)` | only there |
| `by (formula)` | where a `ramp` is, from 0 to 1 |
| `when (formula)` | which pixels a `hide` takes away |

## Letters
`for text` makes the effect a color for texts. These move the letters: `bounce 2`, `shake 1`, `swing 2` (in pixels), and `jolt 3`, a shake that ends by itself. `typing` brings each letter at its time.

## Level and beginning
A text or an armor can say how much of the effect there is, `Sent.level(0.4)`, and when it starts, `Sent.moment(tick)`: they are colors, so any plugin can send them. In an effect:
- `level` goes from 0 to 1, and is 1 when nobody sends it. `bar`, `liquid`, `clock`, `heat`, `cracks` and `frost` follow it by themselves.
- `since` is how many seconds passed since the beginning. `flash`, `ring`, `appear`, `typing` and `jolt` need it.
- An item gets its level from the definition of the item, such as the wear or the cooldown.

## Around the drawing
The `around` of who uses the library draws the effect only in the empty pixels beside the drawing. An empty border of 1 pixel in the picture is needed.

## Five qualities
The same effects are written five times, and each player gets the one they chose:

| Quality | What changes |
|---|---|
| maximum | all the detail, and the light version only from 40 blocks away |
| high | two layers of clouds in place of three, and the light version from 16 blocks. The default |
| medium | one layer, without the small parts, and the light version from 8 blocks |
| low | always the light version |
| minimum | none: the pictures and the shaders are the ones of the game |

## Pictures of the game
`paints minecraft:entity/creeper/creeper` puts it on a picture that is in the pack, such as a mob. The picture has to be there: copy it first.

## Formulas
Any number between parentheses, and lines of their own:
```
shader own
let heat = noise(x * 0.4, y * 0.4 - t * 3)
r = heat ^ 2 * 1.4
g = if(heat > 0.5, heat, 0)
a = 1 - 0.3 * wave(t)
```
- `x`, `y`: the pixel of the drawing. `t`: seconds. `r`, `g`, `b`, `a`: the color until here. `bright`: how light the drawing is. `side`: how far it is from the border of the picture. `px`, `py`: the place in the picture, from 0 to 1. `facing`: how much it looks at who sees it. `hurt`: 1 while the mob is red. `level`, `since`: above. `wx`, `wy`, `wz`: the place in the world, only of blocks and mobs.
- `sin cos tan exp abs floor ceil fract sign round sqrt log min max step mod pow length angle clamp mix smoothstep if`, and `wave(v)` from 0 to 1, `hash(x, y)` a fixed luck, `noise(x, y)` soft stains, `cloud(x, y)` stains with detail (three times dearer).
- `+ - * / % ^`, `< > <= >= == !=`, `&& || !` and `a ? b : c`.

## Light for the player
- A pixel without effect pays only one more reading of the picture: 0.24 ms with the whole screen covered, in a pack with all the effects, and less with few.
- An effect that costs too much gets a warning. `noise` is worth more than `cloud`, and one good effect more than three.
- Nothing runs on the server, and nothing is sent to the player besides the pack.

## Limits
- It changes only whole pixels (alpha 255). One with alpha 254 looks the same and stays as drawn, which is the way to keep a part out of the effect.
- Pictures that mix their frames (`interpolate`) lose the marks, so they stay out.
- The effects of a drawing with its own colors use up to 32 of them, the closest ones.
- 128 rows of colors for all pictures. Effects that cover the whole drawing (`fire` without `on` or `strength`) share theirs.
- **Blocks**: Sodium does not run the shaders of blocks. Items, furniture, mobs, texts and menus work with it.
- With Iris or OptiFine and a shader pack on, the shader pack takes the place of these.
