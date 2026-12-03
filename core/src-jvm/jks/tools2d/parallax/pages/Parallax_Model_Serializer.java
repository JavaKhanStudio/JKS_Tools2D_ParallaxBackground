package jks.tools2d.parallax.pages;

import com.badlogic.gdx.graphics.Color;
import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.KryoException;
import com.esotericsoftware.kryo.Serializer;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;

public class Parallax_Model_Serializer extends Serializer<Parallax_Model>
{
	@Override
	public void write(Kryo kryo, Output output, Parallax_Model model)
	{
		output.writeString(model.regionName);
		output.writeInt(model.regionPosition);
		output.writeBoolean(model.flipX);
		if (WholePage_Model_Serializer.currentVersion(kryo) >= 2)
			output.writeBoolean(model.flipY);

		output.writeFloat(model.parallaxScalingSpeedX);
		output.writeFloat(model.parallaxScalingSpeedY);

		output.writeFloat(model.speedXAtRest);
		output.writeFloat(model.sizeRatio);
		output.writeFloat(model.decal_X_Ratio);
		output.writeFloat(model.decal_Y_Ratio);

		output.writeFloat(model.padX);
		output.writeFloat(model.padXFactor);

		output.writeFloat(model.padY);
		output.writeFloat(model.padYFactor);

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 3)
			output.writeBoolean(model.mirror);

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 5)
		{
			output.writeString(model.kind.name());
			output.writeString(model.name);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 6)
		{
			output.writeString(model.particlesLibgdx);
			output.writeString(model.particlesGodot);
			output.writeString(model.particlesAnchor.name());
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 7)
		{
			output.writeString(model.shaderEffect.name());
			output.writeFloat(model.shaderAmplitude);
			output.writeFloat(model.shaderWavelength);
			output.writeFloat(model.shaderSpeed);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 8)
		{
			int segments = model.sequenceSegments == null ? 0 : model.sequenceSegments.size();
			output.writeVarInt(segments, true);
			for (int i = 0; i < segments; i++)
			{
				Sequence_Segment segment = model.sequenceSegments.get(i);
				output.writeString(segment.regionName);
				output.writeInt(segment.regionPosition);
				output.writeInt(segment.weight);
			}
			output.writeInt(model.sequenceSeed);
			output.writeInt(model.sequenceLength);
		}

		// Format 9 only: from 10 the fog is the page's (WholePage_Model.getFogStrength reads this one from older files).
		if (WholePage_Model_Serializer.currentVersion(kryo) == 9)
			output.writeFloat(model.shaderHaze);

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 11)
		{
			output.writeString(model.floorMapping.name());
			output.writeFloat(model.floorTopSpeed);
			output.writeInt(model.floorRows);
			output.writeFloat(model.floorHeight);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 12)
		{
			output.writeFloat(model.towerRadius);
			output.writeFloat(model.towerShade);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 14)
			output.writeFloat(model.towerCamera);

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 15)
		{
			output.writeInt(model.lurkerSeed);
			output.writeInt(model.lurkerOdds);
			int cover = model.lurkerCover == null ? 0 : model.lurkerCover.length;
			output.writeVarInt(cover, true);
			for (int i = 0; i < cover; i++)
				output.writeFloat(model.lurkerCover[i]);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 16)
		{
			output.writeString(model.animRegion == null ? "" : model.animRegion);
			output.writeInt(model.animX);
			output.writeInt(model.animY);
			output.writeFloat(model.animFps);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 17)
			output.writeFloat(model.glintStrength);

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 18)
		{
			output.writeFloat(model.mirrorHorizon);
			output.writeFloat(model.mirrorDepth);
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 19)
		{
			for (float value : clouds(model))
				output.writeFloat(value);
			writeColor(output, model.cloudLit);
			writeColor(output, model.cloudShade);
			output.writeFloat(model.cloudSunX);
			output.writeFloat(model.cloudSunY);
		}
	}

	@Override
	public Parallax_Model read(Kryo kryo, Input input, Class<? extends Parallax_Model> type)
	{
		Parallax_Model model = new Parallax_Model();
		model.regionName = input.readString();
		model.regionPosition = input.readInt();
		model.flipX = input.readBoolean();
		if (WholePage_Model_Serializer.currentVersion(kryo) >= 2)
			model.flipY = input.readBoolean();

		model.parallaxScalingSpeedX = input.readFloat();
		model.parallaxScalingSpeedY = input.readFloat();

		model.speedXAtRest = input.readFloat();
		model.sizeRatio = input.readFloat();
		model.decal_X_Ratio = input.readFloat();
		model.decal_Y_Ratio = input.readFloat();

		model.padX = input.readFloat();
		model.padXFactor = input.readFloat();

		model.padY = input.readFloat();
		model.padYFactor = input.readFloat();

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 3)
			model.mirror = input.readBoolean();

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 5)
		{
			String kind = input.readString();
			try
			{model.kind = Enum_LayerKind.valueOf(kind);}
			catch (IllegalArgumentException e)
			{throw new KryoException("Layer kind " + kind + " is not known here: the .plax was written by a newer version");}
			model.name = input.readString();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 6)
		{
			model.particlesLibgdx = input.readString();
			model.particlesGodot = input.readString();
			String anchor = input.readString();
			try
			{model.particlesAnchor = Enum_ParticleAnchor.valueOf(anchor);}
			catch (IllegalArgumentException e)
			{throw new KryoException("Particle anchor " + anchor + " is not known here: the .plax was written by a newer version");}
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 7)
		{
			String effect = input.readString();
			try
			{model.shaderEffect = Enum_ShaderEffect.valueOf(effect);}
			catch (IllegalArgumentException e)
			{throw new KryoException("Shader effect " + effect + " is not known here: the .plax was written by a newer version");}
			model.shaderAmplitude = input.readFloat();
			model.shaderWavelength = input.readFloat();
			model.shaderSpeed = input.readFloat();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 8)
		{
			int segments = input.readVarInt(true);
			for (int i = 0; i < segments; i++)
				model.sequenceSegments.add(new Sequence_Segment(input.readString(), input.readInt(), input.readInt()));
			model.sequenceSeed = input.readInt();
			model.sequenceLength = input.readInt();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) == 9)
			model.shaderHaze = input.readFloat();

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 11)
		{
			String mapping = input.readString();
			try
			{model.floorMapping = Enum_FloorMapping.valueOf(mapping);}
			catch (IllegalArgumentException e)
			{throw new KryoException("Floor mapping " + mapping + " is not known here: the .plax was written by a newer version");}
			model.floorTopSpeed = input.readFloat();
			model.floorRows = input.readInt();
			model.floorHeight = input.readFloat();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 12)
		{
			model.towerRadius = input.readFloat();
			model.towerShade = input.readFloat();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 14)
			model.towerCamera = input.readFloat();

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 15)
		{
			model.lurkerSeed = input.readInt();
			model.lurkerOdds = input.readInt();
			model.lurkerCover = new float[input.readVarInt(true)];
			for (int i = 0; i < model.lurkerCover.length; i++)
				model.lurkerCover[i] = input.readFloat();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 16)
		{
			model.animRegion = input.readString();
			model.animX = input.readInt();
			model.animY = input.readInt();
			model.animFps = input.readFloat();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 17)
			model.glintStrength = input.readFloat();

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 18)
		{
			model.mirrorHorizon = input.readFloat();
			model.mirrorDepth = input.readFloat();
		}

		if (WholePage_Model_Serializer.currentVersion(kryo) >= 19)
		{
			model.cloudCoverage = input.readFloat();
			model.cloudCellHeight = input.readFloat();
			model.cloudStretch = input.readFloat();
			model.cloudSoftness = input.readFloat();
			model.cloudBase = input.readFloat();
			model.cloudFlatness = input.readFloat();
			model.cloudLining = input.readFloat();
			model.cloudOpacity = input.readFloat();
			model.cloudChurn = input.readFloat();
			readColor(input, model.cloudLit);
			readColor(input, model.cloudShade);
			model.cloudSunX = input.readFloat();
			model.cloudSunY = input.readFloat();
		}

		return model;
	}

	/** A WISPS layer's numbers, in the order format 19 stores them (r558). */
	private static float[] clouds(Parallax_Model model)
	{
		return new float[] { model.cloudCoverage, model.cloudCellHeight, model.cloudStretch, model.cloudSoftness, model.cloudBase,
				model.cloudFlatness, model.cloudLining, model.cloudOpacity, model.cloudChurn };
	}

	/** A layer's colour as four floats, r, g, b, a: not through Color_Serializer, which writes them a, b, g, r with a reference. */
	private static void writeColor(Output output, Color color)
	{
		output.writeFloat(color.r);
		output.writeFloat(color.g);
		output.writeFloat(color.b);
		output.writeFloat(color.a);
	}

	private static void readColor(Input input, Color color)
	{color.set(input.readFloat(), input.readFloat(), input.readFloat(), input.readFloat());}
}
