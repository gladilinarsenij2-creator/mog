// Стабильное распределение звёзд на полусфере. Один слой, без выборок текстур и размытия.
vec2 hitStarCell(vec2 p) {
    vec3 n = fract(vec3(p.xyx) * vec3(.1031,.1030,.0973));
    n += dot(n,n.yzx + 33.33);
    return fract((n.xx+n.yz)*n.zy);
}
vec3 hitSkyColor(vec3 original,vec3 key,vec3 coord) {
    ivec3 rgb = ivec3(key * 255.0 + .5);
    bool dusk = all(equal(rgb,ivec3(11,16,38)));
    bool aurora = all(equal(rgb,ivec3(12,20,46)));
    if (!dusk && !aurora) return original;
    vec3 d = normalize(coord);
    float h = max(0.0,d.y);
    float fade = smoothstep(.055,.36,h);
    vec3 col = original + vec3(.036,.054,.083)*4.0*h*(1.0-h);
    vec2 uv = d.xz / (1.0+h);
    vec2 grid = uv * 64.;
    vec2 rng = hitStarCell(floor(grid));
    vec2 delta = fract(grid) - (.18+.64*rng);
    float r2 = dot(delta,delta);
    float star = max(0.,1.-r2*178.);
    star = (star*star + .12*max(0.,1.-r2*39.))*smoothstep(.88,.99,fract(rng.x*37.));
    col += vec3(.67,.81,1.)*star*fade*(aurora?.70:.47);
    if(aurora) {
        float s = uv.x * 6. + uv.y * 3.;
        float band = abs(h - .36 - .10*sin(s) - .042*sin(2.4*s));
        float wisp = 1. - smoothstep(.0,.13,band);
        vec3 light = mix(vec3(.26,.64,.65),vec3(.40,.32,.78),smoothstep(-.4,.4,uv.x));
        col += light*(.14*wisp*wisp)*(.84+.16*sin(47.*s))*fade;
    }
    return col;
}
