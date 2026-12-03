package jks.tools2d.parallax.pages;

import java.io.InputStream;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.StreamUtils;
import com.esotericsoftware.kryo.io.Input;

import jks.tools2d.parallax.ParallaxLayer;
import jks.tools2d.parallax.heart.GVars_Serialization;

public final class Utils_Page
{
	private Utils_Page()
	{}

	/** Reads a .plax file from the internal (assets) storage. */
	public static WholePage_Model loadPage(String internalPath)
	{return loadPage(Gdx.files.internal(internalPath));}

	public static WholePage_Model loadPage(FileHandle file)
	{return loadPage(file.read());}

	/** Reads a .plax file from a stream, closing it. */
	public static WholePage_Model loadPage(InputStream stream)
	{
		GVars_Serialization.init();
		Input input = new Input(stream);
		try
		{return GVars_Serialization.kryo.readObject(input, WholePage_Model.class);}
		finally
		{StreamUtils.closeQuietly(input);}
	}

	/**
	 * The stored form of a loaded layer, for a page saved from its layers (the editor's): everything the layer was set
	 * up from, its kind, name, particle files, shader effect, sequence (its stored seed, not a game's), floor and tower included. An IMAGE layer's region is not on it, the caller names it.
	 */
	public static Parallax_Model buildFromPage(ParallaxLayer page, String regionName, int region_Position)
	{
		Parallax_Model model = new Parallax_Model();
		model.regionName = regionName;
		model.regionPosition = region_Position;
		model.flipX = page.isFlipX();
		model.flipY = page.isFlipY();
		model.parallaxScalingSpeedX = page.getParallaxSpeedRatioX();
		model.parallaxScalingSpeedY = page.getParallaxSpeedRatioY();
		model.speedXAtRest = page.getSpeedAtRest();
		model.sizeRatio = page.getSizeRatio();
		model.decal_X_Ratio = page.getDecalPercentX();
		model.decal_Y_Ratio = page.getDecalPercentY();
		model.padX = page.getPadX();
		model.padXFactor = page.getPadXFactor();
		model.padY = page.getPadY();
		model.padYFactor = page.getPadYFactor();
		model.mirror = page.isMirror();
		model.kind = page.getKind();
		model.name = page.getName();
		model.particlesLibgdx = page.getParticlesLibgdx();
		model.particlesGodot = page.getParticlesGodot();
		model.particlesAnchor = page.getAnchor();
		model.shaderEffect = page.getShaderEffect();
		model.shaderAmplitude = page.getShaderAmplitude();
		model.shaderWavelength = page.getShaderWavelength();
		model.shaderSpeed = page.getShaderSpeed();
		model.shaderHaze = page.getShaderHaze();
		if (page.getSequenceSegments() != null)
		{
			for (Sequence_Segment segment : page.getSequenceSegments())
				model.sequenceSegments.add(segment.copy());
			model.sequenceSeed = page.getSequenceSeed();
			model.sequenceLength = page.getSequenceLength();
		}
		model.floorMapping = page.getFloorMapping();
		model.floorTopSpeed = page.getFloorTopSpeed();
		model.floorRows = page.getFloorRows();
		model.floorHeight = page.getFloorHeight();
		model.towerRadius = page.getTowerRadius();
		model.towerShade = page.getTowerShade();
		model.towerCamera = page.getTowerCamera();
		model.lurkerSeed = page.getLurkerSeed();
		model.lurkerOdds = page.getLurkerOdds();
		model.lurkerCover = page.getLurkerCover().clone();
		model.animRegion = page.getAnimRegion();
		model.animX = page.getAnimX();
		model.animY = page.getAnimY();
		model.animFps = page.getAnimFps();
		model.glintStrength = page.getGlintStrength();
		model.mirrorHorizon = page.getMirrorHorizon();
		model.mirrorDepth = page.getMirrorDepth();
		model.cloudCoverage = page.getCloudCoverage();
		model.cloudCellHeight = page.getCloudCellHeight();
		model.cloudStretch = page.getCloudStretch();
		model.cloudSoftness = page.getCloudSoftness();
		model.cloudBase = page.getCloudBase();
		model.cloudFlatness = page.getCloudFlatness();
		model.cloudLining = page.getCloudLining();
		model.cloudOpacity = page.getCloudOpacity();
		model.cloudChurn = page.getCloudChurn();
		model.cloudLit = new Color(page.getCloudLit());
		model.cloudShade = new Color(page.getCloudShade());
		model.cloudSunX = page.getCloudSunX();
		model.cloudSunY = page.getCloudSunY();
		return model;
	}
}
