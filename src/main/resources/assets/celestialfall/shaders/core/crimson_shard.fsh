#version 150

// (2.236.0) A piece of the world: its own colours in the world's light, gone dark and violet as the squares left standing
// are (crimson_void). As it breaks loose the edges it broke along glow his crimson, a pixel of its picture at a time, as
// embers do, and a few of the pixels beside them have caught; its own picture is still plain between them.

uniform sampler2D Sampler0;

in vec2 skin;
in vec4 tint;
in vec3 lit;
in float heat;
in vec2 side;
flat in int chance;

out vec4 fragColor;

float hash(ivec3 c) {
    uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h ^= h >> 16;
    return float(h & 65535u) / 65535.0;
}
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

void main() {
    vec4 own = texture(Sampler0, skin);
    if (own.a < 0.1) discard;
    vec3 c = own.rgb * tint.rgb;
    float lum = dot(c, vec3(0.3, 0.5, 0.2));
    vec3 dusk = lum * vec3(0.155, 0.115, 0.31) + c * vec3(0.05, 0.03, 0.06) + vec3(0.010, 0.007, 0.023);
    c = mix(dusk, c * lit, tint.a);
    float hot = clamp(heat, 0.0, 1.0);
    if (hot > 0.0) {
        vec2 at = (side * 0.5 + 0.5) * 16.0, pixel = clamp(floor(at), 0.0, 15.0), from = min(pixel, 15.0 - pixel);
        float m = max(abs(side.x), abs(side.y)), wide = max(fwidth(at.x), fwidth(at.y)), in1 = min(from.x, from.y);
        // their light on the side about them, and they themselves (far off, where a pixel of the side is less than one of
        // the screen's: what they come to together)
        c = mix(c, c * 0.75 + vec3(0.62, 0.02, 0.1) * (0.3 + lum), hot * (0.06 + 0.34 * pow(m, 6.0)));
        vec3 near = burnt(c, ember(ivec2(pixel), in1, ivec3(chance, chance / 7, 5)), in1, hot);
        vec3 far = mix(c, vec3(0.8, 0.07, 0.17), 0.6 * smoothstep(0.86, 1.0, m) * hot);
        c = mix(near, far, smoothstep(0.55, 1.1, wide));
    }
    fragColor = vec4(c, 1.0);
}
