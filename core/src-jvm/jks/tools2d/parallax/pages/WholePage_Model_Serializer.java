package jks.tools2d.parallax.pages;

import com.badlogic.gdx.graphics.Color;
import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.KryoException;
import com.esotericsoftware.kryo.Serializer;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;

/**
 * .plax layout (Kryo, references on, so Kryo writes a reference marker before each object):
 * <ul>
 * <li>version 1 (2019-2023 editor): the page starts directly with its first color, whose reference marker is always
 * {@code 0x01}. No version number, and flipY is not stored.</li>
 * <li>version 2: {@link #VERSION_MARKER} and a version number, then the version 1 layout with flipY stored.</li>
 * <li>version 3: the version 2 layout with each layer's mirror stored after padYFactor.</li>
 * <li>version 4: the version 3 layout with the page's useOriginalSize stored after repeatOnY. Older files read it as
 * false.</li>
 * <li>version 5: the version 4 layout with each layer's kind (its name, a String) and name (a String, null when unset)
 * stored after mirror. Older files read IMAGE and null.</li>
 * <li>version 6: the version 5 layout with each layer's particlesLibgdx and particlesGodot (Strings, null when unset)
 * and particlesAnchor (its name) stored after name. Older files read null, null and LAYER.</li>
 * <li>version 7: the version 6 layout with each layer's shaderEffect (its name), shaderAmplitude, shaderWavelength and
 * shaderSpeed (floats) stored after particlesAnchor. Older files read WAVE, 0, 0 and 0.</li>
 * <li>version 8: the version 7 layout with each layer's sequenceSegments (a count, a varint, then per segment its
 * regionName, regionPosition and weight), sequenceSeed and sequenceLength (ints) stored after shaderSpeed. Older files
 * read no segments, 0 and 16.</li>
 * <li>version 9: the version 8 layout with each layer's shaderHaze (a float) stored after sequenceLength. Older files
 * read 0.</li>
 * <li>version 10: the version 9 layout without the layers' shaderHaze, and with the page's fogStrength (a float) and
 * fogColor (a color) stored after useOriginalSize. Older files read the white mist and, as the strength, their largest
 * FOG layer's shaderHaze (0 before 9).</li>
 * <li>version 11: the version 10 layout with each layer's floorMapping (its name), floorTopSpeed (a float), floorRows
 * (an int) and floorHeight (a float) stored after sequenceLength. Older files read MODE7, 0, 96 and 0, and have no
 * FLOOR layer.</li>
 * <li>version 12: the version 11 layout with each layer's towerRadius and towerShade (floats) stored after floorHeight.
 * Older files read 0 and {@link Parallax_Model#DEFAULT_TOWER_SHADE}: no layer is wrapped round a tower.</li>
 * <li>version 13: the version 12 layout with the page's planetRadius (a float) stored after fogColor. Older files read
 * 0: no layer is bent round a planet.</li>
 * <li>version 14: the version 13 layout with each layer's towerCamera (a float) stored after towerShade. Older files
 * read 0: a tower's courses are straight and the page behind it flat.</li>
 * <li>version 15: the version 14 layout with each layer's lurkerSeed and lurkerOdds (ints) and lurkerCover (a count, a
 * varint, then its floats) stored after towerCamera. Older files read 0, 3 and none, and have no LURKER layer.</li>
 * <li>version 16: the version 15 layout with each layer's animated patch, animRegion (a string, empty: none), animX and
 * animY (ints) and animFps (a float), stored after lurkerCover. Older files read none, 0, 0 and
 * {@link Parallax_Model#DEFAULT_ANIM_FPS}.</li>
 * <li>version 17: the version 16 layout with each layer's glintStrength (a float) stored after animFps. Older files read
 * 0: no layer glints.</li>
 * <li>version 18: the version 17 layout with each layer's mirrorHorizon and mirrorDepth (floats) stored after
 * glintStrength. Older files read 1 and {@link Parallax_Model#DEFAULT_MIRROR_DEPTH}, and have no MIRROR layer.</li>
 * <li>version 19: the version 18 layout with each layer's WISPS clouds stored after mirrorDepth: cloudCoverage,
 * cloudCellHeight, cloudStretch, cloudSoftness, cloudBase, cloudFlatness, cloudLining, cloudOpacity, cloudChurn
 * (floats), cloudLit and cloudShade (r, g, b, a floats each), cloudSunX and cloudSunY (floats). Older files read
 * Parallax_Model's defaults, and have no WISPS layer.</li>
 * </ul>
 */
public class WholePage_Model_Serializer extends Serializer<WholePage_Model>
{
	/** Never a valid first byte in version 1, where the first color's reference marker is always 0x01. */
	static final byte VERSION_MARKER = (byte) 0xF2;
	static final int CURRENT_VERSION = 19;
	static final String VERSION_KEY = "plaxFormatVersion";

	private final int writeVersion;

	public WholePage_Model_Serializer()
	{this(CURRENT_VERSION);}

	/** Writes an older format (2 or more), so tests can produce the files earlier releases wrote. */
	WholePage_Model_Serializer(int writeVersion)
	{this.writeVersion = writeVersion;}

	@Override
	public void write(Kryo kryo, Output output, WholePage_Model page)
	{
		output.writeByte(VERSION_MARKER);
		output.writeVarInt(writeVersion, true);
		setVersion(kryo, writeVersion);

		kryo.writeObject(output, page.topHalf_top);
		kryo.writeObject(output, page.topHalf_bottom);
		kryo.writeObject(output, page.bottomHalf_top);
		kryo.writeObject(output, page.bottomHalf_bottom);

		output.writeFloat(page.topHalfSize);
		output.writeFloat(page.bottomHalfSize);

		output.writeBoolean(page.repeatOnX);
		output.writeBoolean(page.repeatOnY);
		if (writeVersion >= 4)
			output.writeBoolean(page.useOriginalSize);
		if (writeVersion >= 10)
		{
			output.writeFloat(page.getFogStrength());
			kryo.writeObject(output, page.fogColor);
		}
		if (writeVersion >= 13)
			output.writeFloat(page.planetRadius);

		kryo.writeObject(output, page.pageModel);
	}

	@Override
	public WholePage_Model read(Kryo kryo, Input input, Class<? extends WholePage_Model> type)
	{
		WholePage_Model page = new WholePage_Model();

		int version = 1;
		if (input.readByte() == VERSION_MARKER)
		{
			version = input.readVarInt(true);
			if (version > CURRENT_VERSION)
				throw new KryoException("This .plax file was written by a newer version (format " + version + ")");
		}
		else
		{
			// Version 1: that byte was the first color's reference marker, give it back to Kryo.
			input.setPosition(input.position() - 1);
		}
		setVersion(kryo, version);

		page.topHalf_top = kryo.readObject(input, Color.class);
		page.topHalf_bottom = kryo.readObject(input, Color.class);
		page.bottomHalf_top = kryo.readObject(input, Color.class);
		page.bottomHalf_bottom = kryo.readObject(input, Color.class);

		page.topHalfSize = input.readFloat();
		page.bottomHalfSize = input.readFloat();

		page.repeatOnX = input.readBoolean();
		page.repeatOnY = input.readBoolean();
		if (version >= 4)
			page.useOriginalSize = input.readBoolean();
		if (version >= 10)
		{
			page.setFogStrength(input.readFloat());
			page.fogColor = kryo.readObject(input, Color.class);
		}
		if (version >= 13)
			page.planetRadius = input.readFloat();

		page.pageModel = kryo.readObject(input, Page_Model.class);
		return page;
	}

	/** Format version of the page currently being read or written, 1 when a layer is serialized on its own. */
	@SuppressWarnings("unchecked")
	static int currentVersion(Kryo kryo)
	{
		Object version = kryo.getGraphContext().get(VERSION_KEY);
		return version instanceof Integer ? (Integer) version : 1;
	}

	/** Kryo clears its graph context after each top-level read/write, so this only lasts for the current page. */
	@SuppressWarnings("unchecked")
	private static void setVersion(Kryo kryo, int version)
	{kryo.getGraphContext().put(VERSION_KEY, version);}
}
