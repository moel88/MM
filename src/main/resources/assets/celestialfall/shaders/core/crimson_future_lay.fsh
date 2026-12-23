#version 150

// (2.239.0) Lays what will be (crimson_future's picture) over the world as it is: in three flat shades of King Crimson's
// crimson, a fine bright line where it ends or one part of it stands before another. It is glass of that red: what is seen
// through it is seen in red, so that the faintest of it is red over grass too, never brown. What of the world is nearer
// hides it; where it is one with a body of the present it lies in it softly; and over the body of the one who sees it, and
// wherever it comes between them and the camera, it is clearer still. The marks (the way of a blow, where it lands) are the brightest of it, each with a dark line about it, and
// are seen through what hides them; what fills a square on the ground is glass, and lies on the ground.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
// the world's own depth
uniform sampler2D Sampler2;
// and the world as it was drawn
uniform sampler2D Sampler3;
// the projection's third row (how far a depth is: y / (2d - 1 + x)), and how large a screen pixel is a block away
uniform vec3 Lens;
// from a point of the screen back to where it is in the world, about the camera
uniform mat4 Back;
// the feet of whoever sees it, about the camera, and how tall they are (0: they are not seen)
uniform vec4 Own;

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
    bool mark = c.a < 0.9, pane = mark && c.b < 0.9;
    float d = texelFetch(Sampler2, p, 0).r, me = away(texelFetch(Sampler1, p, 0).r), world = away(d);
    float seen = smoothstep(-0.02, 0.07 + 0.002 * me, world - me);
    if (mark && !pane) seen = max(seen, 0.6);
    // (a pane lies a hair over the ground: that near it would be half there, and brown over grass)
    if (pane) seen = smoothstep(-0.03, 0.0, world - me);
    if (seen <= 0.0) discard;

    float past = me + (mark ? 0.03 : 0.05) + 5.0 * me * Lens.z;
    int r = max(1, int(float(size.y) / 700.0 + 0.5));
    float edge = max(max(beyond(p + ivec2(r, 0), size, past), beyond(p - ivec2(r, 0), size, past)), max(beyond(p + ivec2(0, r), size, past), beyond(p - ivec2(0, r), size, past)));
    vec3 behind = texelFetch(Sampler3, p, 0).rgb;
    vec3 glass = mix(vec3(0.11, 0.0, 0.03), vec3(1.0, 0.24, 0.36), dot(behind, vec3(0.3, 0.5, 0.2)));
    if (pane) {
        // (the ground keeps its grain, not its colour)
        vec3 red = dot(behind, vec3(0.3, 0.55, 0.15)) * vec3(1.0, 0.16, 0.42) + vec3(0.30, 0.0, 0.09) + vec3(0.25, 0.22, 0.25) * c.g;
        fragColor = vec4(mix(behind, red, c.b), seen);
        return;
    }
    if (mark) {
        float l = clamp(c.r * 1.2, 0.0, 1.0);
        vec3 col = mix(vec3(0.86, 0.05, 0.20), vec3(1.0, 0.36, 0.47), smoothstep(0.34, 0.42, l));
        col = mix(col, vec3(1.0, 0.80, 0.83), max(smoothstep(0.76, 0.86, l), c.g));
        fragColor = vec4(mix(col, vec3(0.22, 0.0, 0.05), edge * (1.0 - 0.7 * c.g)), seen);
        return;
    }

    float l = clamp(c.r * 1.35, 0.0, 1.0);
    vec3 col = mix(vec3(0.27, 0.005, 0.085), vec3(0.80, 0.03, 0.19), smoothstep(0.29, 0.36, l));
    col = mix(col, vec3(1.0, 0.34, 0.47), smoothstep(0.62, 0.70, l));
    col = mix(col, vec3(1.0, 0.5, 0.58), 0.85 * edge);
    col = mix(col, vec3(1.0, 0.13, 0.26) * (0.75 + 0.5 * l), c.g);

    float solid = c.b, line = 0.75;
    if (Own.w > 0.0) {
        vec4 q = Back * vec4(vec2(at) * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);
        vec3 o = q.xyz / q.w - Own.xyz;
        // (how much nearer to the camera it is than they are)
        vec4 near = Back * vec4(0.0, 0.0, -1.0, 1.0), far = Back * vec4(0.0, 0.0, 1.0, 1.0);
        float before = smoothstep(0.35, 1.3, dot(Own.xyz + vec3(0.0, 0.5 * Own.w, 0.0), normalize(far.xyz / far.w - near.xyz / near.w)) - me);
        if (o.y > 0.04 && o.y < Own.w + 0.35 && dot(o.xz, o.xz) < 0.5) before = 1.0;
        solid *= mix(1.0, 0.38, before);
        line = mix(line, 0.5, before);
    }
    solid = mix(solid, 1.0, max(line * edge, 0.8 * c.g));
    fragColor = vec4(mix(mix(behind, glass, 0.9), col, solid), seen);
}
