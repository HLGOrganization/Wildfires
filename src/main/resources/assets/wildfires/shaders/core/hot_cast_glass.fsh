#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec4 MoltenGlassUv;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

vec3 softLight(vec3 base, vec3 blend) {
    vec3 curve = mix(((16.0 * base - 12.0) * base + 4.0) * base, sqrt(base), step(vec3(0.25), base));
    vec3 lower = base - (1.0 - 2.0 * blend) * base * (1.0 - base);
    vec3 upper = base + (2.0 * blend - 1.0) * (curve - base);
    return mix(lower, upper, step(vec3(0.5), blend));
}

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }
    vec3 heatColor = vec3(232.0, 57.0, 10.0) / 255.0;
    if (all(greaterThan(MoltenGlassUv.zw, MoltenGlassUv.xy))) {
        // Reuse the animated atlas sprite. The tile follows the item's UVs rather than the screen.
        vec2 atlasSize = vec2(textureSize(Sampler0, 0));
        vec2 halfTexel = 0.5 / atlasSize;
        vec2 tile = fract(texCoord0 * atlasSize / 16.0);
        vec2 fluidUv = mix(MoltenGlassUv.xy + halfTexel, MoltenGlassUv.zw - halfTexel, tile);
        vec4 molten = texture(Sampler0, fluidUv);
        heatColor = mix(heatColor, molten.rgb, 0.5 * molten.a);
    }
    color.rgb = mix(color.rgb, softLight(color.rgb, heatColor), vertexColor.a);
    color *= vec4(vertexColor.rgb, 1.0) * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
