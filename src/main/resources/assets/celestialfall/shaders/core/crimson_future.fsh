#version 150

// (2.239.0) How light each point of what will be is, not its colour (crimson_future_lay gives it King Crimson's): red how
// light, green how much of it glows, about to go, blue how solid it is laid; its alpha tells a mark from a body. It neither
// fades in nor out: it is made of blocks two pixels wide, and as much of it as there is (Look.y) stands, the rest eaten away
// in patches.

uniform sampler2D Sampler0;
// how solid; how much of it is there (1 all, 0 none); how much it glows; whether it has a skin (1) or is a mark (0)
uniform vec4 Look;
// only an arm that strikes: where its middle begins, at what strikes, and how far back from there it goes (0: the whole body)
uniform vec4 Limb;
// and which way back from there, how far about its middle it is there, and how much further a block back
uniform vec4 Arm;
uniform float Widens;

in vec2 skin;
in vec4 tone;
in vec3 on;
in vec3 there;
in float light;
in float ahead;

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
    float value = tone.r * light, hot = max(Look.z, tone.g);
    if (Look.w > 0.5) {
        vec4 own = texture(Sampler0, skin);
        if (own.a * tone.a < 0.1) discard;
        value *= dot(own.rgb, vec3(0.32, 0.5, 0.18));
        // (the inside of it, seen where a part has gone)
        if (!gl_FrontFacing) value *= 0.45;
        // (what comes at the eye is not laid over all that is seen: it breaks off before it is there)
        float left = min(Look.y, smoothstep(0.35, 1.3, ahead));
        // (behind the arm the body breaks off, block by block, and beside it: a head or a chest near a fist is not what strikes)
        if (Limb.w > 0.0) {
            vec3 off = there - Limb.xyz;
            float back = dot(off, Arm.xyz), aside = length(off - back * Arm.xyz) / (Arm.w + Widens * clamp(back, 0.0, 1.6));
            left = min(left, 1.0 - 0.98 * max(smoothstep(0.62 * Limb.w, 1.12 * Limb.w, length(off)), smoothstep(1.0, 1.25, aside)));
        }
        if (left < 0.999) {
            ivec3 block = ivec3(floor(on * 8.5 + vec3(0.37, 0.13, 0.29)));
            float goes = 0.06 + 0.88 * (0.55 * patches(vec3(block) / 3.4 + 5.0) + 0.27 * hash(block) + 0.18 * (1.0 - clamp(on.y / 2.1, 0.0, 1.0)));
            if (goes > left) discard;
            hot = max(hot, 1.0 - clamp((left - goes) / 0.13, 0.0, 1.0));
        }
    }
    if (Look.w < 0.5 && ahead < 0.45) discard;
    fragColor = vec4(value, hot, Look.x * tone.b, Look.w > 0.5 ? 1.0 : 0.75);
}
