#version 150

// (2.236.0) A piece of the world: its own colours in the world's light, gone dark and violet as the squares left standing
// are (crimson_void). As it breaks loose the edges it broke along glow his crimson, its own picture still plain between them.

uniform sampler2D Sampler0;

in vec2 skin;
in vec4 tint;
in vec3 lit;
in float heat;
in vec2 side;

out vec4 fragColor;

void main() {
    vec4 own = texture(Sampler0, skin);
    if (own.a < 0.1) discard;
    vec3 c = own.rgb * tint.rgb;
    float lum = dot(c, vec3(0.3, 0.5, 0.2));
    vec3 dusk = lum * vec3(0.155, 0.115, 0.31) + c * vec3(0.05, 0.03, 0.06) + vec3(0.010, 0.007, 0.023);
    c = mix(dusk, c * lit, tint.a);
    float hot = clamp(heat, 0.0, 1.0), m = max(abs(side.x), abs(side.y)), px = fwidth(m);
    // the edge itself, thin, hottest along the very break, and its light falling off over the side
    float edge = smoothstep(0.925 - px, 0.925 + px, m), core = smoothstep(0.965 - px, 0.965 + px, m), light = pow(m, 7.0);
    c = mix(c, c * 0.7 + vec3(0.7, 0.03, 0.12) * (0.3 + lum), hot * (0.1 + 0.72 * light));
    c = mix(c, mix(vec3(0.93, 0.06, 0.19), vec3(1.0, 0.36, 0.42), core * hot), edge * smoothstep(0.0, 0.5, hot));
    fragColor = vec4(c, 1.0);
}
