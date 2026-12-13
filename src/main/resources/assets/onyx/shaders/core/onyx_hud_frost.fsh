#version 120

varying vec4 vertexColor;
varying vec2 localPos;

#include "onyx_step_mask.glsl"

uniform sampler2D Sampler0;
uniform vec2 uHalfExtents;
uniform vec4 uCornerRadii;
uniform float uPixel;
uniform vec2 uResolution;
uniform float uTint;
uniform float uOpacity;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float roundedDistance() {
    vec2 radii = localPos.y < 0.0 ? uCornerRadii.xy : uCornerRadii.wz;
    float radius = localPos.x < 0.0 ? radii.x : radii.y;
    vec2 q = abs(localPos) - uHalfExtents + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    float distance = uBandDirection == 0.0 ? roundedDistance()
                                          : stepBandDistance(localPos, uHalfExtents);
    float feather = 0.5 * max(fwidth(distance), uPixel * 1.5);
    float mask = 1.0 - smoothstep(-feather, feather, distance);
    if (mask <= 0.0) discard;

    vec3 scene = texture2D(Sampler0, gl_FragCoord.xy / uResolution).rgb;
    float sceneLuma = dot(scene, LUMA);
    float tintLuma = dot(vertexColor.rgb, LUMA);
    float darkSurface = 1.0 - smoothstep(0.35, 0.65, tintLuma);
    // Sky behind a dark HUD and shadows behind a light HUD need more tint for legible text.
    float contrast = smoothstep(0.33, 0.93, mix(1.0 - sceneLuma, sceneLuma, darkSurface));
    float tint = uTint * mix(0.62, 1.0, contrast);
    vec3 frosted = mix(scene, vec3(sceneLuma), 0.12 * uTint);
    vec3 color = mix(frosted, vertexColor.rgb, tint);

    // Straight alpha lets a little of the live scene show through the blurred sample.
    float opacity = mix(0.88, 0.97, contrast * uTint);
    gl_FragColor = vec4(color, mask * vertexColor.a * opacity * uOpacity);
}
