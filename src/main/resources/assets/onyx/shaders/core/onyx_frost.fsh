#version 120

// LiquidGlassShader v2 Tinted, Copyright (c) 2026 Jack (Jacquesqwq), MIT.
// Source: https://github.com/Jacquesqwq/LiquidGlassShader/blob/4bf62de7c89c285d997cd457daac8ee50837a738/liquidGlassV2Tinted.frag
// License: META-INF/licenses/LiquidGlassShader.txt

varying vec4 vertexColor;
varying vec2 localPos;

#include "onyx_step_mask.glsl"

uniform sampler2D Sampler0;
uniform vec2 uHalfExtents;
uniform vec4 uCornerRadii;
uniform float uPixel;
uniform vec2 uResolution;
uniform float uTint;
uniform int uLiquidGlass;
uniform float uBackdropOffset;
uniform vec2 uJoinedEdges;
uniform float uDispersionHalo;
uniform vec2 uDispersionGradient;
uniform float uDispersionStrength;
uniform vec3 uDispersionFirst;
uniform vec3 uDispersionSecond;
uniform float uDispersionSurfaceMix;
uniform int uDispersionClock;
uniform float uSteppedSide;
uniform vec4 uNeighborWidths;

const vec3 LUMA = vec3(0.299, 0.587, 0.114);
const float M_E = 2.718281828459045;

float roundedBoxDistance(vec2 p, vec2 halfSize, vec4 radii) {
    float top = p.x > 0.0 ? radii.y : radii.x;
    float bottom = p.x > 0.0 ? radii.z : radii.w;
    float radius = p.y > 0.0 ? bottom : top;

    vec2 q = abs(p) - halfSize + radius;

    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

float sideDistanceSquared(vec2 p, float width, float centerY, float halfHeight) {
    if (width <= 0.0) return 1.0e10;
    vec2 delta = vec2(p.x - width, max(abs(p.y - centerY) - halfHeight, 0.0));
    return dot(delta, delta);
}

float ledgeDistanceSquared(vec2 p, float a, float b, float y) {
    if (a == b) return 1.0e10;
    vec2 delta = p - vec2(clamp(p.x, min(a, b), max(a, b)), y);
    return dot(delta, delta);
}

// Measure against the outside of the stepped stack. A join contributes a horizontal
// segment only where one row protrudes, so shared edges never show a blur seam.
float steppedDistance() {
    float halfHeight = uHalfExtents.y;
    float height = 2.0 * halfHeight;
    float width = 2.0 * uHalfExtents.x;
    vec2 p = vec2(uHalfExtents.x + uSteppedSide * localPos.x, localPos.y);
    vec4 neighbors = uNeighborWidths;
    // The shader may evaluate derivatives just over a strip's edge.
    float containingWidth = p.y < -halfHeight ? neighbors.y : (p.y > halfHeight ? neighbors.z : width);
    bool inside = containingWidth > 0.0 && p.x >= 0.0 && p.x <= containingWidth;
    float distanceSquared;
    if (neighbors.z <= 0.0) {
        // Keep the last row's rounded bottom, extending the rounded box upward
        // so that its top cannot introduce an internal edge.
        vec2 extension = vec2(0.0, halfHeight);
        float rounded = roundedBoxDistance(localPos + extension, uHalfExtents + extension, uCornerRadii);
        inside = inside && (p.y < -halfHeight || rounded <= 0.0);
        distanceSquared = rounded * rounded;
    } else {
        vec2 outerSide = vec2(p.x, max(abs(p.y) - halfHeight, 0.0));
        distanceSquared = dot(outerSide, outerSide);
        distanceSquared = min(distanceSquared, sideDistanceSquared(p, width, 0.0, halfHeight));
        distanceSquared = min(distanceSquared, ledgeDistanceSquared(p, width, neighbors.z, halfHeight));
    }
    distanceSquared = min(distanceSquared, sideDistanceSquared(p, neighbors.x, -2.0 * height, halfHeight));
    distanceSquared = min(distanceSquared, sideDistanceSquared(p, neighbors.y, -height, halfHeight));
    distanceSquared = min(distanceSquared, sideDistanceSquared(p, neighbors.z, height, halfHeight));
    distanceSquared = min(distanceSquared, sideDistanceSquared(p, neighbors.w, 2.0 * height, halfHeight));
    distanceSquared = min(distanceSquared, ledgeDistanceSquared(p, neighbors.x, neighbors.y, -1.5 * height));
    distanceSquared = min(distanceSquared, ledgeDistanceSquared(p, neighbors.y, width, -halfHeight));
    distanceSquared = min(distanceSquared, ledgeDistanceSquared(p, neighbors.z, neighbors.w, 1.5 * height));
    return sqrt(distanceSquared) * (inside ? -1.0 : 1.0);
}

vec4 dispersionColor(float distance, vec2 backdropPosition) {
    vec2 gradient = vec2(dFdx(distance), dFdy(distance));
    float unitsPerPixel = max(length(gradient), 0.0001);
    vec2 normal = gradient / unitsPerPixel;

    float progress = clamp(uDispersionGradient.x + localPos.y * uDispersionGradient.y, 0.0, 1.0);
    vec3 tint = mix(uDispersionFirst, uDispersionSecond, progress);
    float spread = sqrt(uDispersionStrength);
    float halo = 1.0 - smoothstep(0.0, uDispersionHalo, max(distance, 0.0));
    float haloAlpha = min(0.36 * spread, 0.62) * halo * halo;

    // Cross-fade the refracted scene into the colored halo across several UI units.
    float feather = 2.6 * spread;
    float surfaceWeight = 1.0 - smoothstep(-feather, feather * 0.75, distance);
    if (surfaceWeight <= 0.0) {
        if (haloAlpha <= 0.0) discard;
        return vec4(tint, haloAlpha * vertexColor.a);
    }

    float rim = 1.0 - smoothstep(0.0, 7.0 * spread, abs(distance));
    vec2 bend = normal * rim * min(9.0, 3.0 / max(unitsPerPixel, 0.3));
    vec2 uv = (backdropPosition - bend) / uResolution;
    vec2 split = bend * (0.72 * uDispersionStrength) / uResolution;
    vec2 minUv = 0.5 / uResolution;
    vec2 maxUv = 1.0 - minUv;
    vec3 scene = vec3(texture2D(Sampler0, clamp(uv + split, minUv, maxUv)).r,
                      texture2D(Sampler0, clamp(uv, minUv, maxUv)).g,
                      texture2D(Sampler0, clamp(uv - split, minUv, maxUv)).b);
    vec3 surface = mix(scene, mix(tint, vertexColor.rgb, uDispersionSurfaceMix), uTint);
    float highlight = 1.0 - smoothstep(0.0, feather, abs(distance));
    surface = mix(surface, mix(tint, vec3(1.0), 0.55), 0.16 * highlight);
    float alpha = mix(haloAlpha, 1.0, surfaceWeight);
    return vec4(mix(tint, surface, surfaceWeight / alpha), alpha * vertexColor.a);
}

// Matches the analog dial's harmonic outline in m3_clock_face.fsh.
float clockDistance(vec2 p) {
    float t = dot(p, p) > 0.000001 ? atan(p.x, -p.y) : 0.0;
    float radius = 257.7628
        + 2.4321*cos(t) + 1.6149*sin(t)
        - 0.0654*cos(2.0*t) - 0.0012*sin(2.0*t)
        - 0.0417*cos(6.0*t) + 0.0290*sin(6.0*t)
        - 0.4806*cos(11.0*t) + 0.2322*sin(11.0*t)
        + 7.8021*cos(12.0*t) + 0.8019*sin(12.0*t)
        + 0.4474*cos(13.0*t) + 0.3325*sin(13.0*t)
        - 0.0703*cos(16.0*t) - 0.0003*sin(16.0*t)
        + 0.4594*cos(24.0*t) + 0.1249*sin(24.0*t);
    return length(p) - radius * uHalfExtents.x / 300.0;
}

void main() {
    bool band = uBandDirection != 0.0;
    float maskDistance = band ? stepBandDistance(localPos, uHalfExtents)
                              : roundedBoxDistance(localPos, uHalfExtents, uCornerRadii);
    vec2 backdropPosition = gl_FragCoord.xy + vec2(0.0, uBackdropOffset);
    if (uDispersionHalo > 0.0) {
        float distance = uSteppedSide == 0.0 ? maskDistance : steppedDistance();
        if (uDispersionClock != 0) distance = clockDistance(localPos);
        gl_FragColor = dispersionColor(distance, backdropPosition);
        return;
    }

    float feather = max(max(fwidth(maskDistance), uPixel * 1.5), 0.0001) * 0.5;
    float mask = 1.0 - smoothstep(-feather, feather, maskDistance);

    if (uLiquidGlass == 0) {
        if (mask <= 0.0) discard;
        vec3 backdrop = texture2D(Sampler0, backdropPosition / uResolution).rgb;
        vec3 tint = mix(backdrop, vertexColor.rgb, uTint * vertexColor.a);
        gl_FragColor = vec4(tint, mask * vertexColor.a);
        return;
    }

    // Continue the optical surface across joined ArrayList rows. The existing mask still
    // owns silhouette and coverage. The rim must not bend toward an internal join.
    float halfHeight = uHalfExtents.y - (uJoinedEdges.x + uJoinedEdges.y) * uPixel;
    float rimWidth = clamp(min(uHalfExtents.x, halfHeight) * 0.65, 0.001, 9.0);
    vec2 opticalCenter = vec2(0.0, (uJoinedEdges.x - uJoinedEdges.y) * rimWidth * 0.5);
    vec2 opticalSize = uHalfExtents + vec2(0.0, (uJoinedEdges.x + uJoinedEdges.y) * rimWidth * 0.5);
    float opticalDistance = band ? maskDistance
                                 : roundedBoxDistance(localPos + opticalCenter, opticalSize, uCornerRadii);
    vec2 gradient = vec2(dFdx(opticalDistance), dFdy(opticalDistance));
    float unitsPerPixel = max(length(gradient), 0.0001);
    vec2 normal = gradient / unitsPerPixel;

    if (mask <= 0.0) discard;

    float depth = clamp(-opticalDistance / rimWidth, 0.0, 1.0);
    float fresnel = pow(1.0 - depth, 3.0);
    float refraction = pow(1.0 - 2.3 * pow(5.2 * M_E, -6.9 * depth - 0.7), 0.75);
    // Use the boundary normal instead of the vector from the panel's centre. Long pills
    // and docked panels then bend the scene a few pixels instead of dragging it sideways.
    float lensPixels = min(36.0, 4.2 * rimWidth / unitsPerPixel);
    vec2 bend = -normal * (1.0 - refraction) * lensPixels;
    vec2 uv = (backdropPosition + bend) / uResolution;
    vec2 chroma = normal * fresnel * 1.5 / uResolution;
    vec3 scene = vec3(texture2D(Sampler0, uv + chroma).r,
                      texture2D(Sampler0, uv).g,
                      texture2D(Sampler0, uv - chroma).b);

    float micro = sin(gl_FragCoord.x * 0.015 + gl_FragCoord.y * 0.008)
                * sin(gl_FragCoord.y * 0.012 - gl_FragCoord.x * 0.006);
    float luma = dot(scene, LUMA);
    scene += vec3((micro - 0.5) * 0.03 * 0.22);
    scene = mix(vec3(luma), scene, mix(0.55, 0.85, luma));
    vec3 color = mix(scene, vertexColor.rgb, uTint * (1.0 - luma * 0.3));
    float directional = pow(0.5 + 0.5 * dot(normal, vec2(-0.5, 0.8660254)), 2.0);
    color += vec3(0.92, 0.96, 1.0) * fresnel * mix(0.035, 0.33, directional) * (1.0 - luma * 0.55);

    // UI uses straight-alpha blending, with fade carried by the existing alpha stack.
    gl_FragColor = vec4(color, mask * vertexColor.a);
}
