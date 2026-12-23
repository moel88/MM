#version 150

// King Crimson's Y (2.236.0, client/stand/CrimsonVoid): the world as its user sees it in the time they erased. The ground,
// the walls and the sky break up block by block, in a wave out from where they pressed the key, and what is behind them is
// space: black, a dust of small stars, a few of them his crimson. Only the squares near their feet stay, dark, growing out
// of nothing as they come and shrinking behind them (they walk on the world still), and a few under whoever else there is.
// As it is over they come back the way they went. What is broken leaves the farthest depth behind it: everyone is drawn
// after this, over it, whole, the walls between gone.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

// from the screen to the world about the camera
uniform mat4 Inv;
// whoever else there is, about the camera (x, y, z of their feet) and how far round them a few squares stay (0: nobody)
uniform mat4 Foes0;
uniform mat4 Foes1;
uniform vec2 ScreenSize;
// how wide a pixel is seen (radians)
uniform float Pixel;
// where the camera is: the block, and where in it
uniform ivec3 Block;
uniform vec3 Eye;
// about the camera: where the key was pressed; where its user was as it all began to come back; where their feet are now
uniform vec3 From;
uniform vec3 Home;
uniform vec3 Feet;
// how far round their feet the squares are whole, and over how much more they are gone
uniform vec2 Near;
// seconds since the press; since it began to come back (less than 0: it has not); its clock
uniform vec3 When;
// when a block goes (CrimsonVoid.breaks): how long the wave takes, how far its first third reaches, how uneven it is; how long one shrinks
uniform vec4 Breaks;
// when it is back (CrimsonVoid.lands), the same
uniform vec4 Lands;
// up to how far a block that goes is a piece of its own, drawn flying (gone from here at once)
uniform float Pieces;
// 1: a shader pack's frame, whose picture and depth are not to be had: all of the screen goes in panes, as the sky does
uniform int Plain;

in vec2 at;

out vec4 fragColor;

const vec3 CRIMSON = vec3(1.0, 0.075, 0.2);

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

float value(vec3 p) {
    ivec3 c = ivec3(floor(p));
    vec3 f = p - vec3(c);
    f = f * f * (3.0 - 2.0 * f);
    float near = mix(mix(hash(c), hash(c + ivec3(1, 0, 0)), f.x), mix(hash(c + ivec3(0, 1, 0)), hash(c + ivec3(1, 1, 0)), f.x), f.y);
    float back = mix(mix(hash(c + ivec3(0, 0, 1)), hash(c + ivec3(1, 0, 1)), f.x), mix(hash(c + ivec3(0, 1, 1)), hash(c + ivec3(1, 1, 1)), f.x), f.y);
    return mix(near, back, f.z);
}

// a way out of the middle, as a place on a cube's side: (-1 to 1, -1 to 1, which side)
vec3 onCube(vec3 d) {
    vec3 a = abs(d);
    if (a.x >= a.y && a.x >= a.z) return vec3(d.zy / a.x, d.x > 0.0 ? 0.0 : 1.0);
    if (a.y >= a.z) return vec3(d.xz / a.y, d.y > 0.0 ? 2.0 : 3.0);
    return vec3(d.xy / a.z, d.z > 0.0 ? 4.0 : 5.0);
}

// Stars, a square each (the game's own are): n of their cells across a side of the cube round the camera, one in a cell or
// none (chance), size of one in cells. Some have a cross of light through them (cross: how long its arms are, in cells).
vec3 stars(vec3 cube, float n, int layer, float chance, float size, float arms) {
    vec2 g = cube.xy * n;
    vec2 cell = floor(g);
    ivec3 id = ivec3(ivec2(cell), int(cube.z) + layer * 16);
    float h = hash(id);
    if (h > chance) return vec3(0.0);
    float a = hash(id + ivec3(311, 97, 0)), b = hash(id + ivec3(53, 701, 0)), k = hash(id + ivec3(911, 13, 0));
    vec2 o = abs(g - cell - (0.5 + (vec2(a, b) - 0.5) * (1.0 - 2.0 * max(arms, size))));
    // (a pixel, in cells: the cube's sides are seen a little smaller toward their edges)
    float px = Pixel * n * (1.0 + dot(cube.xy, cube.xy));
    float r = max(size * (0.45 + 0.55 * k), px * 0.55), far = max(o.x, o.y), near = min(o.x, o.y);
    float lit = 1.0 - smoothstep(r - px * 0.5, r + px * 0.5, far);
    float glow = 0.0;
    if (arms > 0.0) {
        float w = max(size * 0.22, px * 0.45), len = arms * (0.6 + 0.4 * k) * (0.82 + 0.18 * sin(When.z * (1.1 + 1.7 * a) + 40.0 * b));
        glow = (1.0 - smoothstep(w - px * 0.5, w + px * 0.5, near)) * max(0.0, 1.0 - far / len);
    }
    float blink = 0.78 + 0.22 * sin(When.z * (0.7 + 2.3 * b) + 6.2832 * a);
    vec3 tint = arms > 0.0 ? mix(vec3(1.0, 0.16, 0.42), vec3(1.0, 0.5, 0.72), a) : mix(vec3(0.62, 0.66, 1.0), vec3(1.0, 0.9, 0.96), b);
    if (arms <= 0.0 && k > 0.93) tint = vec3(1.0, 0.36, 0.55);
    return tint * blink * (lit * mix(0.35, 1.0, k) + glow * 0.8);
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
    return mix(vec3(0.7, 0.62, 1.0), vec3(1.0, 0.3, 0.5), step(0.72, b)) * lit * smoothed(1.0 - off / (size * 0.5)) * (0.35 + 0.4 * c);
}

vec3 space(vec3 dir) {
    // hardly a cloud in it: a veil of violet, and across it a thinner one of his crimson
    float broad = value(dir * 2.3 + 11.0) * 0.6 + value(dir * 5.1 + 3.0) * 0.4;
    float band = 1.0 - abs(dot(dir, normalize(vec3(0.42, 0.78, -0.46)))) * 1.7;
    float torn = value(dir * 3.7 - 7.0) * 0.55 + value(dir * 9.3 + 21.0) * 0.3 + value(dir * 21.0) * 0.15;
    vec3 c = vec3(0.0055, 0.0045, 0.014) + vec3(0.018, 0.011, 0.047) * smoothed(broad * 1.7 - 0.45);
    c += vec3(0.085, 0.006, 0.036) * smoothed(band) * smoothed(torn * 2.4 - 0.95);
    vec3 cube = onCube(dir);
    c += stars(cube, 64.0, 1, 0.42, 0.085, 0.0) * 0.42;
    c += stars(cube, 27.0, 2, 0.3, 0.062, 0.0) * 0.85;
    c += stars(cube, 11.0, 3, 0.13, 0.034, 0.0) * 1.15;
    c += stars(cube, 5.0, 4, 0.24, 0.022, 0.2) * 1.1;
    c += specks(dir, 7.0, 3.0, 1) + specks(dir, 13.0, 4.6, 2) * 0.8 + specks(dir, 23.0, 7.0, 3) * 0.7;
    return c;
}

float breaks(float far, float h) { return Breaks.x * (1.0 - exp(-far / Breaks.y)) + Breaks.z * h; }
float lands(float far, float h) { return Lands.x * (1.0 - exp(-far / Lands.y)) + Lands.z * h; }
float away(vec3 mid, vec3 from) { return length((mid - from - vec3(0.0, 0.9, 0.0)) * vec3(1.0, 0.8, 1.0)); }

// How much of a block is there because someone stands by it: its middle is mid, someone's feet are at feet, reach.
float by(vec3 mid, float size, vec3 feet, float reach, float wide) {
    float up = max(0.0, max(feet.y - (mid.y + 0.5 * size) - 0.02, mid.y - 0.5 * size - feet.y - 2.1));
    return smoothed((reach - length(vec3(mid.x - feet.x, up * 1.4, mid.z - feet.z))) / wide);
}

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy), size = ivec2(ScreenSize);
    vec2 screen = (vec2(p) + 0.5) / ScreenSize * 2.0 - 1.0;
    vec4 w = Inv * vec4(screen, 1.0, 1.0);
    vec3 dir = normalize(w.xyz / w.w);
    float d = Plain == 1 ? 1.0 : texelFetch(Sampler1, p, 0).r;
    vec3 own = Plain == 1 ? vec3(0.0) : texelFetch(Sampler0, p, 0).rgb;

    // there: how much of the square this point is on is there; colour: how much of its own it has still; heat: it is about to
    // go; embers: how this pixel of its picture burns then (less than 0: it is too far off for its pixels)
    float there, colour, heat = 0.0, crack = 0.0, m, h, edge, embers = -1.0, ring = 9.0, coarse = 1.0;
    if (d < 1.0) {
        w = Inv * vec4(screen, d * 2.0 - 1.0, 1.0);
        vec3 rel = w.xyz / w.w;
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
        // the block it is of (far off, several of them together: one is a pixel or two there)
        float dist = length(rel), cell = dist < 26.0 ? 1.0 : dist < 58.0 ? 2.0 : 4.0;
        vec3 in1 = (rel + Eye - n * 0.02) / cell + vec3(Block - ivec3(floor(vec3(Block) / cell)) * int(cell)) / cell;
        vec3 whole = floor(in1), f = abs(in1 - whole - 0.5);
        ivec3 id = ivec3(whole) + ivec3(floor(vec3(Block) / cell));
        vec3 mid = (vec3(id) + 0.5) * cell - vec3(Block) - Eye;
        m = a.x > a.y && a.x > a.z ? max(f.y, f.z) : a.y > a.z ? max(f.x, f.z) : max(f.x, f.y);
        h = hash(id);
        edge = max(0.045 / cell, dist * Pixel * 1.2 / cell);
        // (as the pieces burn along their edges, crimson_shard)
        float wide = dist * Pixel * 16.0;
        if (wide < 1.0) {
            vec3 cube = clamp(floor((in1 - whole) * 16.0), 0.0, 15.0);
            vec2 pixel = a.x > a.y && a.x > a.z ? cube.yz : a.y > a.z ? cube.xz : cube.xy, from = min(pixel, 15.0 - pixel);
            ring = min(from.x, from.y);
            embers = ember(ivec2(pixel), ring, id);
            coarse = smoothstep(0.55, 1.0, wide);
        }

        float far = away(mid, From), when = breaks(far, h);
        float out1 = far < Pieces && cell < 1.5 ? step(When.x, when) : 1.0 - clamp((When.x - when) / Breaks.w, 0.0, 1.0);
        colour = min(out1, 1.0) * (1.0 - smoothstep(when - 0.02, when + 0.1, When.x));
        colour = max(colour, 1.0 - smoothstep(when - 0.03, when + 0.3, When.x));
        heat = smoothstep(when - 0.15, when, When.x) * (1.0 - smoothstep(when, when + 0.3, When.x));
        float stays = by(mid, cell, Feet, Near.x + (h - 0.5) * 1.5, Near.y);
        for (int i = 0; i < 8; i++) {
            vec4 foe = i < 4 ? Foes0[i] : Foes1[i - 4];
            if (foe.w > 0.0) stays = max(stays, 0.96 * by(mid, cell, foe.xyz, foe.w + (h - 0.5) * 0.8, 0.8));
        }
        there = max(out1, stays);
        if (When.y >= 0.0) {
            float to = away(mid, Home), back = lands(to, h);
            float in2 = to < Pieces && cell < 1.5 ? step(back, When.y) : clamp((When.y - back) / Lands.w + 1.0, 0.0, 1.0);
            there = max(there, in2);
            colour = max(colour, smoothstep(back - 0.02, back + 0.12, When.y));
            heat = max(heat, smoothstep(back - 0.05, back, When.y) * (1.0 - smoothstep(back, back + 0.16, When.y)) * 0.8);
        }
    } else {
        // the sky: it cracks into panes, crimson along the cracks, and each goes a square at a time, out of the light as it does
        vec3 cube = onCube(dir);
        vec2 g = cube.xy * 7.0, cell = floor(g), on = g - cell, sub = floor(on * 3.0);
        float pane = hash(ivec3(ivec2(cell), int(cube.z) + 640));
        h = hash(ivec3(ivec2(cell * 3.0 + sub), int(cube.z) + 650));
        vec2 f = abs(on * 3.0 - sub - 0.5), whole = abs(on - 0.5);
        m = max(f.x, f.y);
        edge = max(0.03, Pixel * 27.0);
        // (under a shader pack's mod all there is goes this way: what is under the camera first, as far off as the ground there)
        float far = Plain == 1 && dir.y < -0.05 ? min(60.0, 3.5 / -dir.y - 3.5) : 60.0;
        float cracks = breaks(far, 0.0) + 0.02 + 0.2 * pane - 0.1 * max(0.0, dir.y), when = cracks + 0.13 * h;
        there = 1.0 - clamp((When.x - when) / 0.2, 0.0, 1.0);
        colour = 1.0 - smoothstep(when - 0.06, when + 0.14, When.x);
        heat = smoothstep(when - 0.05, when, When.x) * (1.0 - smoothstep(when + 0.12, when + 0.3, When.x)) * 0.45;
        crack = smoothstep(cracks - 0.16, cracks - 0.02, When.x) * (1.0 - smoothstep(when, when + 0.1, When.x));
        if (When.y >= 0.0) {
            float back = lands(60.0, 0.0) + 0.06 * pane + 0.05 * h;
            there = max(there, clamp((When.y - back) / 0.12 + 1.0, 0.0, 1.0));
            colour = max(colour, smoothstep(back - 0.06, back + 0.08, When.y));
            // (the squares' edges are out as they meet: only the cracks between the panes are left, and heal)
            heat = max(heat, smoothstep(back - 0.12, back - 0.07, When.y) * (1.0 - smoothstep(back - 0.03, back + 0.04, When.y)) * 0.45);
            crack = max(crack, smoothstep(back - 0.1, back, When.y) * (1.0 - smoothstep(back + 0.02, back + 0.18, When.y)));
        }
        // the cracks between them: each runs along its side from one end of it to the other as it comes, and shrinks back as it
        // goes, and there is none along some (the two panes beside it know it by the same place)
        bool upright = whole.x > whole.y;
        ivec2 at1 = ivec2(cell) + (upright ? ivec2(on.x > 0.5 ? 1 : 0, 0) : ivec2(0, on.y > 0.5 ? 1 : 0));
        float s = hash(ivec3(at1, int(cube.z) + (upright ? 660 : 670))), run = upright ? on.y : on.x;
        run = fract(s * 7.0) > 0.5 ? 1.0 - run : run;
        float thin = max(0.007 + 0.012 * s, Pixel * 7.0);
        crack = step(0.3, s) * (0.45 + 0.55 * s) * step(run, crack * 1.6) * smoothstep(0.5 - thin, 0.5 - thin * 0.4, max(whole.x, whole.y));
    }
    if (there <= 0.0 || m > 0.5 * there && there < 0.9999) {
        gl_FragDepth = 1.0;
        fragColor = vec4(space(dir), 1.0);
        return;
    }
    if (Plain == 1) {
        // (its picture is not to be had: it is left as it is, but for the cracks)
        if (crack < 0.3) discard;
        gl_FragDepth = 1.0;
        fragColor = vec4(CRIMSON * 0.9, 1.0);
        return;
    }
    gl_FragDepth = d;
    // out of the light of the world: its own colours gone dark and violet, each square a little unlike the next
    float lum = dot(own, vec3(0.3, 0.5, 0.2));
    vec3 dusk = (lum * vec3(0.215, 0.155, 0.43) + own * vec3(0.15, 0.085, 0.17)) * (0.8 + 0.4 * h) + vec3(0.011, 0.007, 0.026);
    dusk *= mix(0.4, 1.0, there);
    vec3 c = mix(dusk, own, clamp(colour, 0.0, 1.0));
    float rim = smoothstep(0.5 * there - edge, 0.5 * there - edge * 0.25, m);
    vec3 lined = mix(c, CRIMSON * mix(0.75, 1.1, heat), rim * (0.35 + 0.55 * h) * max(heat, (1.0 - colour) * (1.0 - there) * 0.55));
    c = embers >= 0.0 && there > 0.9999 ? mix(burnt(c, embers, ring, heat), lined, coarse) : lined;
    c = mix(c + CRIMSON * heat * 0.07, CRIMSON * 1.1, crack);
    fragColor = vec4(c, 1.0);
}
