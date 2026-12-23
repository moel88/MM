#version 150

// King Crimson's Y (2.236.0; made anew in 2.237.0, client/stand/CrimsonVoid): the world as its user sees it in the time they
// erased. The key pressed, the ground round them is torn loose block by block (the blocks are drawn flying: crimson_shard),
// its colours run out, and what is farther off, the sky with it, cracks into square panes as glass does, light leaking
// through; with the snap of its sound all of it bursts at once (the panes are drawn flying: crimson_pane), and there is
// space: black, torn clouds of magenta light (tools/stand/make_crimson_space.py), crowds of stars. Only the squares near
// their feet stay, dark as glass, the clouds in them, growing out of nothing as they come and shrinking behind them, and a
// few under whoever else there is. As it is over all of it comes back the way it went. What is broken leaves the farthest
// depth behind it: everyone is drawn after this, over it, whole, the walls between gone.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
// the clouds and the stars (make_crimson_space.py)
uniform sampler2D Sampler2;

// from the screen to the world about the camera
uniform mat4 Inv;
// whoever else there is, about the camera (x, y, z of their feet) and how far round them a few squares stay (0: nobody)
uniform mat4 Foes0;
uniform mat4 Foes1;
uniform vec2 ScreenSize;
// how wide a pixel is seen (radians)
uniform float Pixel;
// where the camera is: the block, and where in it; which way it looks
uniform ivec3 Block;
uniform vec3 Eye;
uniform vec3 Look;
// about the camera: where the key was pressed; where its user was as it all began to come back; where their feet are now;
// where they were as the second blow of its sound fell
uniform vec3 From;
uniform vec3 Home;
uniform vec3 Feet;
uniform vec3 Second;
// the way they faced as they pressed it (cosine, sine): what the clouds' best side is turned to
uniform vec2 Turned;
// how far round their feet the squares are whole, and over how much more they are gone
uniform vec2 Near;
// seconds since the press (it stands still from when the world began to come back); since then (less than 0: it has not); since the press
uniform vec3 When;
// the beats of its sound: when all of it bursts, when the space surges once more, and how long after it began to come back it is whole
uniform vec3 Beat;
// when a block near by goes (CrimsonVoid.breaks): the time all of them take, how far that is, how it gathers speed, how uneven it is
uniform vec4 Breaks;
// when it is back (CrimsonVoid.lands): how long the wave takes, how far its first third reaches, how uneven it is; how long a square takes to grow
uniform vec4 Lands;
// up to how far a block that goes is a piece of its own, drawn flying (gone from here at once); what is farther off goes in panes
uniform float Pieces;
// 1: a shader pack's frame, whose picture and depth are not to be had: all of the screen goes in panes, square by square
uniform int Plain;
// 1: the picture the panes carry off (as it is at the burst, nothing where there is space)
uniform int Shot;

in vec2 at;

out vec4 fragColor;

const vec3 CRIMSON = vec3(1.0, 0.075, 0.2);
const vec3 HOT = vec3(1.0, 0.56, 0.70);

float hash(ivec3 c) {
    uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h ^= h >> 16;
    return float(h & 65535u) / 65535.0;
}
float smoothed(float v) { v = clamp(v, 0.0, 1.0); return v * v * (3.0 - 2.0 * v); }

// How a pixel of a block's side burns as it breaks loose (0: not at all, 1: brightest): the outermost row in runs of a few
// pixels, hot here and all but out there, now and then one beside it. in1: how many rows in from the edge it is.
float ember(ivec2 pixel, float in1, ivec3 id) {
    float h = hash(id * 16 + ivec3(pixel, 3)), run = hash(id * 16 + ivec3(pixel / 3, 9));
    if (in1 < 0.5) return smoothstep(0.26, 0.82, 0.6 * run + 0.4 * h);
    if (in1 < 1.5) return step(h, 0.26) * smoothstep(0.35, 0.9, run) * 0.85;
    return in1 < 2.5 ? step(h, 0.05) * 0.4 : 0.0;
}
// ... and as it has cooled to hot (1 to 0): those that burn least go out first.
vec3 burnt(vec3 c, float burns, float in1, float hot) {
    float b = clamp(burns - (1.0 - hot) * 0.95, 0.0, 1.0);
    c *= 1.0 - (in1 < 0.5 ? 0.5 : 0.0) * hot * (1.0 - b);
    c = mix(c, vec3(0.62, 0.02, 0.105), smoothstep(0.0, 0.3, b));
    return mix(c, vec3(1.0, 0.25, 0.31), smoothstep(0.35, 1.0, b));
}

// a way out of the middle, as a place on a cube's side: (-1 to 1, -1 to 1, which side)
vec3 onCube(vec3 d) {
    vec3 a = abs(d);
    if (a.x >= a.y && a.x >= a.z) return vec3(d.zy / a.x, d.x > 0.0 ? 0.0 : 1.0);
    if (a.y >= a.z) return vec3(d.xz / a.y, d.y > 0.0 ? 2.0 : 3.0);
    return vec3(d.xy / a.z, d.z > 0.0 ? 4.0 : 5.0);
}

// ───────────────────────────── the panes ─────────────────────────────

// The sky and what is far off breaks along the squares of a cube round the camera, SIDE to its side, most of them into four
// (CrimsonVoid.panes: the same). id: its own place; on: where on it, about its middle (-0.5 to 0.5 across); size: of a square.
const float SIDE = 8.0;
const float WHOLE = 0.36;
struct Pane { ivec3 id; vec2 on; float size; float h; };
Pane pane(vec3 cube) {
    vec2 g = (cube.xy * 0.5 + 0.5) * SIDE, cell = clamp(floor(g), 0.0, SIDE - 1.0), on = g - cell;
    ivec3 id = ivec3(ivec2(cell) * 2, int(cube.z) + 640);
    float size = 1.0;
    if (hash(id) > WHOLE) {
        vec2 sub = clamp(floor(on * 2.0), 0.0, 1.0);
        id += ivec3(ivec2(sub), 8);
        on = on * 2.0 - sub;
        size = 0.5;
    }
    return Pane(id, on - 0.5, size, hash(id));
}
// When a pane is back in its place (seconds after the world began to come back), h its chance (CrimsonVoid.landsPane).
float landsPane(float h) { return Beat.z - 0.02 - 0.15 * h; }

// The cracks between them, at clock seconds after the press: x how bright, y the light that leaks beside them. Each runs
// along its side from one end of it to the other as it comes, in steps as pixels are, and there is none along some (the
// panes on both sides of it know it by the same place).
vec2 cracks(vec3 cube, Pane p, float clock, float come) {
    bool upright = abs(p.on.x) > abs(p.on.y);
    vec2 g = (cube.xy * 0.5 + 0.5) * SIDE * 2.0;
    int wide = p.size > 0.75 ? 2 : 1;
    int line = upright ? p.id.x + (p.on.x > 0.0 ? wide : 0) : p.id.y + (p.on.y > 0.0 ? wide : 0);
    float along = upright ? g.y : g.x, across = (upright ? g.x : g.y) - float(line);
    ivec3 side = ivec3(line, int(floor(along)), 660 + int(cube.z) * 2 + (upright ? 1 : 0));
    float s = hash(side);
    if (s < 0.2) return vec2(0.0);
    float run = fract(along), steps = floor(run * 9.0);
    run = fract(s * 7.0) > 0.5 ? 1.0 - run : run;
    float off = (hash(side + ivec3(int(steps) * 31, 77, 0)) - 0.5) * 0.075;
    float px = Pixel * SIDE * (1.0 + dot(cube.xy, cube.xy));
    float grown = max(come, clamp((clock - 0.1 - 0.3 * fract(s * 13.0)) / 0.12, 0.0, 1.0));
    if (run > grown) return vec2(0.0);
    float far = abs(across - off), thin = max(0.014 + 0.05 * s * s * s, px * 1.1);
    return vec2(1.0 - smoothstep(thin - px, thin + px, far), exp(-far / 0.09)) * (0.45 + 0.55 * s);
}

// ───────────────────────────── space ─────────────────────────────

// its colours, dark to bright: violet, magenta, his crimson (make_crimson_space.py's RAMPS)
const vec3 RAMP[24] = vec3[24](
    vec3(0.012, 0.008, 0.035), vec3(0.035, 0.020, 0.102), vec3(0.078, 0.039, 0.204), vec3(0.149, 0.071, 0.337), vec3(0.259, 0.118, 0.486), vec3(0.408, 0.196, 0.643), vec3(0.588, 0.361, 0.808), vec3(0.808, 0.627, 0.941),
    vec3(0.016, 0.008, 0.035), vec3(0.078, 0.020, 0.110), vec3(0.180, 0.035, 0.204), vec3(0.329, 0.063, 0.314), vec3(0.525, 0.110, 0.424), vec3(0.745, 0.188, 0.541), vec3(0.933, 0.376, 0.675), vec3(1.000, 0.690, 0.831),
    vec3(0.020, 0.008, 0.024), vec3(0.102, 0.016, 0.055), vec3(0.235, 0.024, 0.094), vec3(0.416, 0.035, 0.133), vec3(0.627, 0.059, 0.180), vec3(0.839, 0.118, 0.251), vec3(0.988, 0.322, 0.392), vec3(1.000, 0.643, 0.643));
const float N = 320.0;

// One pixel of the sheet, as it shows now: light runs along the clouds, and they swell with the sound. lit: how much of it.
vec3 ink(ivec2 t, float lit) {
    vec4 s = texelFetch(Sampler2, t, 0);
    float b = s.r * (1.0 + 0.17 * sin((s.b - When.z * 0.13) * 6.2832)) * lit;
    ivec2 d = t & 3;
    float dither = float(((d.x ^ d.y) & 1) * 8 + (d.y & 1) * 4 + (((d.x ^ d.y) >> 1) & 1) * 2 + ((d.y >> 1) & 1)) / 16.0;
    int k = int(clamp(floor(b * 8.0 + (dither - 0.5) * 0.55), 0.0, 7.0));
    float hue = floor(s.g * 6.0 + 0.5) / 3.0, i = min(floor(hue), 1.0);
    vec3 c = mix(RAMP[int(i) * 8 + k], RAMP[int(i) * 8 + 8 + k], hue - i);
    float star = 1.0 - s.a, blink = 0.8 + 0.2 * sin(When.z * (1.3 + 2.9 * s.b) + s.b * 97.0);
    vec3 tint = s.b < 0.3 ? vec3(1.0, 0.66, 0.84) : s.b > 0.85 ? vec3(0.66, 0.82, 1.0) : vec3(0.98, 0.955, 1.0);
    return c * (1.0 - star * 0.85) + tint * star * blink;
}
// The sheet the way dir, its pixels square and their edges smooth however near they are seen.
vec3 sheet(vec3 dir, float lit, bool fine) {
    vec3 cube = onCube(vec3(dir.x * Turned.x + dir.z * Turned.y, dir.y, dir.z * Turned.x - dir.x * Turned.y));
    vec2 side = vec2(mod(cube.z, 3.0), floor(cube.z / 3.0)) * N, t = (cube.xy * 0.5 + 0.5) * N;
    if (!fine) return ink(ivec2(side + clamp(floor(t), 0.0, N - 1.0)), lit);
    vec2 base = floor(t - 0.5), f = t - 0.5 - base;
    float wide = max(Pixel * N * 0.5 * (1.0 + dot(cube.xy, cube.xy)), 1e-4);
    f = clamp((f - 0.5) / wide + 0.5, 0.0, 1.0);
    ivec2 a = ivec2(side + clamp(base, 0.0, N - 1.0)), b = ivec2(side + clamp(base + 1.0, 0.0, N - 1.0));
    vec3 c = f.x < 1.0 ? (f.y < 1.0 ? ink(a, lit) : vec3(0.0)) : vec3(0.0);
    vec3 x = f.x > 0.0 && f.y < 1.0 ? ink(ivec2(b.x, a.y), lit) : c;
    vec3 y = f.y > 0.0 && f.x < 1.0 ? ink(ivec2(a.x, b.y), lit) : c;
    vec3 z = f.x > 0.0 && f.y > 0.0 ? ink(b, lit) : c;
    return mix(mix(c, x, f.x), mix(y, z, f.x), f.y);
}

// Specks hanging nearer, in the world: those about r blocks off, in cells of size blocks; walking by them, they go by.
vec3 specks(vec3 dir, float r, float size, int layer) {
    vec3 q = (Eye + dir * r) / size + vec3(Block - (Block / 64) * 64) / size;
    vec3 cell = floor(q);
    ivec3 id = ivec3(cell) + ivec3(layer * 577, layer * 131, layer * 47);
    float h = hash(id);
    if (h > 0.34) return vec3(0.0);
    float a = hash(id + ivec3(17, 5, 3)), b = hash(id + ivec3(1, 71, 9)), c = hash(id + ivec3(29, 2, 83));
    vec3 star = (cell + 0.32 + 0.36 * vec3(a, b, c) - q) * size + dir * r;
    float d = length(star), off = abs(d - r);
    vec3 to = star / d - dir;
    float wide = max(0.021 * (0.6 + 0.8 * a) / d, Pixel * 0.6), far = max(max(abs(to.x), abs(to.y)), abs(to.z));
    float lit = 1.0 - smoothstep(wide - Pixel * 0.5, wide + Pixel * 0.5, far);
    return mix(vec3(0.85, 0.7, 1.0), vec3(1.0, 0.3, 0.5), step(0.6, b)) * lit * smoothed(1.0 - off / (size * 0.5)) * (0.4 + 0.5 * c);
}

// Where the ground was: squares of it lit as the burst runs out over them from its user's feet, and again, softer, as the
// space surges; here and there one hangs on, a dark pane of glass.
float ring(float r, float since, float wide) {
    if (since < 0.0 || since > 1.3) return 0.0;
    float front = 78.0 * (1.0 - exp(-since / 0.55)), w = 1.1 + front * wide, off = (r - front) / w;
    return exp(-off * off * (off < 0.0 ? 0.35 : 1.6)) * exp(-since / 0.42);
}
vec3 ground(vec3 dir) {
    if (dir.y > -0.012 || From.y >= -0.05) return vec3(0.0);
    float s = From.y / dir.y;
    if (s > 130.0) return vec3(0.0);
    vec2 q = dir.xz * s + Eye.xz, cell = floor(q), on = abs(q - cell - 0.5);
    ivec3 id = ivec3(ivec2(cell) + Block.xz, 0).xzy;
    float px = s * Pixel / max(-dir.y, 0.05), m = max(on.x, on.y);
    float tile = 1.0 - smoothstep(0.42 - px * 0.6, 0.42 + px * 0.6, m);
    tile = mix(tile, 0.7, smoothstep(0.5, 1.4, px));
    vec2 mid = cell + 0.5 - Eye.xz;
    float h = hash(id + ivec3(0, 7, 0)), h2 = hash(id + ivec3(0, 11, 0));
    float lit = ring(length(mid - From.xz), When.z - Beat.x, 0.055) * (0.12 + 0.88 * h * h);
    lit = max(lit, 0.5 * ring(length(mid - Second.xz), When.z - Beat.y, 0.05) * (0.06 + 0.94 * h * h * h));
    vec3 c = mix(vec3(0.72, 0.03, 0.21), vec3(1.0, 0.42, 0.62), smoothstep(0.35, 0.95, lit)) * smoothstep(0.02, 0.55, lit) * tile;
    if (h2 > 0.955 && s < 60.0) {
        float edge = smoothstep(0.36 - px, 0.42 - px * 0.5, m) * step(m, 0.42 + px);
        c += (vec3(0.045, 0.022, 0.10) + vec3(0.34, 0.09, 0.36) * edge * (0.35 + 0.65 * fract(h2 * 517.0))) * tile * exp(-s / 24.0) * smoothed((When.z - Beat.x - 0.15) / 0.5);
    }
    return c;
}

vec3 space(vec3 dir) {
    float since = When.z - Beat.x, second = When.z - Beat.y, back = max(When.y, 0.0);
    // through the first holes in the ground it is still dark; it blooms as all of it bursts, and swells with the second blow
    float lit = since < 0.0 ? 0.42 : 0.42 + 0.58 * smoothed(since / 0.38) + 0.42 * exp(-since / 0.26);
    if (second >= 0.0) lit += 0.34 * exp(-second / 0.34);
    lit *= 1.0 - 0.45 * smoothed(back / 0.4);
    vec3 c = sheet(dir, lit, true);
    // the stars run together ahead as all of it falls away, and come to a stop
    float rush = When.y >= 0.0 ? 0.42 * smoothed(back / 0.4) : since >= 0.0 ? 0.95 * exp(-since / 0.15) : 0.0;
    if (rush > 0.012) {
        // (each pixel looks a little farther along than the next, in fours: streaks, not strings of dots)
        ivec2 z = ivec2(gl_FragCoord.xy) & 3;
        float dither = float(((z.x ^ z.y) & 1) * 8 + (z.y & 1) * 4 + (((z.x ^ z.y) >> 1) & 1) * 2 + ((z.y >> 1) & 1)) / 16.0;
        for (int i = 0; i < 14; i++) {
            float k = (float(i) + dither) / 14.0;
            c = max(c, sheet(normalize(dir + Look * rush * k), lit, false) * (1.0 - 0.8 * k));
        }
    }
    if (since >= 0.0) c += ground(dir) + specks(dir, 6.0, 2.8, 1) + specks(dir, 13.0, 4.6, 2) * 0.8;
    return c;
}

// ───────────────────────────── the world ─────────────────────────────

float breaks(float far, float h) { return Breaks.x * pow(min(far / Breaks.y, 1.0), Breaks.z) + Breaks.w * h; }
float lands(float far, float h) { return Lands.x * (1.0 - exp(-far / Lands.y)) + Lands.z * h; }
float away(vec3 mid, vec3 from) { return length((mid - from - vec3(0.0, 0.9, 0.0)) * vec3(1.0, 0.8, 1.0)); }

// How much of a block is there because someone stands by it: its middle is mid, someone's feet are at feet, reach.
float by(vec3 mid, float size, vec3 feet, float reach, float wide) {
    float up = max(0.0, max(feet.y - (mid.y + 0.5 * size) - 0.02, mid.y - 0.5 * size - feet.y - 2.1));
    return smoothed((reach - length(vec3(mid.x - feet.x, up * 1.4, mid.z - feet.z))) / wide);
}
// The colours run out of it as it is about to go: violet and deep, its lights last.
vec3 drained(vec3 own, float much) {
    float lum = dot(own, vec3(0.3, 0.55, 0.15));
    vec3 c = mix(vec3(0.018, 0.008, 0.045), vec3(0.60, 0.27, 0.66), smoothstep(0.0, 1.05, pow(lum, 1.25)));
    return mix(own, c, much * 0.92);
}

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy), size = ivec2(ScreenSize);
    vec2 screen = (vec2(p) + 0.5) / ScreenSize * 2.0 - 1.0;
    vec4 w = Inv * vec4(screen, 1.0, 1.0);
    vec3 dir = normalize(w.xyz / w.w);
    float d = Plain == 1 ? 1.0 : texelFetch(Sampler1, p, 0).r;
    vec3 own = Plain == 1 ? vec3(0.0) : texelFetch(Sampler0, p, 0).rgb;
    // how far its colours have run out, and back
    float mends = When.y < 0.0 ? 1.0 : 1.0 - smoothed(When.y / 0.22);
    float runs = smoothstep(0.03, Beat.x * 0.9, When.x) * mends;

    // there: how much of the square this point is on is there; colour: how much of its own it has still; heat: it is about to
    // go; embers: how this pixel of its picture burns then (less than 0: it is too far off for its pixels)
    float there = 1.0, colour = 1.0, heat = 0.0, m = 0.0, h = 0.0, edge = 0.0, embers = -1.0, rim = 9.0, coarse = 1.0;
    vec2 crack = vec2(0.0);
    bool loose = false, up = false;
    if (d < 1.0) {
        w = Inv * vec4(screen, d * 2.0 - 1.0, 1.0);
        vec3 rel = w.xyz / w.w;
        float dist = length(rel);
        // (nothing farther off is a piece of its own, nor by anyone's feet)
        if (dist < 64.0) {
            // which way its face looks: from the nearer of its neighbours each way
            ivec2 q = clamp(p, ivec2(1), size - 2);
            vec2 px = 2.0 / ScreenSize;
            float dl = texelFetch(Sampler1, q - ivec2(1, 0), 0).r, dr = texelFetch(Sampler1, q + ivec2(1, 0), 0).r;
            float dd = texelFetch(Sampler1, q - ivec2(0, 1), 0).r, du = texelFetch(Sampler1, q + ivec2(0, 1), 0).r;
            bool left = abs(dl - d) < abs(dr - d), down = abs(dd - d) < abs(du - d);
            vec4 x = Inv * vec4(screen + vec2(left ? -px.x : px.x, 0.0), (left ? dl : dr) * 2.0 - 1.0, 1.0);
            vec4 y = Inv * vec4(screen + vec2(0.0, down ? -px.y : px.y), (down ? dd : du) * 2.0 - 1.0, 1.0);
            vec3 n = cross(x.xyz / x.w - rel, y.xyz / y.w - rel);
            n = dot(n, rel) > 0.0 ? -n : n;
            n = length(n) > 1e-9 ? normalize(n) : -dir;
            vec3 a = abs(n);
            up = n.y > 0.7;
            vec3 in1 = rel + Eye - n * 0.02, whole = floor(in1), f = abs(in1 - whole - 0.5);
            ivec3 id = ivec3(whole) + Block;
            vec3 mid = whole + 0.5 - Eye;
            m = a.x > a.y && a.x > a.z ? max(f.y, f.z) : a.y > a.z ? max(f.x, f.z) : max(f.x, f.y);
            h = hash(id);
            edge = max(0.045, dist * Pixel * 1.2);
            // (as the pieces burn along their edges, crimson_shard)
            float wide = dist * Pixel * 16.0;
            if (wide < 1.0) {
                vec3 cube = clamp(floor((in1 - whole) * 16.0), 0.0, 15.0);
                vec2 pixel = a.x > a.y && a.x > a.z ? cube.yz : a.y > a.z ? cube.xz : cube.xy, from = min(pixel, 15.0 - pixel);
                rim = min(from.x, from.y);
                embers = ember(ivec2(pixel), rim, id);
                coarse = smoothstep(0.55, 1.0, wide);
            }
            float stays = 0.0;
            if (Shot == 0) {
                stays = by(mid, 1.0, Feet, Near.x + (h - 0.5) * 1.5, Near.y);
                for (int i = 0; i < 8; i++) {
                    vec4 foe = i < 4 ? Foes0[i] : Foes1[i - 4];
                    if (foe.w > 0.0) stays = max(stays, 0.96 * by(mid, 1.0, foe.xyz, foe.w + (h - 0.5) * 0.8, 0.8));
                }
            }
            float far = away(mid, From), to = When.y >= 0.0 ? away(mid, Home) : 1e9;
            // (what flies from where the key was pressed, and what comes back round where they are now, each on its own; what
            // was near the one and is not near the other comes back with the panes)
            bool went = far < Pieces, comes = to < Pieces;
            float when = went ? breaks(far, h) : Beat.x, goes = step(When.x, when);
            float back = comes ? lands(to, h) : landsPane(pane(onCube(dir)).h);
            if (went || comes || stays > 0.0) {
                loose = true;
                colour = 1.0 - smoothstep(when - 0.02, when + 0.16, When.x);
                heat = smoothstep(when - 0.13, when, When.x) * (1.0 - smoothstep(when, when + 0.3, When.x));
                there = max(goes, stays);
                if (When.y >= 0.0) {
                    there = max(there, comes ? step(back, When.y) : clamp((When.y - back) / Lands.w + 1.0, 0.0, 1.0));
                    colour = max(colour, smoothstep(back - 0.02, back + 0.12, When.y));
                    heat = max(heat, smoothstep(back - 0.05, back, When.y) * (1.0 - smoothstep(back, back + 0.16, When.y)) * 0.8 * step(when, When.x));
                }
            }
        }
    }
    vec3 lit = vec3(0.0);
    if (!loose) {
        // what is far off, and the sky: in panes
        vec3 cube = onCube(dir);
        Pane q = pane(cube);
        h = q.h;
        float back = landsPane(h);
        m = 0.0;
        there = step(When.x, Beat.x);
        colour = there;
        crack = cracks(cube, q, When.x, 0.0) * there * mends;
        if (Plain == 1) {
            // (under a shader pack's mod each goes by itself, what is under the camera first; those by the edge of the burst last)
            float far = dir.y < -0.05 ? min(1.0, 0.35 / -dir.y) : 1.0, when = Beat.x * (0.55 + 0.45 * far) + 0.16 * h;
            m = max(abs(q.on.x), abs(q.on.y));
            there = 1.0 - clamp((When.x - when) / 0.2, 0.0, 1.0);
        } else if (there > 0.5) {
            // each a little out of its place already, as the pieces of a broken glass are, and a little brighter or darker
            float shift = smoothstep(0.12 + 0.2 * h, 0.2 + 0.24 * h, When.x) * mends;
            vec2 off = (vec2(hash(q.id + ivec3(0, 0, 40)), hash(q.id + ivec3(0, 0, 80))) - 0.5) * 0.045 * q.size * shift * ScreenSize.y;
            own = texelFetch(Sampler0, clamp(p + ivec2(off), ivec2(0), size - 1), 0).rgb * (1.0 + (fract(h * 37.0) - 0.5) * 0.5 * shift);
        }
        if (When.y >= 0.0) {
            float in2 = step(back, When.y);
            if (Plain == 1) in2 = clamp((When.y - back) / Lands.w + 1.0, 0.0, 1.0);
            // (each lands lit, and the cracks between them heal as the last is in)
            float landed = in2 * step(Beat.x, When.x);
            crack = max(crack, cracks(cube, q, 0.0, 1.0) * landed * (1.0 - smoothstep(Beat.z, Beat.z + 0.15, When.y)));
            there = max(there, in2);
            colour = max(colour, smoothstep(back - 0.01, back + 0.12, When.y));
        }
        // the light leaking through: hotter as the burst nears
        float hot = When.y >= 0.0 && When.x >= Beat.x ? 0.75 : 0.35 + 0.65 * smoothstep(0.2, Beat.x, When.x);
        lit = mix(CRIMSON, HOT, 0.75 * hot) * crack.x * (0.55 + 0.75 * hot) + CRIMSON * crack.y * 0.34 * hot;
    }
    if (there <= 0.0 || m > 0.5 * there && there < 0.9999) {
        gl_FragDepth = 1.0;
        fragColor = Shot == 1 ? vec4(0.0) : vec4(space(dir), 1.0);
        return;
    }
    if (Plain == 1) {
        // (its picture is not to be had: it is left as it is, but for the cracks)
        if (crack.x < 0.3) discard;
        gl_FragDepth = 1.0;
        fragColor = vec4(mix(CRIMSON, HOT, 0.4) * 0.95, 1.0);
        return;
    }
    gl_FragDepth = d;
    float lum = dot(own, vec3(0.3, 0.5, 0.2));
    vec3 c = drained(own, runs);
    if (colour < 1.0) {
        // out of the light of the world: its own colours gone dark and violet, each square a little unlike the next, a little
        // askew as glass laid by hand is, with the clouds over it in it
        vec3 dusk = (lum * vec3(0.205, 0.145, 0.42) + own * vec3(0.13, 0.07, 0.15)) * (0.8 + 0.4 * h) + vec3(0.012, 0.007, 0.028);
        if (up && loose) {
            vec3 n = normalize(vec3((h - 0.5) * 0.11, 1.0, (fract(h * 53.0) - 0.5) * 0.11));
            vec3 r = reflect(dir, n);
            r.y = abs(r.y);
            dusk = dusk * 0.8 + sheet(r, 0.9, false) * (0.16 + 0.5 * pow(1.0 - clamp(-dir.y, 0.0, 1.0), 2.5));
        }
        dusk *= mix(0.45, 1.0, there);
        c = mix(dusk, c, clamp(colour, 0.0, 1.0));
    }
    if (loose) {
        float line = smoothstep(0.5 * there - edge, 0.5 * there - edge * 0.25, m);
        // (one growing or going at their feet has its edge lit, whichever way)
        float grows = (1.0 - colour) * there * (1.0 - there) * 4.0;
        vec3 lined = mix(c, mix(CRIMSON, HOT, 0.35 * grows) * mix(0.8, 1.1, heat), line * (0.35 + 0.55 * h) * max(heat, grows * 0.95));
        c = embers >= 0.0 && there > 0.9999 ? mix(burnt(c, embers, rim, heat), lined, coarse) : lined;
        c += CRIMSON * heat * 0.07;
    }
    c = c * (1.0 - 0.6 * clamp(crack.x, 0.0, 1.0)) + lit;
    fragColor = vec4(c, 1.0);
}
