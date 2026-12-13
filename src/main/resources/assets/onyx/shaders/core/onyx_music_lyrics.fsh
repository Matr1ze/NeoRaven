#version 120

uniform sampler2D uAtlas;
varying vec2 uv;
varying vec4 atlasBounds;
varying vec4 effects;
varying vec4 ink;

float coverage(vec2 point, float bias) {
    vec2 inside = step(atlasBounds.xy, point) * step(point, atlasBounds.zw);
    return texture2D(uAtlas, clamp(point, atlasBounds.xy, atlasBounds.zw), bias).a * inside.x * inside.y;
}

float weight(int tap) {
    int distance = tap < 0 ? -tap : tap;
    return distance == 0 ? 6.0 : distance == 1 ? 4.0 : 1.0;
}

void main() {
    vec2 sigma = effects.yz;
    float footprint = max(length(dFdx(uv)), length(dFdy(uv)));
    float sharp = coverage(uv, 0.0);
    float soft = sharp;
    if (sigma.x > 0.0000001) {
        // Let the atlas mipmap integrate each tap's footprint so narrow strokes stay smooth.
        float bias = max(0.0, log2(max(1.0, 0.76 * max(sigma.x, sigma.y) / max(footprint, 0.0000001))));
        soft = 0.0;
        for (int y = -2; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                soft += coverage(uv + vec2(float(x), float(y)) * sigma, bias) * weight(x) * weight(y);
            }
        }
        soft /= 256.0;
    }

    float light = smoothstep(0.0, 1.0, effects.x);
    float glowing = step(0.005, effects.w);
    float body = mix(soft, sharp, glowing) * mix(0.49, 1.0, light);
    float halo = soft * effects.w * light * (1.0 - body);
    vec3 color = mix(ink.rgb, vec3(0.88, 0.78, 1.0), halo / max(body + halo, 0.0001));
    gl_FragColor = vec4(color, ink.a * (body + halo));
}
