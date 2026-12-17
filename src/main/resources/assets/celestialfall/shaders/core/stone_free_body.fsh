#version 150

// Stone Free's thread body (2.202.0): the body as the game draws it, but for the holes a basic attack goes through. Each
// hole: where its middle is on the torso (x, y: blocks), how wide it is open (its radius) and its own uneven edge (a
// number: StoneBodyShapes.edge is the same edge, the thread round it is laid by). Only the torso and the jacket over it
// are cut (their part of the skin), so an arm or a leg in front of a hole is whole.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

uniform vec4 Hole0;
uniform vec4 Hole1;
uniform vec4 Hole2;
uniform vec4 Hole3;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;
in vec4 normal;
in vec2 bodyAt;

out vec4 fragColor;

bool holed(vec4 hole) {
    if (hole.z <= 0.0) {
        return false;
    }
    vec2 d = bodyAt - hole.xy;
    float far = dot(d, d);
    if (far < hole.z * hole.z * 0.7) {
        return true;
    }
    float turn = atan(d.y, d.x);
    float edge = hole.z * (1.0 + 0.07 * sin(2.0 * turn + hole.w) + 0.035 * sin(3.0 * turn + 1.7 * hole.w));
    return far < edge * edge;
}

vec4 fogged(vec4 inColor, float vertexDistance, float fogStart, float fogEnd, vec4 fogColor) {
    if (vertexDistance <= fogStart) {
        return inColor;
    }
    float fogValue = vertexDistance < fogEnd ? smoothstep(fogStart, fogEnd, vertexDistance) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

void main() {
    if (texCoord0.x > 0.25 && texCoord0.x < 0.625 && texCoord0.y > 0.25 && texCoord0.y < 0.75
        && (holed(Hole0) || holed(Hole1) || holed(Hole2) || holed(Hole3))) {
        discard;
    }
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }
    color *= vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    fragColor = fogged(color, vertexDistance, FogStart, FogEnd, FogColor);
}
