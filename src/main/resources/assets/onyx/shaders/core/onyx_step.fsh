#version 120

varying vec4 vertexColor;
varying vec2 localPos;

#include "onyx_step_mask.glsl"

uniform vec2 uHalfExtents;
uniform float uPixel;

void main() {
    float distance = stepBandDistance(localPos, uHalfExtents);
    float feather = max(max(fwidth(distance), uPixel) * 0.5, 0.0001);
    float coverage = 1.0 - smoothstep(-feather, feather, distance);
    if (coverage <= 0.0) discard;
    gl_FragColor = vec4(vertexColor.rgb, vertexColor.a * coverage);
}
