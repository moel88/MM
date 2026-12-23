#version 150

// (2.237.0) What a pane carries: the picture that was behind it as all of it burst (or, coming back, what is there now), its
// broken edges burning his crimson a pixel at a time as the blocks' do (crimson_void, crimson_shard), gone violet and dark
// as it falls away; a light runs over it as it turns, as over glass.

uniform sampler2D Sampler0;
// (coming back: the depth of what is there now)
uniform sampler2D Sampler1;

// from a way out of the camera that saw the picture to where on it that is
uniform mat4 Pict;
// 1: coming back. Then from the screen to the world about the camera, where its user is, and how far round them the blocks come one by one
uniform int Live;
uniform mat4 Inv;
uniform vec4 Home;

in vec2 on;
in vec4 look;
in vec2 corner;
flat in int side;
flat in int chance;

out vec4 fragColor;

float hash(ivec3 c) {
    uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h ^= h >> 16;
    return float(h & 65535u) / 65535.0;
}
float ember(ivec2 pixel, float in1, ivec3 id) {
    float h = hash(id * 16 + ivec3(pixel, 3)), run = hash(id * 16 + ivec3(pixel / 3, 9));
    if (in1 < 0.5) return smoothstep(0.26, 0.82, 0.6 * run + 0.4 * h);
    if (in1 < 1.5) return step(h, 0.26) * smoothstep(0.35, 0.9, run) * 0.85;
    return in1 < 2.5 ? step(h, 0.05) * 0.4 : 0.0;
}

void main() {
    vec3 dir = side == 0 ? vec3(1.0, on.y, on.x) : side == 1 ? vec3(-1.0, on.y, on.x) : side == 2 ? vec3(on.x, 1.0, on.y)
        : side == 3 ? vec3(on.x, -1.0, on.y) : side == 4 ? vec3(on.x, on.y, 1.0) : vec3(on.x, on.y, -1.0);
    vec4 clip = Pict * vec4(dir, 1.0);
    if (clip.w <= 0.0) discard;
    vec2 seen = clip.xy / clip.w;
    // (a pane at the edge of the screen has a little of its picture only: the rest is dark glass)
    vec2 past = max(abs(seen) - 1.0, 0.0);
    float kept = 1.0 - smoothstep(0.0, 0.25, max(past.x, past.y));
    vec2 uv = clamp(seen * 0.5 + 0.5, 0.001, 0.999);
    vec4 own = texture(Sampler0, uv);
    if (Live == 0) {
        if (own.a < 0.5) discard;
    } else {
        // (the blocks about them come back one by one: not in the panes as well)
        float d = texture(Sampler1, uv).r;
        if (d < 1.0) {
            vec4 w = Inv * vec4(uv * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);
            if (length((w.xyz / w.w - Home.xyz - vec3(0.0, 0.9, 0.0)) * vec3(1.0, 0.8, 1.0)) < Home.w) discard;
        }
    }
    float lum = dot(own.rgb, vec3(0.3, 0.5, 0.2));
    vec3 c = mix(vec3(0.03, 0.012, 0.055), own.rgb, kept);
    vec3 dusk = lum * vec3(0.30, 0.17, 0.46) + own.rgb * vec3(0.16, 0.07, 0.17) + vec3(0.016, 0.008, 0.032);
    c = mix(c, dusk, look.g);
    // the light over it: a band across it, in steps
    float rows = (chance & 256) != 0 ? 16.0 : 8.0;
    vec2 at = (corner * 0.5 + 0.5) * rows, pixel = clamp(floor(at), 0.0, rows - 1.0), from = min(pixel, rows - 1.0 - pixel);
    float across = (pixel.x + pixel.y) / (2.0 * rows - 2.0);
    c += vec3(0.95, 0.52, 0.78) * smoothstep(0.24, 0.0, abs(across - look.b * 1.5 + 0.25)) * step(0.004, look.b) * step(look.b, 0.996) * 0.42;
    float hot = look.r;
    if (hot > 0.004) {
        float in1 = min(from.x, from.y), b = clamp(ember(ivec2(pixel), in1, ivec3(chance, chance / 7, side)) - (1.0 - hot) * 0.95, 0.0, 1.0);
        c = mix(c, vec3(0.70, 0.02, 0.13), smoothstep(0.0, 0.3, b));
        c = mix(c, vec3(1.0, 0.42, 0.55), smoothstep(0.35, 1.0, b));
        c += vec3(1.0, 0.075, 0.2) * hot * 0.09;
    }
    fragColor = vec4(c, 1.0);
}
