#version 150

// (2.232.0) A phantom's own picture: the body's painting in three tones of the phantom's one colour (its dark, itself, its
// light), its eyes as they are. It neither fades in nor out: it is made of blocks a unit wide, and as much of it as there
// is (tone.a) stands, the rest is gone, eaten away in patches from every side, the blocks about to go glowing. The alpha is
// how solid it is laid on the screen (stand_phantom_lay).

uniform sampler2D Sampler0;

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in vec2 skin;
in vec4 tone;
in vec3 rest;
in float shines;
in float far;

out vec4 fragColor;

float hash(ivec3 c) {
    uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h ^= h >> 16;
    return float(h & 65535u) / 65535.0;
}

float patches(vec3 p) {
    ivec3 c = ivec3(floor(p));
    vec3 f = p - vec3(c);
    f = f * f * (3.0 - 2.0 * f);
    float near = mix(mix(hash(c), hash(c + ivec3(1, 0, 0)), f.x), mix(hash(c + ivec3(0, 1, 0)), hash(c + ivec3(1, 1, 0)), f.x), f.y);
    float back = mix(mix(hash(c + ivec3(0, 0, 1)), hash(c + ivec3(1, 0, 1)), f.x), mix(hash(c + ivec3(0, 1, 1)), hash(c + ivec3(1, 1, 1)), f.x), f.y);
    return mix(near, back, f.z);
}

void main() {
    vec4 own = texture(Sampler0, skin);
    if (own.a < 0.1) discard;
    // which block of it this is, and when that goes (0 the last to go, 1 the first)
    ivec3 block = ivec3(floor(rest + 0.01));
    float goes = 0.12 + (0.68 * patches(vec3(block) / 3.6 + vec3(7.0, 3.0, 11.0)) + 0.32 * hash(block) - 0.2) * 1.25;
    float there = tone.a * 1.02;
    if (goes > there) discard;

    vec3 full = tone.rgb / max(max(tone.r, tone.g), max(tone.b, 0.001));
    vec3 dark = tone.rgb * vec3(0.2, 0.1, 0.4), light = mix(vec3(1.0), full, 0.68);
    float lum = dot(own.rgb, vec3(0.35, 0.45, 0.2));
    vec3 c = mix(mix(dark, tone.rgb, min(1.0, lum / 0.42)), light, max(0.0, lum - 0.42) / 0.58 * 0.72);
    float solid = 0.78;
    if (tone.a < 0.985 && goes > there - 0.09) { c = mix(vec3(1.0), full, 0.58); solid = 0.92; }
    else if (shines > 0.5) { c = own.rgb; solid = 0.95; }
    float fog = clamp((far - FogStart) / max(FogEnd - FogStart, 0.001), 0.0, 1.0) * FogColor.a;
    fragColor = vec4(mix(c, FogColor.rgb, fog), solid);
}
