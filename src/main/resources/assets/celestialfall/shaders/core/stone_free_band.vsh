#version 150

// Stone Free's H, the Möbius strip (2.210.0): its band, a flat tube of thread laid round each figure eight on its user's
// body (StoneMobiusFeature lays it out each frame). What each point of it is comes with it: how far along the band it is
// and how far round it (UV0), what it is (UV1: 0 the band, 1 the thread lining a hole through the body, 2 the band's dark
// outline: its far side pushed out a little), how many threads lie round it and how many turns its binding threads make
// once round, and the light in it there (Color: red; its alpha how much of it shows).

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform int FogShape;

out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec2 band;
out vec3 viewNormal;
out vec3 viewPos;
flat out ivec2 kind;

float fog_far(mat4 modelViewMat, vec3 pos, int shape) {
    if (shape == 0) {
        return length((modelViewMat * vec4(pos, 1.0)).xyz);
    } else {
        float distXZ = length((modelViewMat * vec4(pos.x, 0.0, pos.z, 1.0)).xyz);
        float distY = length((modelViewMat * vec4(0.0, pos.y, 0.0, 1.0)).xyz);
        return max(distXZ, distY);
    }
}

void main() {
    vec3 n = normalize(mat3(ModelViewMat) * Normal);
    vec4 p = ModelViewMat * vec4(Position, 1.0);
    if (UV1.x == 2) {
        // the outline: as wide on the screen near as far (about two pixels of a 540 high screen close by, under one far off;
        // StoneMobiusFeature.outline has the same, for the aura's mask of the body)
        float far = length(p.xyz);
        float wide = mix(0.0075, 0.0026, smoothstep(1.5, 5.5, far));
        p.xyz += n * (wide * far / ProjMat[1][1]);
    }
    gl_Position = ProjMat * p;

    vertexDistance = fog_far(ModelViewMat, IViewRotMat * Position, FogShape);
    vertexColor = Color;
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
    band = UV0;
    viewNormal = n;
    viewPos = p.xyz;
    kind = UV1;
}
