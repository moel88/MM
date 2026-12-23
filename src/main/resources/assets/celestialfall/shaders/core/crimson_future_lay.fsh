#version 150

// (2.239.0) Lays what will be (crimson_future's picture) over the world as it is: in three flat shades of King Crimson's
// crimson, a fine bright line where it ends or one part of it stands before another. It is glass of that red: what is seen
// through it is seen in red, so that the faintest of it is red over grass too, never brown. What of the world is nearer
// hides it; where it is one with a body of the present it lies in it softly.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
// the world's own depth
uniform sampler2D Sampler2;
// and the world as it was drawn
uniform sampler2D Sampler3;
// the projection's third row (how far a depth is: y / (2d - 1 + x)), and how large a screen pixel is a block away
uniform vec3 Lens;

in vec2 at;

out vec4 fragColor;

float away(float d) { return Lens.y / (d * 2.0 - 1.0 + Lens.x); }

float beyond(ivec2 p, ivec2 size, float here) {
    if (any(lessThan(p, ivec2(0))) || any(greaterThanEqual(p, size))) return 0.0;
    float d = texelFetch(Sampler1, p, 0).r;
    return d >= 1.0 || away(d) > here ? 1.0 : 0.0;
}

void main() {
    ivec2 size = textureSize(Sampler0, 0), p = ivec2(gl_FragCoord.xy);
    vec4 c = texelFetch(Sampler0, p, 0);
    if (c.a < 0.5) discard;
    float me = away(texelFetch(Sampler1, p, 0).r), world = away(texelFetch(Sampler2, p, 0).r);
    float seen = smoothstep(-0.02, 0.07 + 0.002 * me, world - me);
    // (a mark is seen through what hides it, less)
    if (c.a < 0.9) seen = max(seen, 0.45);
    if (seen <= 0.0) discard;

    float l = clamp(c.r * 1.35, 0.0, 1.0);
    vec3 col = mix(vec3(0.27, 0.005, 0.085), vec3(0.80, 0.03, 0.19), smoothstep(0.29, 0.36, l));
    col = mix(col, vec3(1.0, 0.34, 0.47), smoothstep(0.62, 0.70, l));

    float past = me + 0.05 + 5.0 * me * Lens.z;
    int r = max(1, int(float(size.y) / 700.0 + 0.5));
    float edge = max(max(beyond(p + ivec2(r, 0), size, past), beyond(p - ivec2(r, 0), size, past)), max(beyond(p + ivec2(0, r), size, past), beyond(p - ivec2(0, r), size, past)));
    col = mix(col, vec3(1.0, 0.5, 0.58), 0.85 * edge);
    col = mix(col, vec3(1.0, 0.13, 0.26) * (0.75 + 0.5 * l), c.g);

    vec3 behind = texelFetch(Sampler3, p, 0).rgb;
    vec3 glass = mix(vec3(0.11, 0.0, 0.03), vec3(1.0, 0.24, 0.36), dot(behind, vec3(0.3, 0.5, 0.2)));
    float solid = mix(c.b, 1.0, max(0.75 * edge, 0.8 * c.g));
    fragColor = vec4(mix(mix(behind, glass, 0.9), col, solid), seen);
}
