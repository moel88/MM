#version 150

// (2.232.0) Lays the phantoms' picture (stand_phantom) on the screen, see-through, where nothing of the world is nearer:
// its own depth is what is tested, brought a hair nearer so that a phantom over the body it parts from is seen. Where one
// phantom ends, or a part of it stands before another part, its edge is drawn, a fine bright line: so each of a row of
// them, and each limb of one, is read. Close round them their red light glows, stronger the nearer their edge.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
// the projection's third row (how far a depth is: y / (2d - 1 + x)), and how large a screen pixel is a block away
uniform vec3 Lens;
// the glow round them: how far it reaches (blocks), and how many pixels that is at the nearest of them
uniform vec2 Glow;

in vec2 at;

out vec4 fragColor;

float away(float d) { return Lens.y / (d * 2.0 - 1.0 + Lens.x); }

float beyond(ivec2 p, ivec2 size, float here) {
    if (any(lessThan(p, ivec2(0))) || any(greaterThanEqual(p, size))) return 0.0;
    float d = texelFetch(Sampler1, p, 0).r;
    return d >= 1.0 || away(d) > here ? 1.0 : 0.0;
}

float alpha(ivec2 p, vec2 off, ivec2 size) {
    ivec2 q = p + ivec2(floor(off + 0.5));
    return any(lessThan(q, ivec2(0))) || any(greaterThanEqual(q, size)) ? 0.0 : texelFetch(Sampler0, q, 0).a;
}

float laid(float me) {
    float nearer = max(0.05, me - 0.012);
    return clamp((Lens.y / nearer - Lens.x) * 0.5 + 0.5, 0.0, 1.0);
}

void main() {
    ivec2 size = textureSize(Sampler0, 0), p = ivec2(gl_FragCoord.xy);
    vec4 c = texelFetch(Sampler0, p, 0);
    if (c.a < 0.004) {
        float most = 0.0, there = 1.0;
        vec3 of = vec3(0.0);
        for (int i = 0; i < 16; i++) {
            float turn = 0.3926991 * (float(i) + 0.5), miss = 0.0, hit = 0.0;
            vec2 way = vec2(cos(turn), sin(turn)) * Glow.y;
            for (int k = 1; k <= 4; k++) {
                float r = float(k) / 4.0;
                if (alpha(p, way * r, size) >= 0.004) { hit = r; break; }
                miss = r;
            }
            if (hit == 0.0) continue;
            // (where along the way it begins, closer: the glow falls off evenly, not in steps)
            for (int k = 0; k < 3; k++) {
                float r = (miss + hit) * 0.5;
                if (alpha(p, way * r, size) >= 0.004) hit = r; else miss = r;
            }
            ivec2 q = p + ivec2(floor(way * hit + 0.5));
            float d = away(texelFetch(Sampler1, q, 0).r), g = 1.0 - Glow.y * hit * d * Lens.z / Glow.x;
            if (g > most) { most = g; there = d; of = texelFetch(Sampler0, q, 0).rgb; }
        }
        if (most <= 0.0) discard;
        gl_FragDepth = laid(there);
        fragColor = vec4(mix(vec3(1.0, 0.07, 0.14), of, 0.15), 0.5 * most * most);
        return;
    }
    float me = away(texelFetch(Sampler1, p, 0).r);
    float past = me + 0.05 + 5.0 * me * Lens.z;
    int r = max(1, int(float(size.y) / 700.0 + 0.5));
    float edge = max(max(beyond(p + ivec2(r, 0), size, past), beyond(p - ivec2(r, 0), size, past)), max(beyond(p + ivec2(0, r), size, past), beyond(p - ivec2(0, r), size, past)));
    vec3 full = c.rgb / max(max(c.r, c.g), max(c.b, 0.001));
    c = mix(c, vec4(mix(vec3(1.0), full, 0.6), 1.0), edge);
    gl_FragDepth = laid(me);
    fragColor = c;
}
