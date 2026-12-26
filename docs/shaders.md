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
The colors and numbers come right after the name, and all of them can be left out. The last column is the time, in ms, that an RX 550 (a weak card) takes to cover a **whole Full HD screen** with it. An item in the hand covers a small part of that.

| Word | What it does | Colors | Numbers | ms |
|---|---|---|---|---|
| `fire` | flames that go up | #99140D #FF7A14 #FFF4B0 | - | 0.59 |
| `lava` | thick rock that melts and turns | #240A08 #D9360B #FFC94A | - | 0.59 |
| `nebula` | clouds of the space, with stars | #08051A #52198C #3FA9E0 | - | 1.28 |
| `water` | light that dances under the water | #0B3A66 #2A8FC2 #D8FBFF | - | 0.82 |
| `ice` | cracks and a shine that passes | #5FA8E0 #A8DCFF #FFFFFF | - | 0.64 |
| `smoke` | slow clouds | #14121A #A9A4BA | - | 1.02 |
| `plasma` | soft colors that mix | #3A0CA3 #F72585 #4CC9F0 | - | 0.31 |
| `energy` | lightning that never stops | #0A0F2E #2F6BFF #E8F6FF | - | 0.59 |
| `rainbow` | every color, one after the other | - | - | 0.17 |
| `metal` | polished metal with a light that slides | #3B4252 #A9B4C6 #FFFFFF | - | 0.17 |
| `stars` | small lights that blink | #FFFFFF | 6 | 0.26 |
| `shine` | a band of light that passes | #FFFFFF | 12 | 0.18 |
| `pulse` | a light that breathes | #FFFFFF | - | 0.16 |
| `ramp` | from one color to the others, as `by` goes from 0 to 1 (the brightness of the drawing without it) | #101018 #8888AA #FFFFFF | - | 0.80 |
| `tint` | one color, keeping the light and shadow of the drawing | #7FB4FF | - | 0.01 |
| `paint` | one flat color | #FFFFFF | - | 0.00 |
| `brightness` | lighter or darker, in % | - | 130 | 0.04 |
| `contrast` | in % | - | 130 | 0.07 |
| `saturation` | in %, 0 is gray | - | 150 | 0.08 |
| `hue` | turns the colors, in degrees; with `speed` alone it never stops | - | 0 | 0.17 |
| `steps` | few tones, like an old drawing | - | 4 | 0.07 |
| `hologram` | projected light, with lines and faults | #3FE0FF | - | 0.18 |
| `lines` | lines of a screen that go down | - | - | 0.07 |
| `flicker` | a lamp about to fail | - | - | 0.10 |
| `dissolve` | goes away and comes back, with a bright edge. The number is how much goes, in % | #BF26FF #FFD9FF | by itself | 0.66 |
| `fade` | how much can be seen, in % | - | 50 | 0.03 |
| `hide` | takes away the pixels where `when` holds | - | - | 0.01 |
| `border` | only near the borders of the screen, with this size in % | - | 35 | 0.00 |
| `pixels` | bigger pixels | - | 2 | 0.33 |
| `warp` | bends all that comes after | - | 4 | 0.80 |
| `turn` | turns all that comes after, in degrees | - | 0 | 0.37 |
| `move` | slides all that comes after, in pixels for each second | - | 1 0 | 0.31 |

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
`for text` makes the effect a color for texts. These move the letters: `bounce 2`, `shake 1`, `swing 2` (the number is in pixels).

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
- `x`, `y`: the pixel of the drawing. `t`: seconds. `r`, `g`, `b`, `a`: the color until here. `bright`: how light the drawing is. `side`: from 0 in the middle to 1 at the border. `wx`, `wy`, `wz`: the place in the world, only of blocks and mobs.
- `sin cos tan exp abs floor ceil fract sign round sqrt log min max step mod pow length angle clamp mix smoothstep if`, and `wave(v)` from 0 to 1, `hash(x, y)` a fixed luck, `noise(x, y)` soft stains, `cloud(x, y)` stains with detail (three times dearer).
- `+ - * / % ^`, `< > <= >= == !=`, `&& || !` and `a ? b : c`.

## Light for the player
- A pixel without effect pays only one more reading of the picture: 0.2 ms with the whole screen covered.
- An effect that costs too much gets a warning. `noise` is worth more than `cloud`, and one good effect more than three.
- Nothing runs on the server, and nothing is sent to the player besides the pack.

## Limits
- It changes only whole pixels (alpha 255). One with alpha 254 looks the same and stays as drawn, which is the way to keep a part out of the effect.
- Pictures that mix their frames (`interpolate`) lose the marks, so they stay out.
- The effects of a drawing with its own colors use up to 32 of them, the closest ones.
- 128 rows of colors for all pictures. Effects that cover the whole drawing (`fire` without `on` or `strength`) share theirs.
- **Blocks**: Sodium does not run the shaders of blocks. Items, furniture, mobs, texts and menus work with it.
- With Iris or OptiFine and a shader pack on, the shader pack takes the place of these.
