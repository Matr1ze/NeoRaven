#version 120
varying vec2 texCoord;
uniform sampler2D source;
uniform sampler2D mask;
uniform vec2 delta;
uniform vec3 tint;
uniform float exposure;
uniform int cut;

float pairAt(vec2 v) {
    return texture2D(source, texCoord + v).a + texture2D(source, texCoord - v).a;
}

void main() {
    float diagonal = pairAt(delta) + pairAt(vec2(delta.x, -delta.y));
    float axial = pairAt(vec2(2.0 * delta.x, 0.0)) + pairAt(vec2(0.0, 2.0 * delta.y));
    float a = (2.0 * diagonal + axial) * exposure / 12.0;
    if (cut != 0 && texture2D(mask, texCoord).a > 0.0) a = 0.0;
    gl_FragColor = vec4(tint, min(1.0, a));
}
