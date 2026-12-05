// Second effect, and the proof of the format: this file plus the json beside it is the
// whole effect. No Kotlin was touched to add it, and its two sliders appear on their own.
precision mediump float;

uniform sampler2D uTexture;
uniform float uStrength;
uniform float uRadius;
varying vec2 vUv;

void main() {
    vec3 c = texture2D(uTexture, vUv).rgb;

    // Distance from the middle, corrected so the falloff stays round on a wide frame.
    vec2 d = vUv - 0.5;
    float dist = length(d) / 0.7071;
    float edge = smoothstep(uRadius, 1.0, dist);
    c *= 1.0 - edge * uStrength;

    gl_FragColor = vec4(c, 1.0);
}
