#version 150

// (2.239.0) The edges of a screen while King Crimson's Epitaph is open (client/stand/CrimsonEpitaphHud): a crimson tide of
// blocks along them, bright where it ends, dark where it comes from, that breathes slowly in and out; now and then a block
// of it breaks loose. Its user's is a thin rim; whoever it took out of their own hands sees it stand far in. Nothing of it
// lies over the middle.

uniform vec2 ScreenSize;
// its clock (seconds), how far in from the edges it reaches (halves of the screen's height), how solid, and whether this is one it took (1) or its user (0)
uniform vec4 Look;

out vec4 fragColor;

float hash(ivec3 c) {
    uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(c.z) * 1274126177u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h ^= h >> 16;
    return float(h & 65535u) / 65535.0;
}

float drifts(vec3 p) {
    ivec3 c = ivec3(floor(p));
    vec3 f = p - vec3(c);
    f = f * f * (3.0 - 2.0 * f);
    float near = mix(mix(hash(c), hash(c + ivec3(1, 0, 0)), f.x), mix(hash(c + ivec3(0, 1, 0)), hash(c + ivec3(1, 1, 0)), f.x), f.y);
    float far = mix(mix(hash(c + ivec3(0, 0, 1)), hash(c + ivec3(1, 0, 1)), f.x), mix(hash(c + ivec3(0, 1, 1)), hash(c + ivec3(1, 1, 1)), f.x), f.y);
    return mix(near, far, f.z);
}

void main() {
    float side = max(3.0, floor(ScreenSize.y / 54.0 + 0.5));
    // (counted from the middle, so that the edges cut it alike)
    vec2 on = (gl_FragCoord.xy - 0.5 * ScreenSize) / side;
    ivec2 c = ivec2(floor(on));
    vec2 m = (vec2(c) + 0.5) * side, half_ = 0.5 * ScreenSize;
    vec2 e = max(vec2(0.0), half_ - abs(m)) / half_.y;
    // how far in a block is: from the nearest edge, the corners rounded off
    float r = 0.55, d = min(e.x, e.y);
    if (e.x < r && e.y < r) d = r - length(vec2(r) - e);
    float t = Look.x, n = 0.62 * drifts(vec3(vec2(c) / 7.0 + 31.0, t * 0.55)) + 0.38 * drifts(vec3(vec2(c) / 2.6 + 77.0, t * 0.9));
    float into = Look.y * (0.35 + 1.25 * n) - max(d, 0.0) - 0.004;

    float there = smoothstep(0.0, 0.012, into), rim = 0.024 + 0.012 * Look.w;
    vec3 col = into < rim ? vec3(0.86, 0.06, 0.20) : into < 2.6 * rim ? vec3(0.50, 0.02, 0.13) : vec3(0.20, 0.008, 0.065);
    float solid = into < rim ? 0.95 : into < 2.6 * rim ? 0.88 : 0.80;
    if (there < 1.0) {
        // one that has broken loose, a little way before it: it goes smaller as it goes
        float own = hash(ivec3(c, 5)), beat = t * 0.8 + own * 6.0;
        int k = int(floor(beat));
        if (into > -0.11 - 0.05 * Look.w && hash(ivec3(c, 40 + k)) > 0.965) {
            float f = fract(beat), left = smoothstep(0.0, 0.15, f) * (1.0 - smoothstep(0.35, 1.0, f));
            vec2 q = abs(fract(on) - 0.5);
            if (max(q.x, q.y) < 0.46 * left) { fragColor = vec4(0.86, 0.06, 0.20, 0.9 * Look.z * smoothstep(0.0, 0.04, Look.y)); return; }
        }
        if (there <= 0.0) discard;
    }
    fragColor = vec4(col, there * solid * Look.z);
}
