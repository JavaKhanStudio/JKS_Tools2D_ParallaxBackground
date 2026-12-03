package jks.tools2d.parallax.pages;

import java.util.ArrayList;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Reads a page from JSON with libGDX's own {@link JsonReader}: the way a browser (GWT) game loads a saved page, where
 * {@link Utils_Page} (Kryo, .plax) does not exist. Reads field by field, without reflection, so the game needs no
 * reflection configuration.
 * <p>
 * Takes a .jplax (the JSON export) or a .plaxpj (the editor project): of a project it keeps what an export of it would
 * hold, the layers drawn from the atlas. A field missing from the file keeps its default, as Jackson leaves it.
 */
public final class Utils_Page_Json
{
	private Utils_Page_Json()
	{}

	/** Reads a .jplax or .plaxpj file from the internal (assets) storage. */
	public static WholePage_Model loadPage(String internalPath)
	{return loadPage(Gdx.files.internal(internalPath));}

	public static WholePage_Model loadPage(FileHandle file)
	{
		try
		{return readPage(file.readString("UTF-8"));}
		catch (RuntimeException e)
		{throw new GdxRuntimeException("Could not read the page " + file.path(), e);}
	}

	/** Reads a page from the text of a .jplax or a .plaxpj. */
	public static WholePage_Model readPage(String json)
	{
		JsonValue root = new JsonReader().parse(json);
		if (root == null || !root.isObject())
			throw new GdxRuntimeException("Not a page: the JSON is not an object");

		// A project holds its page under "saving", with a flag per layer telling whether it comes from the atlas.
		JsonValue saving = root.get("saving");
		if (saving != null)
			return readPage(saving, saving.get("inside"));
		return readPage(root, null);
	}

	private static WholePage_Model readPage(JsonValue json, JsonValue inside)
	{
		WholePage_Model page = new WholePage_Model();
		page.topHalf_top = readColor(json.get("topHalf_top"), page.topHalf_top);
		page.topHalf_bottom = readColor(json.get("topHalf_bottom"), page.topHalf_bottom);
		page.bottomHalf_top = readColor(json.get("bottomHalf_top"), page.bottomHalf_top);
		page.bottomHalf_bottom = readColor(json.get("bottomHalf_bottom"), page.bottomHalf_bottom);
		page.topHalfSize = readFloat(json, "topHalfSize", page.topHalfSize);
		page.bottomHalfSize = readFloat(json, "bottomHalfSize", page.bottomHalfSize);
		page.repeatOnX = json.getBoolean("repeatOnX", page.repeatOnX);
		page.repeatOnY = json.getBoolean("repeatOnY", page.repeatOnY);
		page.useOriginalSize = json.getBoolean("useOriginalSize", page.useOriginalSize);
		// Without one (before format 10) the fog's strength is the largest FOG layer's shaderHaze, read below.
		if (json.has("fogStrength"))
			page.setFogStrength(readFloat(json, "fogStrength", 0));
		page.fogColor = readColor(json.get("fogColor"), page.fogColor);
		page.planetRadius = readFloat(json, "planetRadius", page.planetRadius);

		JsonValue pageModel = json.get("pageModel");
		if (pageModel == null || pageModel.isNull())
			return page;

		page.pageModel.atlasName = pageModel.getString("atlasName", page.pageModel.atlasName);
		page.pageModel.outside = pageModel.getBoolean("outside", page.pageModel.outside);

		JsonValue layers = pageModel.get("pageList");
		if (layers != null && !layers.isNull())
		{
			page.pageModel.pageList = new ArrayList<>(layers.size);
			int i = 0;
			for (JsonValue layer = layers.child; layer != null; layer = layer.next, i++)
				if (fromAtlas(inside, i))
					page.pageModel.pageList.add(readLayer(layer));
		}
		return page;
	}

	/** A project layer without a flag comes from the atlas, as the editor reads it. */
	private static boolean fromAtlas(JsonValue inside, int index)
	{
		if (inside == null || !inside.isArray() || index >= inside.size)
			return true;
		return inside.get(index).asBoolean();
	}

	private static Parallax_Model readLayer(JsonValue json)
	{
		Parallax_Model layer = new Parallax_Model();
		layer.regionName = json.getString("regionName", layer.regionName);
		layer.regionPosition = json.getInt("regionPosition", layer.regionPosition);
		layer.flipX = json.getBoolean("flipX", layer.flipX);
		layer.flipY = json.getBoolean("flipY", layer.flipY);
		layer.parallaxScalingSpeedX = readFloat(json, "parallaxScalingSpeedX", layer.parallaxScalingSpeedX);
		layer.parallaxScalingSpeedY = readFloat(json, "parallaxScalingSpeedY", layer.parallaxScalingSpeedY);
		layer.speedXAtRest = readFloat(json, "speedXAtRest", layer.speedXAtRest);
		layer.sizeRatio = readFloat(json, "sizeRatio", layer.sizeRatio);
		layer.decal_X_Ratio = readFloat(json, "decal_X_Ratio", layer.decal_X_Ratio);
		layer.decal_Y_Ratio = readFloat(json, "decal_Y_Ratio", layer.decal_Y_Ratio);
		layer.padX = readFloat(json, "padX", layer.padX);
		layer.padXFactor = readFloat(json, "padXFactor", layer.padXFactor);
		layer.padY = readFloat(json, "padY", layer.padY);
		layer.padYFactor = readFloat(json, "padYFactor", layer.padYFactor);
		layer.mirror = json.getBoolean("mirror", layer.mirror);
		String kind = readString(json, "kind");
		if (kind != null)
			layer.kind = readKind(kind);
		layer.name = readString(json, "name");
		layer.particlesLibgdx = readString(json, "particlesLibgdx");
		layer.particlesGodot = readString(json, "particlesGodot");
		String anchor = readString(json, "particlesAnchor");
		if (anchor != null)
			layer.particlesAnchor = readAnchor(anchor);
		String effect = readString(json, "shaderEffect");
		if (effect != null)
			layer.shaderEffect = readEffect(effect);
		layer.shaderAmplitude = readFloat(json, "shaderAmplitude", layer.shaderAmplitude);
		layer.shaderWavelength = readFloat(json, "shaderWavelength", layer.shaderWavelength);
		layer.shaderSpeed = readFloat(json, "shaderSpeed", layer.shaderSpeed);
		layer.shaderHaze = readFloat(json, "shaderHaze", layer.shaderHaze);
		JsonValue segments = json.get("sequenceSegments");
		if (segments != null && segments.isArray())
			for (JsonValue segment = segments.child; segment != null; segment = segment.next)
				layer.sequenceSegments.add(new Sequence_Segment(readString(segment, "regionName"),
						segment.getInt("regionPosition", 0), segment.getInt("weight", 1)));
		layer.sequenceSeed = json.getInt("sequenceSeed", layer.sequenceSeed);
		layer.sequenceLength = json.getInt("sequenceLength", layer.sequenceLength);
		String mapping = readString(json, "floorMapping");
		if (mapping != null)
			layer.floorMapping = readMapping(mapping);
		layer.floorTopSpeed = readFloat(json, "floorTopSpeed", layer.floorTopSpeed);
		layer.floorRows = json.getInt("floorRows", layer.floorRows);
		layer.floorHeight = readFloat(json, "floorHeight", layer.floorHeight);
		layer.towerRadius = readFloat(json, "towerRadius", layer.towerRadius);
		layer.towerShade = readFloat(json, "towerShade", layer.towerShade);
		layer.towerCamera = readFloat(json, "towerCamera", layer.towerCamera);
		layer.lurkerSeed = json.getInt("lurkerSeed", layer.lurkerSeed);
		layer.lurkerOdds = json.getInt("lurkerOdds", layer.lurkerOdds);
		JsonValue cover = json.get("lurkerCover");
		if (cover != null && cover.isArray())
		{
			layer.lurkerCover = new float[cover.size];
			int i = 0;
			for (JsonValue value = cover.child; value != null; value = value.next)
				layer.lurkerCover[i++] = Float.intBitsToFloat(Float.floatToIntBits(value.asFloat()));
		}
		String anim = readString(json, "animRegion");
		if (anim != null)
			layer.animRegion = anim;
		layer.animX = json.getInt("animX", layer.animX);
		layer.animY = json.getInt("animY", layer.animY);
		layer.animFps = readFloat(json, "animFps", layer.animFps);
		layer.glintStrength = readFloat(json, "glintStrength", layer.glintStrength);
		layer.mirrorHorizon = readFloat(json, "mirrorHorizon", layer.mirrorHorizon);
		layer.mirrorDepth = readFloat(json, "mirrorDepth", layer.mirrorDepth);
		layer.cloudCoverage = readFloat(json, "cloudCoverage", layer.cloudCoverage);
		layer.cloudCellHeight = readFloat(json, "cloudCellHeight", layer.cloudCellHeight);
		layer.cloudStretch = readFloat(json, "cloudStretch", layer.cloudStretch);
		layer.cloudSoftness = readFloat(json, "cloudSoftness", layer.cloudSoftness);
		layer.cloudBase = readFloat(json, "cloudBase", layer.cloudBase);
		layer.cloudFlatness = readFloat(json, "cloudFlatness", layer.cloudFlatness);
		layer.cloudLining = readFloat(json, "cloudLining", layer.cloudLining);
		layer.cloudOpacity = readFloat(json, "cloudOpacity", layer.cloudOpacity);
		layer.cloudChurn = readFloat(json, "cloudChurn", layer.cloudChurn);
		layer.cloudLit = readColor(json.get("cloudLit"), layer.cloudLit);
		layer.cloudShade = readColor(json.get("cloudShade"), layer.cloudShade);
		layer.cloudSunX = readFloat(json, "cloudSunX", layer.cloudSunX);
		layer.cloudSunY = readFloat(json, "cloudSunY", layer.cloudSunY);
		return layer;
	}

	/**
	 * A string that may be missing or null: null for both. JsonValue.getString hands back a JSON null as JavaScript's
	 * undefined in a browser, which then prints, and compares, as "undefined".
	 */
	private static String readString(JsonValue json, String name)
	{
		JsonValue value = json.get(name);
		return value == null || value.isNull() ? null : value.asString();
	}

	/** The kind a page names; one this version does not know fails, rather than load as an image. */
	private static Enum_LayerKind readKind(String kind)
	{
		for (Enum_LayerKind value : Enum_LayerKind.values())
			if (value.name().equals(kind))
				return value;
		throw new GdxRuntimeException("Layer kind " + kind + " is not known here: the page was written by a newer version");
	}

	private static Enum_ParticleAnchor readAnchor(String anchor)
	{
		for (Enum_ParticleAnchor value : Enum_ParticleAnchor.values())
			if (value.name().equals(anchor))
				return value;
		throw new GdxRuntimeException("Particle anchor " + anchor + " is not known here: the page was written by a newer version");
	}

	private static Enum_ShaderEffect readEffect(String effect)
	{
		for (Enum_ShaderEffect value : Enum_ShaderEffect.values())
			if (value.name().equals(effect))
				return value;
		throw new GdxRuntimeException("Shader effect " + effect + " is not known here: the page was written by a newer version");
	}

	private static Enum_FloorMapping readMapping(String mapping)
	{
		for (Enum_FloorMapping value : Enum_FloorMapping.values())
			if (value.name().equals(mapping))
				return value;
		throw new GdxRuntimeException("Floor mapping " + mapping + " is not known here: the page was written by a newer version");
	}

	private static Color readColor(JsonValue json, Color fallback)
	{
		if (json == null || json.isNull())
			return fallback;
		return new Color(readFloat(json, "r", 0), readFloat(json, "g", 0), readFloat(json, "b", 0),
			readFloat(json, "a", 0));
	}

	/**
	 * Reads a float as the JVM holds it. In a browser (GWT) a float is a JavaScript double that is never rounded to 32
	 * bits: 0.9607843 * 255 gives 244.99999 there and 245.0000006 on the JVM, so a color read from JSON came out 1/255
	 * darker (r86). The bits round trip rounds it to float32 in the browser and changes nothing on the JVM.
	 */
	private static float readFloat(JsonValue json, String name, float defaultValue)
	{return Float.intBitsToFloat(Float.floatToIntBits(json.getFloat(name, defaultValue)));}
}
