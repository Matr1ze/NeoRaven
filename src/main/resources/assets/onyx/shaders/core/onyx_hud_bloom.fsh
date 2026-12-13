#version 120

#include "onyx_step_mask.glsl"

varying vec4 vertexColor;
varying vec2 localPos;
uniform sampler2D Sampler0;
uniform sampler2D uBloomMap;
uniform vec2 uResolution;
uniform vec2 uHalfExtents;
uniform vec4 uCornerRadii;
uniform float uPixel;
uniform float uOpacity;
uniform float uBloom;
uniform float uShadow;

float panelDistance(vec2 p) {
    if (uBandDirection != 0.0) return stepBandDistance(p, uHalfExtents);
    vec2 radii = p.y < 0.0 ? uCornerRadii.xy : uCornerRadii.wz;
    float r = p.x < 0.0 ? radii.x : radii.y;
    vec2 q = abs(p) - uHalfExtents + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float falloff(float d, float sigma) {
    float t = max(0.0, d) / sigma;
    return exp(-0.5 * t * t);
}

void main() {
    float d = panelDistance(localPos);
    float aa = max(0.5 * fwidth(d), uPixel * 0.65);
    float inside = 1.0 - smoothstep(-aa, aa, d);
    vec2 uv = gl_FragCoord.xy / uResolution;
    vec3 scene = texture2D(Sampler0, uv).rgb;
    vec3 bright = uBloom > 0.0 ? texture2D(uBloomMap, uv).rgb * uBloom : vec3(0.0);

    // Preserve the color of the actual scene. No refraction, noise or milky glass overlay.
    vec3 surface = vertexColor.rgb;
    float light = smoothstep(0.42, 0.72, dot(surface, vec3(0.21, 0.72, 0.07)));
    float lift = clamp(0.5 - 0.5 * localPos.y / uHalfExtents.y, 0.0, 1.0);
    vec3 ink = vec3(0.005, 0.009, 0.019) + 0.035 * surface;
    vec3 darkPanel = ink + scene * (0.19 + 0.055 * lift) + bright * 0.14;
    vec3 palePanel = surface * 0.76 + scene * 0.21 + bright * 0.095;
    vec3 panel = mix(darkPanel, palePanel, light);

    // A narrow contact shadow and a wider, slightly lower penumbra give the card depth.
    float spread = min(5.2, max(2.0, uHalfExtents.y * 0.37));
    float lowered = panelDistance(localPos - vec2(0.0, 0.38 * spread));
    float contact = falloff(d, 0.30 * spread);
    float ambient = falloff(lowered, spread);
    float shadow = uShadow * (0.49 * contact + 0.48 * ambient);
    float halo = falloff(d, spread * 1.16);
    float glow = uBloom * 0.33 * halo;
    vec3 radiance = (scene * 0.16 * uBloom + bright * 0.46) * halo;
    // Compose the edge in premultiplied space, then use the HUD's straight-alpha blend.
    float outside = shadow + glow * (1.0 - shadow);
    float alpha = inside + (1.0 - inside) * outside;
    if (alpha <= 0.001) discard;
    vec3 rgb = inside * panel + (1.0 - inside) * radiance * (1.0 - shadow);
    gl_FragColor = vec4(rgb / alpha, alpha * vertexColor.a * uOpacity);
}
