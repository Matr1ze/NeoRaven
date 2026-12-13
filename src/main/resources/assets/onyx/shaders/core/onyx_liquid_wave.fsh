#version 120

varying vec4 vertexColor;
varying vec2 localPos;

#include "onyx_rain_optics.glsl"

uniform int uBackdrop;
uniform vec3 uSurface;
uniform vec3 uHighlight;
uniform vec2 uHalfExtents;
uniform float uRadius;
uniform float uFraction;
uniform float uPhase;
uniform float uDirection;

void main() {
    vec2 corner = abs(localPos) - uHalfExtents + uRadius;
    float distance = length(max(corner, 0.0)) + min(max(corner.x, corner.y), 0.0) - uRadius;
    float feather = max(fwidth(distance) * 0.7, 0.001);
    float mask = 1.0 - smoothstep(-feather, feather, distance);
    if (mask <= 0.0) discard;

    float v = clamp(0.5 + localPos.y / (2.0 * uHalfExtents.y), 0.0, 1.0);
    float wall = pow(abs(v - 0.5) * 2.0, 3.0);
    float amplitude = min(uHalfExtents.y / 16.0, 1.5);
    float ripple = amplitude * (1.55 * sin(v * 4.7 + uPhase)
                                + 0.55 * sin(v * 11.0 - 2.0 * uPhase) + 1.30 * wall);
    float liquidEdge = mix(-uHalfExtents.x - 2.0, uHalfExtents.x * 0.94, uFraction) + ripple;
    float crest = liquidEdge - localPos.x * uDirection;
    float live = smoothstep(0.0, 0.025, uFraction);
    float filled = smoothstep(-feather, feather, crest) * live;
    float focus = exp(-abs(crest) * 0.36) * live;

    vec2 gradient = vec2(dFdx(distance), dFdy(distance));
    vec2 normal = gradient / max(length(gradient), 0.0001);
    float bevel = 1.0 - smoothstep(0.0, 5.0, -distance);
    vec2 bend = -normal * bevel * bevel * 6.0;
    bend.x += uDirection * sign(crest) * focus * 5.5;
    vec3 glass = uSurface;
    if (uBackdrop == 2) {
        vec2 panePos = localPos / uHalfExtents;
        float edgeChill = clamp(0.76 + dot(panePos, panePos) * 0.26, 0.72, 1.15);
        glass = mix(rainGlassColor(bend, edgeChill, uSurface, 0.55), uSurface, 0.47);
    } else if (uBackdrop == 1) {
        vec2 uv = (gl_FragCoord.xy + bend) / uResolution;
        vec2 inset = 0.5 / uResolution;
        vec3 scene = texture2D(Sampler0, clamp(uv, inset, 1.0 - inset)).rgb;
        glass = mix(scene, uSurface, 0.80);
    }

    vec3 emptyInk = mix(glass, uSurface, focus * 0.20);
    vec3 fillInk = mix(glass, vertexColor.rgb, 0.74);
    vec3 color = mix(emptyInk, fillInk, filled);
    float line = exp(-abs(crest) / max(0.38, feather)) * live;
    color = mix(color, uHighlight, min(0.82, 0.68 * line + 0.18 * focus * (0.65 + wall)));
    float rim = (1.0 - smoothstep(0.0, 1.1, abs(distance + 0.45))) * (0.65 + 0.35 * normal.y);
    color = mix(color, uHighlight, rim * 0.21);

    float opacity = mix(0.89, 0.97, max(filled, line));
    gl_FragColor = vec4(color, opacity * mask * vertexColor.a);
}
