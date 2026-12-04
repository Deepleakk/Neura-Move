// One pass over the frame. The uniform names come from the manifest: a param
// with key "brightness" is bound to uBrightness, so adding a control means
// editing the json, not this file.
precision mediump float;

uniform sampler2D uTexture;
uniform float uBrightness;
uniform float uContrast;
uniform float uSaturation;
varying vec2 vUv;

void main() {
    vec3 c = texture2D(uTexture, vUv).rgb;

    c += uBrightness;
    c = (c - 0.5) * uContrast + 0.5;

    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(luma), c, uSaturation);

    gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
