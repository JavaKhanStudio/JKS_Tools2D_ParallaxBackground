package jks.tools2d.parallax.pages;

/**
 * The effects a SHADER layer draws its image through (docs/effect-layers.md: a closed list the library ships, Simon's
 * choice on r146), each written for libGDX, Godot and jME and checked by pixels against libGDX. Stored by name since
 * .plax format 7. Append only. Their numbers are {@link Parallax_Model#shaderAmplitude},
 * {@link Parallax_Model#shaderWavelength} and {@link Parallax_Model#shaderSpeed}, in world units and seconds, measured
 * on the image as it is drawn: they scale with the layer.
 */
public enum Enum_ShaderEffect
{
	/**
	 * A horizontal ripple, for water and heat: each row of the image is shifted sideways by
	 * {@code amplitude * sin(2 pi (y - speed * t) / wavelength)}, y from the image's bottom. The ripple runs up the image
	 * at {@code speed}; a negative speed runs it down.
	 */
	WAVE,
	/**
	 * Drifting fog: the image's opacity is thinned by up to {@code amplitude} (0 to 1) in soft patches about
	 * {@code wavelength} wide, which drift left at {@code speed}. A plain white image is a moving fog over the layers
	 * behind it. The patches come back the same only every {@link #FOG_PERIOD} wavelengths across (r216).
	 */
	FOG,
	/**
	 * A swell, for water (r431, the animation lab's, Simon on r419): the painted crests bent by two travelling waves
	 * that cross, each pixel of the image moved sideways and up and down by up to {@code amplitude}, the waves about
	 * {@code wavelength} long, running at {@code speed}. WAVE slides whole rows; this bends them. Its waves are whole
	 * turns over {@link #FOG_PERIOD} wavelengths across and {@link #FOG_PERIOD_Y} up, its periods too: at one wavelength,
	 * its second wave jumped each time the layer wrapped (r419).
	 */
	SWELL,
	/**
	 * SWELL's water as a mirror of the page's sky (r455, the animation lab's "SWELL + MIRROR by the water's colour",
	 * Simon on r419): the same swell, then each pixel's colour bent by how much more or less of the sky it mirrors than
	 * flat water there would, by the swell's slope, three fine ripples and the painting's own relief. The sky is the
	 * page's top gradient, its bottom colour at the water's horizon ({@link Parallax_Model#mirrorHorizon}) and its top
	 * colour {@link Parallax_Model#mirrorDepth} world units under it. Its four numbers are Simon's (GdxLayerEffects'
	 * MIRROR_*); amplitude, wavelength and speed are the swell's. Its periods are SWELL's.
	 */
	MIRROR,
	/**
	 * Wisps of cloud made in the shader (r558, the clouds lab's WISPS, Simon on r556: "the only one worth a damn so far
	 * [...] for more realistic scenes"): streaks of value noise, the layer's image never read, lit from where the sun or
	 * moon stands ({@link Parallax_Model#cloudSunX}), in two colours ({@link Parallax_Model#cloudLit},
	 * {@link Parallax_Model#cloudShade}) so day and night are numbers. Its shape is its own numbers (coverage, cell
	 * height, stretch, softness, base, flatness, silver lining, opacity, churn: Parallax_Model's cloud*); amplitude,
	 * wavelength and speed are not read. It tiles: a whole number of its cells across the layer.
	 */
	WISPS;

	/** How many wavelengths FOG's patches run before they repeat: its x frequencies are 7, 17 and 23 per 8. SWELL's and MIRROR's too. */
	public static final int FOG_PERIOD = 8;

	/** How many wavelengths FOG's patches run up before they repeat: its y terms come back every 2, 2 and 1.25 (r262). */
	public static final int FOG_PERIOD_Y = 10;

	/** How many wavelengths this effect runs before it repeats: its phase is wrapped there. */
	public int period()
	{return this == FOG || this == SWELL || this == MIRROR ? FOG_PERIOD : 1;}

	/** How many wavelengths this effect runs up before it repeats. */
	public int periodY()
	{return this == FOG || this == SWELL || this == MIRROR ? FOG_PERIOD_Y : 1;}
}
