#version 120

uniform sampler2D Sampler0;
uniform vec2 uTexel;
uniform int uFilter;
varying vec2 uv;

vec3 pair(vec2 offset) {
    return texture2D(Sampler0, uv - offset).rgb + texture2D(Sampler0, uv + offset).rgb;
}

vec3 highlight(vec2 p) {
    vec3 c = texture2D(Sampler0, p).rgb;
    return c * smoothstep(0.38, 0.88, max(c.r, max(c.g, c.b)));
}

void main() {
    if (uFilter == 2) {
        gl_FragColor = texture2D(Sampler0, uv);
        return;
    }
    if (uFilter == 3) {
        vec2 d = uTexel * vec2(1.0, -1.0);
        vec3 light = highlight(uv - uTexel) + highlight(uv + uTexel)
                   + highlight(uv - d) + highlight(uv + d);
        gl_FragColor = vec4(light * 0.25, 1.0);
        return;
    }
    vec2 diagonal = uTexel * (uFilter == 0 ? 0.85 : 0.65);
    vec3 corners = pair(diagonal) + pair(vec2(diagonal.x, -diagonal.y));
    vec3 scene;
    if (uFilter == 0) {
        scene = (texture2D(Sampler0, uv).rgb * 4.0 + corners) * 0.125;
    } else {
        vec3 axes = pair(vec2(uTexel.x * 1.3, 0.0)) + pair(vec2(0.0, uTexel.y * 1.3));
        scene = (axes + corners * 2.0) / 12.0;
    }
    gl_FragColor = vec4(scene, 1.0);
}
