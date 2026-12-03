uniform vec4 u_cloud;
uniform vec4 u_shape;
uniform vec4 u_tone;
float permute(float x)
{
	return mod((34.0 * x + 1.0) * x, 289.0);
}
float hash(float x, float y, float k)
{
	return permute(permute(permute(mod(x, 289.0)) + mod(y, 289.0)) + k) / 289.0;
}
float noise(vec2 p, float period, float k)
{
	vec2 i = floor(p);
	vec2 f = p - i;
	f = f * f * (3.0 - 2.0 * f);
	float x0 = mod(i.x, period);
	float x1 = mod(i.x + 1.0, period);
	return mix(mix(hash(x0, i.y, k), hash(x1, i.y, k), f.x), mix(hash(x0, i.y + 1.0, k), hash(x1, i.y + 1.0, k), f.x), f.y);
}
// Soft lumps, 0 to 1: four octaves, k cells a slot, each finer one churning on the clock.
float lumps(vec2 p, float t)
{
	float n = u_cloud.y;
	float v = 0.5 * noise(1.0 * p + t * vec2(0.5, 0.2), 1.0 * n, u_cloud.w);
	v += 0.25 * noise(2.0 * p + t * vec2(-0.8, 0.5), 2.0 * n, u_cloud.w + 1.0);
	v += 0.125 * noise(4.0 * p + t * vec2(1.2, -0.7), 4.0 * n, u_cloud.w + 2.0);
	v += 0.0625 * noise(8.0 * p + t * vec2(-1.5, -1.1), 8.0 * n, u_cloud.w + 3.0);
	return v / 0.9375;
}
// How deep an edge is, in slots: the softness and the fray are in it, so a large cloud's edge is as crisp as a small one's.
const float EDGE = 0.5;
// The heaps alone, in EDGE: over 0 inside one. Each slot may hold one: its own width, height and base, seven
// round puffs on a soft flat base, the middle ones the largest; the clouds melt into one another (a soft max).
float heaps(vec2 p, out float up)
{
	float room = u_size.y * u_cloud.y / u_size.x;
	float rise = u_shape.x * room;
	float spread = u_shape.y * room;
	float i0 = floor(p.x);
	float sum = 0.0;
	float foot = 0.0;
	float high = 0.0;
	for (int o = -2; o <= 2; o++)
	{
		float i = i0 + float(o);
		float hi = mod(i, u_cloud.y);
		if (hash(hi, 1.0, u_cloud.w) > u_cloud.x)
			continue;
		float s = hash(hi, 2.0, u_cloud.w);
		float half_ = 0.35 + 0.55 * s * s;
		float cx = i + 0.5 + 0.4 * (hash(hi, 3.0, u_cloud.w) - 0.5);
		// Inside the layer's quad, which cuts what passes it: the base a fifth of the layer over its foot, the crown under
		// its top. One too tall for it is made smaller, not lower: it keeps its shape.
		float base = max(rise + spread * (hash(hi, 4.0, u_cloud.w) - 0.5), 0.2 * room);
		float tall = half_ * u_shape.w * (0.5 + 0.8 * hash(hi, 5.0, u_cloud.w));
		float fit = min(1.0, 0.85 * (room - base) / tall);
		half_ *= fit;
		tall *= fit;
		// Every puff within two slots of its own: the five slots round the pixel hold every cloud that reaches it. The
		// puffs melt into one another (a soft max): no pinched waist between two, no ball on a string.
		float best = -2.0;
		for (int j = 0; j < 7; j++)
		{
			float h = hash(hi, 6.0 + float(j), u_cloud.w);
			float along = -0.78 + 0.26 * float(j) + 0.14 * (h - 0.5);
			// Largest in the middle, as a heap stands; each its own height.
			float r = min(tall, 1.1 * half_) * (0.18 + 0.26 * (1.0 - along * along) + 0.1 * fract(7.0 * h));
			vec2 c = vec2(cx + half_ * along, base + tall * (0.75 - 0.6 * along * along + 0.12 * (fract(13.0 * h) - 0.5)) - r);
			float d = (r - length(p - c)) / EDGE;
			float k = clamp(0.5 + 0.5 * (d - best) / 0.08, 0.0, 1.0);
			best = mix(best, d, k) + 0.08 * k * (1.0 - k);
		}
		// Its own flat base (main softens it): two clouds at two heights overlap, one under the other.
		best = min(best, (p.y - base) / (1.2 * EDGE));
		float w = exp(6.0 * clamp(best, -3.0, 2.0));
		sum += w;
		foot += w * base;
		high += w * tall;
	}
	if (sum < 1e-6)
		return -9.0;
	foot /= sum;
	high /= sum;
	up = clamp((p.y - foot) / high, 0.0, 1.0);
	return log(sum) / 6.0;
}
float density(vec2 p, float t, out float up)
{
	float d = heaps(p, up);
	float n = lumps(p, t);
	// Heaped toward the crown, calm toward the base.
	return d + u_tone.w * (0.35 + 0.9 * up) * (n - 0.5);
}
void main()
{
	vec2 l = local();
	float slot = u_size.x / u_cloud.y;
	vec2 p = l / slot;
	float t = u_shape.z;
	float up = 0.0;
	float d = density(p, t, up);
	float soft = max(u_cloud.z, 0.004);
	// Softer toward the base, three times the crown's at its foot: never a ruled line.
	float alpha = smoothstep(0.0, soft * (3.0 - 2.0 * smoothstep(0.0, 0.4, up)), d);
	if (alpha <= 0.0)
		discard;
	// Toward the sun, shorter on the sun itself, where the way is no way.
	vec2 s = sunward() * smoothstep(0.0, 0.06, length((u_sun.xy - v_view) * vec2(u_sun.z, 1.0)));
	float o = 0.0;
	float ignored = 0.0;
	for (int j = 1; j <= 3; j++)
		o += clamp(density(p + s * 0.18 * float(j), t, ignored), 0.0, 1.0);
	float lit = exp(-u_tone.x * o);
	vec3 color = mix(u_shade, u_lit, lit);
	float thin = 1.0 - smoothstep(0.0, 2.0 * soft + 0.1, d);
	float near = sunNear();
	color = mix(color, min(vec3(1.0), 1.2 * u_lit), u_tone.y * thin * near * near * lit);
	gl_FragColor = hazed(v_color * vec4(color, alpha * u_tone.z));
}
