// Собственная косметическая палитра. Освещение, туман, альфа и глубина остаются в стандартном проходе.
vec3 hitHsl(float hue, float saturation, float lightness) {
    vec3 channel = clamp(abs(mod(hue * 6.0 + vec3(0.,4.,2.),6.) - 3.) - 1.,0.,1.);
    return lightness + (channel - .5) * saturation * (1. - abs(2. * lightness - 1.));
}
vec4 hitSurface(vec4 raw, vec3 normal, vec3 pos, vec2 uv) {
    ivec4 c = ivec4(raw * 255.0 + .5);
    if (c.a != 254 || c.r < 128 || c.r >= 208) return raw;
    int data = (c.r << 16) | (c.g << 8) | c.b;
    int style = (data >> 20) & 7;
    float strength = float((data >> 17) & 7) / 7.;
    float a = float((data >> 12) & 31) / 32.;
    float b = float((data >> 7) & 31) / 32.;
    float u_time = float(data & 127) / 128.;
    float cycle = 6.2831853 * u_time;
    float wave = .5 + .5 * cos(cycle - uv.y * 5.5 - uv.x * 2.0);
    float rim = pow(1. - clamp(abs(dot(normal,normalize(pos + vec3(.00001)))),0.,1.),2.);
    float hue = style == 3 ? fract(u_time + uv.y * .42) : a + wave * (fract(b-a+.5)-.5);
    float amount = style == 1 ? rim : (style == 2 ? .5 + .45 * sin(cycle) : .45 + .55 * wave);
    vec3 dye = hitHsl(hue,.8,style == 0 ? .82 : .63);
    return vec4(mix(vec3(1.),dye,strength * amount),1.);
}
