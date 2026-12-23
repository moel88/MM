#version 150

// The screen of King Crimson's user in the time their Y erases (2.237.0, client/stand/CrimsonRush), over the frame and
// under the HUD. First what shines in it, half as large (Pass 0; made smaller and smaller after that); then all of it
// (Pass 1): that light spread about it, what shines at the edges trailing after itself in crimson the way it goes by as
// they move and turn, the edges sinking into his crimson in small squares, a ripple and a flash as the world bursts.
// The middle of the screen, where whoever they dodge is, stays as it is.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform int Pass;
uniform vec2 ScreenSize;
// seconds since the press; that, still from when the world began to come back; since then (less than 0: it has not); how much of all this there is
uniform vec4 Clock;
// the beats of the sound (CrimsonVoid.SNAP, DROP, WHOLE)
uniform vec3 Beat;
// how they go to the right and ahead of the way they look (1: a run), how fast, how much of a dash
uniform vec4 Move;
// how far the camera turns to the right and down (heights of the screen a tick)
uniform vec2 Turn;
// the ripple, the trails, the flash (1 or 0: the options), and how much of the light spreads
uniform vec4 Options;

in vec2 at;

out vec4 fragColor;

float smoothed(float v) { v = clamp(v, 0.0, 1.0); return v * v * (3.0 - 2.0 * v); }
// a blow that comes in over a frame or two and dies away
float blow(float since, float tau) { return since <= 0.0 ? 0.0 : smoothed(since / 0.045) * exp(-since / tau); }
float bayer(ivec2 p) {
    ivec2 q = p & 3;
    return (float(((q.x ^ q.y) & 1) * 8 + (q.y & 1) * 4 + (((q.x ^ q.y) >> 1) & 1) * 2 + ((q.y >> 1) & 1)) + 0.5) / 16.0;
}

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    if (Pass == 0) {
        // (the picture is twice as large: one look between four of its pixels)
        uv *= 2.0;
        vec3 c = texture(Sampler0, uv).rgb;
        float most = max(c.r, max(c.g, c.b)), pink = clamp((c.r + c.b) * 0.5 - c.g + 0.11, 0.0, 1.0);
        fragColor = vec4(c * smoothstep(0.26, 0.9, most) * (0.08 + pink * 1.25), 1.0);
        return;
    }
    float aspect = ScreenSize.x / ScreenSize.y, on = Clock.w;
    vec2 q = (uv - 0.5) * vec2(aspect, 1.0), tall = vec2(1.0 / aspect, 1.0);
    bool burst = Clock.y >= Beat.x;
    float b = burst ? Clock.x - Beat.x : -1.0, d = burst ? Clock.x - Beat.y : -1.0, whole = Clock.z < 0.0 ? -1.0 : Clock.z - Beat.z;
    float r = length(q), edge = smoothstep(0.24, 0.86, length(q * vec2(0.80, 1.10)));

    // the ripple out from them as it bursts
    vec2 off = vec2(0.0);
    float snap = blow(b, 0.13);
    if (Options.x > 0.5 && b >= 0.0 && b < 0.9) {
        float front = 1.45 * (1.0 - exp(-b / 0.2)), k = (r - front) / (0.06 + 0.11 * front);
        off += (r > 0.001 ? q / r : vec2(0.0)) * exp(-k * k) * 0.050 * exp(-b / 0.24) * smoothed(b / 0.04);
    }
    vec2 from = uv - off * tall;

    // the colours part a little at the edges, more as it bursts and on a dash
    float part = Options.x * on * (0.0011 + 0.0075 * snap + 0.0035 * blow(d, 0.16) + 0.0040 * Move.w) * (0.25 + edge) * 1.4;
    vec2 away = (r > 0.001 ? q / r : vec2(0.0)) * part * tall;
    vec3 c = texture(Sampler0, from).rgb;
    c.r = texture(Sampler0, from - away).r;
    c.b = texture(Sampler0, from + away).b;

    // what shines trails after itself
    vec2 trail = vec2(Turn.x * 1.5 + Move.x * 0.055, -Turn.y * 1.5) - q * Move.y * 0.10;
    trail *= (1.0 + 1.4 * Move.w) * edge * on * Options.y;
    float far = length(trail);
    if (far > 0.0025) {
        trail *= min(1.0, 0.24 / far);
        float dither = bayer(ivec2(gl_FragCoord.xy));
        vec3 most = vec3(0.0);
        for (int i = 0; i < 12; i++) {
            float k = (float(i) + dither) / 12.0;
            vec3 s = texture(Sampler0, from - trail * k * tall).rgb;
            s *= smoothstep(0.16, 0.62, max(s.r, max(s.g, s.b)));
            most = max(most, s * mix(vec3(1.0, 0.5, 0.68), vec3(0.95, 0.055, 0.25), smoothstep(0.0, 0.45, k)) * pow(1.0 - k, 1.3));
        }
        c = max(c, most * min(1.0, far / 0.02));
    }

    // the light spread about what shines
    vec3 glow = vec3(0.0);
    for (int l = 0; l < 4; l++) {
        float lod = 0.7 + float(l) * 1.15;
        vec2 px = exp2(lod) / (ScreenSize * 0.5);
        vec3 s = textureLod(Sampler1, from + px * vec2(-0.7, -0.7), lod).rgb + textureLod(Sampler1, from + px * vec2(0.7, -0.7), lod).rgb
            + textureLod(Sampler1, from + px * vec2(-0.7, 0.7), lod).rgb + textureLod(Sampler1, from + px * vec2(0.7, 0.7), lod).rgb;
        glow += s * 0.25 * (0.34 - 0.05 * float(l));
    }
    glow *= Options.w * on * (0.62 + 0.5 * snap + 0.45 * blow(d, 0.3) + 0.25 * Move.w);
    c += glow * (1.0 - 0.55 * c);

    // the edges
    float rises = burst ? 1.0 : smoothed(Clock.y / Beat.x) * (Clock.z < 0.0 ? 1.0 : 1.0 - smoothed(Clock.z / 0.25));
    float v = smoothstep(0.40, 1.06, length(q * vec2(0.78, 1.06))) * rises * on;
    float beat = 0.55 * blow(b, 0.3) + 0.6 * blow(d, 0.36) + 0.5 * blow(whole, 0.1) + 0.10 * (0.5 + 0.5 * sin(Clock.x * 5.2));
    c *= 1.0 - v * (0.52 + 0.10 * Move.z);
    // (in squares a few pixels wide, dithered between steps as the clouds are)
    float cell = max(2.0, floor(ScreenSize.y / 270.0 + 0.5));
    vec2 mid = (floor(gl_FragCoord.xy / cell) + 0.5) * cell / ScreenSize - 0.5;
    float rim = smoothstep(0.50, 1.10, length(mid * vec2(aspect, 1.0) * vec2(0.78, 1.06))) * rises * on * (0.11 + 0.10 * Move.z + 0.20 * Move.w + 0.42 * beat);
    rim = floor(rim * 9.0 + bayer(ivec2(gl_FragCoord.xy / cell))) / 9.0;
    c += vec3(0.80, 0.025, 0.21) * rim;

    // the flash, in his crimson
    if (Options.z > 0.5) c += vec3(1.0, 0.13, 0.38) * (0.36 * blow(b, 0.055) + 0.10 * blow(d, 0.09) + 0.18 * blow(whole, 0.06) * on) * (1.0 - 0.35 * c);
    fragColor = vec4(c, 1.0);
}
