#version 120

// AugustusGui RainGlass, adapted to the 1.8.9 HUD rectangle and shared scene capture.
varying vec4 vertexColor;
varying vec2 localPos;

#include "onyx_rain_optics.glsl"
#include "onyx_step_mask.glsl"

uniform vec2 uHalfExtents;
uniform vec4 uCornerRadii;
uniform float uPixel;
uniform float uTint;

float roundedDistance() {
    vec2 radii = localPos.y < 0.0 ? uCornerRadii.xy : uCornerRadii.wz;
    float radius = localPos.x < 0.0 ? radii.x : radii.y;
    vec2 q = abs(localPos) - uHalfExtents + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    bool band = uBandDirection != 0.0;
    float distance = band ? stepBandDistance(localPos, uHalfExtents) : roundedDistance();
    float feather = .5 * max(fwidth(distance), uPixel * 1.5);
    float mask = 1.0 - smoothstep(-feather, feather, distance);
    if (mask <= 0.001) {
        discard;
    }

    vec2 panePos = localPos / uHalfExtents;
    // One screen-space rain field spans the entire stepped surface.
    float edgeChill = band ? 0.88 : clamp(0.76 + dot(panePos, panePos) * 0.26, 0.72, 1.15);
    vec3 color = rainGlassColor(vec2(0.0), edgeChill, vertexColor.rgb, uTint);
    gl_FragColor = vec4(color, mask * vertexColor.a);
}
