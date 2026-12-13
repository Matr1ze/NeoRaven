#version 120

uniform sampler2D Sampler0;
uniform vec2 uCrop;
uniform vec2 uCenter;
uniform float uOpacity;
uniform float uSaturation;
varying vec2 uv;

void main() {
    vec3 art = texture2D(Sampler0, (uv - 0.5) * uCrop + uCenter).rgb;
    float luminance = dot(art, vec3(0.2126, 0.7152, 0.0722));
    vec3 color = mix(vec3(luminance), art, uSaturation);
    float pool = 1.0 - smoothstep(0.03, 0.89, length((uv - vec2(0.28, 0.33)) * vec2(0.92, 1.02)));
    float bottom = smoothstep(0.56, 1.00, uv.y);
    float readingArea = smoothstep(0.38, 0.85, uv.x);
    float exposure = (0.145 + pool * 0.33) * (1.0 - 0.27 * bottom) * (1.0 - 0.22 * readingArea);
    float dither = (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    gl_FragColor = vec4(vec3(0.028, 0.026, 0.037) + color * exposure + dither, uOpacity);
}
