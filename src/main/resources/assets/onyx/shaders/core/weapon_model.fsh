#version 120

uniform sampler2D blade;
uniform sampler2D mraMap;
uniform sampler2D normalMap;
uniform sampler2D maskMap;
uniform sampler2D patternMap;
uniform bool metallic;
uniform bool emissive;
uniform bool energy;
uniform float time;
uniform float worldLight;
uniform float alphaCutoff;
uniform float glint;

varying vec2 texCoord;
varying vec3 viewPosition;
varying vec3 viewNormal;
varying vec4 tint;

vec3 materialNormal(vec3 normal) {
    vec3 mapped = texture2D(normalMap, texCoord).rgb * 2.0 - 1.0;
    mapped.y = -mapped.y;
    vec3 dp1 = dFdx(viewPosition);
    vec3 dp2 = dFdy(viewPosition);
    vec2 uv1 = dFdx(texCoord);
    vec2 uv2 = dFdy(texCoord);
    vec3 tangent = cross(dp2, normal) * uv1.x + cross(normal, dp1) * uv2.x;
    vec3 bitangent = cross(dp2, normal) * uv1.y + cross(normal, dp1) * uv2.y;
    float scale = inversesqrt(max(max(dot(tangent, tangent), dot(bitangent, bitangent)), 0.000001));
    return normalize(mat3(tangent * scale, bitangent * scale, normal) * mapped);
}

void main() {
    vec4 base = texture2D(blade, texCoord) * tint;
    if (base.a <= alphaCutoff) discard;
    vec3 normal = normalize(viewNormal);
    vec3 sky = normalize(vec3(0.36, 0.76, 0.62));
    float diffuse = 0.54 + 0.46 * max(dot(normal, sky), 0.0);
    vec3 color = base.rgb * diffuse;
    if (metallic) {
        vec3 mra = texture2D(mraMap, texCoord).rgb;
        normal = materialNormal(normal);
        vec3 halfAngle = normalize(normalize(-viewPosition) + sky);
        float shine = pow(max(dot(normal, halfAngle), 0.0), mix(62.0, 5.0, mra.g));
        color = color * mix(0.42, 1.0, mra.b);
        color += mix(vec3(0.15), base.rgb, mra.r) * shine * (0.45 + 0.65 * mra.r);
    }
    color = emissive ? base.rgb : color * mix(0.38, 1.0, worldLight);
    if (energy) {
        vec4 mask = texture2D(maskMap, texCoord);
        vec3 pattern = texture2D(patternMap, texCoord * 1.8 + vec2(0.0, time * 0.32)).rgb;
        color += pattern * (mask.g + mask.b) * 0.7;
    }
    float band = pow(0.5 + 0.5 * sin((texCoord.x + texCoord.y) * 24.0 - time * 3.0), 6.0);
    color += vec3(0.34, 0.10, 0.62) * band * glint * 0.55;
    gl_FragColor = vec4(color, base.a);
}
