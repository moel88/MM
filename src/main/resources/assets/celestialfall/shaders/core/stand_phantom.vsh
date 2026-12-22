#version 150

// A red phantom of a stand's body (2.232.0, client/stand/StandPhantoms): the body as it stands in a moment that is not now,
// drawn into a picture of its own. What each point of it is comes with it: the phantom's colour and how much of it there
// is (Color), where on the body it is at rest (UV1 and UV2.x: 128 to a unit, just inside the block it belongs to), and
// whether it shines (UV2.y: its eyes).

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 skin;
out vec4 tone;
out vec3 rest;
out float shines;
out float far;

void main() {
    vec4 p = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * p;
    skin = UV0;
    tone = Color;
    rest = vec3(UV1, UV2.x) / 128.0;
    shines = float(UV2.y);
    far = length(p.xyz);
}
