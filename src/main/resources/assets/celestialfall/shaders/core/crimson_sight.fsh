#version 150

// (2.239.0) The edges of a screen while King Crimson's Epitaph is open (client/stand/CrimsonEpitaphHud): blocks of his
// crimson, thickest in the corners and along the edges, that come and go one by one. Its user's are few; whoever it took
// out of their own hands sees them stand far in, and darker. Nothing of it lies over the middle.

uniform vec2 ScreenSize;
// its clock (seconds), how far in from the edges it reaches (halves of the screen's height), how solid, and whether this is one it took (1) or its user (0)
uniform vec4 Look;

out vec4 fragColor;

float hash(ivec2 c, int k) {
    uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u + uint(k) * 1274126177u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h ^= h >> 16;
    return float(h & 65535u) / 65535.0;
}

void main() {
    float side = max(3.0, floor(ScreenSize.y / 60.0 + 0.5));
    // (counted from the middle, so that both sides are alike)
    ivec2 c = ivec2(floor((gl_FragCoord.xy - 0.5 * ScreenSize) / side));
    vec2 m = (vec2(c) + 0.5) * side + 0.5 * ScreenSize;
    vec2 e = max(vec2(0.0), min(m, ScreenSize - m)) / (0.5 * ScreenSize.y);
    // how far in it is: from the nearest edge, less near a corner
    float d = e.x * e.y / (e.x + e.y + 0.001) + 0.35 * min(e.x, e.y);
    float thick = 1.0 - d / max(0.02, Look.y);
    if (thick <= 0.0) discard;

    // each comes and goes in its own time
    float own = hash(c, 7), t = Look.x * mix(0.7, 1.0, own) + own * 9.0;
    int k = int(floor(t));
    float f = fract(t);
    float n = mix(hash(c, k), hash(c, k + 1), f * f * (3.0 - 2.0 * f));
    float on = smoothstep(0.0, 0.14, thick * 1.25 - n);
    if (on <= 0.0) discard;

    float tone = 0.62 * thick + 0.5 * hash(c, 3) - 0.3 * Look.w;
    vec3 col = tone < 0.36 ? vec3(0.17, 0.01, 0.055) : tone < 0.72 ? vec3(0.36, 0.015, 0.10) : vec3(0.63, 0.035, 0.17);
    fragColor = vec4(col, on * Look.z * (0.5 + 0.5 * thick));
}
