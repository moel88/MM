#version 150

// King Crimson's Y (2.236.0, client/stand/CrimsonBodies): lays bodies drawn into a picture of their own on the screen: its
// user as they see themselves in the time they erased, evenly see-through (none of a body's insides show through it), or
// their clone as it goes: it does not fade, it is made of blocks two of its pixels wide, eaten away in patches, the ones
// about to go glowing his crimson. What of the world stood before them was kept out of the picture as it was drawn.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

// from the screen to the world about the camera
uniform mat4 Inv;
uniform vec2 ScreenSize;
// where their feet are about the camera, and the way they face (cosine, sine)
uniform vec3 Feet;
uniform vec2 Turn;
// how solid they are; how much of them is there (1 all, 0 none); how far out of the world's light
uniform vec3 Look;

in vec2 at;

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
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec4 c = texelFetch(Sampler0, p, 0);
    if (c.a < 0.02) discard;
    float d = texelFetch(Sampler1, p, 0).r;
    vec3 col = c.rgb;
    if (Look.y < 0.999) {
        vec4 w = Inv * vec4((vec2(p) + 0.5) / ScreenSize * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);
        vec3 o = w.xyz / w.w - Feet;
        // on the body, as it stands: so the blocks are square to it
        vec3 on = vec3(o.x * Turn.x + o.z * Turn.y, o.y, o.z * Turn.x - o.x * Turn.y) * 8.5 + vec3(0.37, 0.13, 0.29);
        ivec3 block = ivec3(floor(on));
        float goes = 0.06 + 0.88 * (0.55 * patches(vec3(block) / 3.4 + 5.0) + 0.27 * hash(block) + 0.18 * (1.0 - clamp(o.y / 2.1, 0.0, 1.0)));
        if (goes > Look.y) discard;
        float hot = 1.0 - clamp((Look.y - goes) / 0.13, 0.0, 1.0);
        col = mix(col, vec3(1.0, 0.1, 0.24) * (0.6 + 0.6 * dot(col, vec3(0.3, 0.5, 0.2))), hot);
    }
    float lum = dot(col, vec3(0.3, 0.5, 0.2));
    // (lifted a little: a dark skin is still there to be seen before the black of the space)
    col = mix(col, (lum * 0.9 + 0.125) * vec3(0.8, 0.68, 1.16) + col * 0.3, Look.z);
    gl_FragDepth = d;
    fragColor = vec4(col, c.a * Look.x);
}
