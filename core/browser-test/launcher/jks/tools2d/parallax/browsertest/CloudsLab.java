package jks.tools2d.parallax.browsertest;

import java.util.List;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.dom.client.InputElement;
import com.google.gwt.dom.client.SelectElement;

import jks.tools2d.parallax.GdxLayerEffects;
import jks.tools2d.parallax.ParallaxLayer;
import jks.tools2d.parallax.heart.Parallax_Heart;
import jks.tools2d.parallax.pages.Enum_LayerKind;
import jks.tools2d.parallax.pages.Enum_ShaderEffect;
import jks.tools2d.parallax.pages.Parallax_Model;
import jks.tools2d.parallax.pages.Utils_Page_Json;
import jks.tools2d.parallax.pages.WholePage_Model;

/**
 * The clouds lab (r451, reworked by r556: "do for clouds what we have done for water: a solid shader [...] it should
 * work for both day and night"): cloud shaders as lab GLSL (GLSL ES 1.0), drawn by the real reader in WebGL, in the
 * three settings Ficelle needs first: a Mediterranean day (the animation lab's beach), a night in a cold forest (the
 * hills lab's forest, tinted) and a medieval fantasy evening (round1's calm, which Ficelle's saga wears). Each panel is
 * a page's gradients, the hour's sun or moon, the clouds, then the page's own layers.
 * <ul>
 * <li>WISPS (streaks as value noise, Simon's pick on r556, "the only one worth a damn so far"), the first view: drawn
 * through the shipped {@code GdxLayerEffects.WISPS} since r558, its numbers the layer's ({@link #WISPS_STYLE};
 * {@link #WISPS_FRAGMENT} is the lab GLSL it was written from, kept as a record), over the painting it replaces, still
 * under the page's tint, which is what a page does today.</li>
 * <li>HEAPS ({@link #HEAPS_FRAGMENT}, round 4, r575): cumulus made in the shader for the stylised pages, soft as WISPS,
 * every cloud its own size, height and base, lit by how much cloud stands toward the sun; a whole sky of three layers
 * ({@link #HEAPS_LAYERS}) in a tall panel.</li>
 * </ul>
 * What Simon refused left the lab on r558 ("when i open the lab all i see is the ugly stuff i asked to be removed"):
 * CUMULUS (round 3), LOBES and PUFFS, and the painted clouds relit (round 2). {@code git show 06bbd50:} this file holds
 * them.
 * The sliders scale each layer's own numbers, so one move shows in every setting. Opened with clouds-lab.html:
 * tools/clouds-lab.sh.
 * <p>
 * {@code &clip=1}: nothing moves by itself, {@code window.cloudsLabAct(seconds)} steps every heart at 1/60 s.
 */
public class CloudsLab extends ApplicationAdapter implements LabKit.Clip
{
	static final String CLOUDS_PAGE = "fog-lab/s02.jplax", CLOUDS_REGION = "Clouds";
	static final float WORLD_WIDTH = FogLab.WORLD_WIDTH, WORLD_HEIGHT = FogLab.WORLD_HEIGHT;
	/**
	 * Three panels a row. A sky's view is one row of them, each as tall as two: a view nearly as tall as it is wide, as
	 * a phone held upright sees a page, the land at its foot. The earlier rounds' are two rows, each panel nearly the
	 * page's whole 16:9 frame, cut at its foot.
	 */
	static final int COLUMNS = 3, PANEL_WIDTH = FogLab.FRAME_WIDTH, PANEL_HEIGHT = 376, SKY_HEIGHT = 2 * PANEL_HEIGHT + 4;

	static final String[] SETTINGS = { "Mediterranean day", "cold forest night", "medieval fantasy" };
	static final String[] PAGES = { "anim-lab/beach.jplax", "hills-lab/forest.jplax", CLOUDS_PAGE };
	/** The hills lab's atlas holds the forest's hills layer once per candidate: the page's own strip. */
	static final String FOREST_HILLS = "l2", FOREST_HILLS_STRIP = "h_today_7020";
	/** What a panel wears. The first {@link #OLD_KINDS} are one clouds layer each in a page's frame; HEAPS a whole sky. */
	static final int WISPS = 0, STILL = 1, HEAPS = 2, OLD_KINDS = 2;
	static final String[] KINDS = { "WISPS", "the painting today", "HEAPS" };
	/** Each setting's sky, top and horizon; its layers' tint; its clouds' lit and shaded colours; its sun's or moon's. */
	static final float[][] SKY_TOP = { { 0.16f, 0.45f, 0.86f }, { 0.015f, 0.03f, 0.085f }, { 0.27f, 0.33f, 0.64f } };
	static final float[][] SKY_LOW = { { 0.74f, 0.88f, 0.97f }, { 0.09f, 0.15f, 0.27f }, { 0.99f, 0.74f, 0.50f } };
	static final float[][] TINT = { { 1, 1, 1 }, { 0.26f, 0.34f, 0.56f }, { 1, 0.84f, 0.70f } };
	static final float[][] LIT = { { 1, 1, 1 }, { 0.50f, 0.60f, 0.80f }, { 1, 0.90f, 0.68f } };
	static final float[][] SHADE = { { 0.50f, 0.64f, 0.86f }, { 0.045f, 0.07f, 0.15f }, { 0.56f, 0.38f, 0.56f } };
	static final float[][] DISC = { { 1, 0.98f, 0.88f }, { 0.92f, 0.94f, 1 }, { 1, 0.86f, 0.55f } };
	/**
	 * Where each setting's sun or moon stands: degrees round an arc from its right end, and its radius, world units. The
	 * arc in a page's 16:9 frame, and in a sky's tall view: its foot and its rise, world units. The fantasy's sun is low,
	 * under the near clouds: their bellies are the lit side.
	 */
	static final float[] SUN_ANGLE = { 118, 60, 20 }, SUN_RADIUS = { 1.5f, 1.1f, 2 };
	static final float SUN_FOOT = 12, SUN_RISE = 8.5f, SKY_SUN_FOOT = 10, SKY_SUN_RISE = 26;
	/**
	 * A HEAPS sky's layers (r575), back to front: a far bank just over the land, a middle, the near clouds. Each: its
	 * size (x the world's width), its foot (% of the world's height), its slots across (a whole number: it tiles), its
	 * clouds' base (x the layer's height up it) and how far it strays (half of it each way), how tall a cloud may stand
	 * (x its half width), its coverage (the share of slots holding a cloud), its haze toward the horizon's colour, its
	 * pace (x the drift and the scroll), its seed.
	 */
	static final float[][] HEAPS_LAYERS = { { 1.5f, 66, 16, 0.3f, 0.5f, 0.9f, 0.85f, 0.5f, 0.35f, 1 },
			{ 2.0f, 72, 14, 0.3f, 0.25f, 1.4f, 0.55f, 0.25f, 0.6f, 5 }, { 3.5f, 80, 11, 0.3f, 0.15f, 1.6f, 0.5f, 0, 1, 11 } };
	/** HEAPS' look, every setting: its edge's softness, its light's absorption, its silver lining, its opacity, its fray. */
	static final float[] HEAPS_STYLE = { 0.1f, 1.6f, 0.6f, 1, 0.45f };
	/** The slot's width (world units) at which {@link #HEAPS_STYLE}'s softness is given: a wider slot's is less. */
	static final float HEAPS_SOFT_SLOT = 5.7f;
	/** HEAPS' churn: noise cells a second, its finest octave's (the coarser ones slide slower). */
	static final float HEAPS_CHURN = 0.05f;
	/**
	 * WISPS' numbers, per setting: coverage (0 to 1), a cell's height (world units), how many times longer than tall,
	 * the edge's softness, the base (how far up the layer), how flat it is, the silver lining, the opacity, the churn
	 * (cells a second).
	 */
	static final float[][] WISPS_STYLE = { { 0.52f, 2.2f, 6, 0.30f, 0.45f, 0.6f, 0.2f, 0.75f, 0.04f }, { 0.60f, 2, 7, 0.35f, 0.45f, 0.5f, 0.9f, 0.7f, 0.03f },
			{ 0.56f, 2.4f, 6, 0.30f, 0.45f, 0.6f, 0.6f, 0.8f, 0.04f } };
	/** An old kind's clouds layer, made or painted: its size (x the world's width) and its foot (% of the world's height). */
	static final float MADE_SIZE = 1.6f, MADE_FOOT = 50, PAINTED_SIZE = 1.1f, PAINTED_FOOT = 60;
	/** The views the choice picks: WISPS over today's painting in each setting, HEAPS in each setting. Each panel: setting, kind. */
	static final String[] VIEWS = { "WISPS (shipped)", "HEAPS (round 4)" };
	static final int[][][] VIEW_PANELS = { { { 0, WISPS }, { 1, WISPS }, { 2, WISPS }, { 0, STILL }, { 1, STILL }, { 2, STILL } },
			{ { 0, HEAPS }, { 1, HEAPS }, { 2, HEAPS } } };
	/** Where a frame is held, as a fraction of its height from its bottom, at the panel's middle: the sky. A page's frame, a sky's view. */
	static final float FOCUS = 0.75f, SKY_FOCUS = 0.6f;

	private final Parallax_Heart[] lands = new Parallax_Heart[SETTINGS.length];
	private final Parallax_Heart[][] skies = new Parallax_Heart[SETTINGS.length][OLD_KINDS];
	private final ParallaxLayer[][] clouds = new ParallaxLayer[SETTINGS.length][OLD_KINDS];
	/** Each setting's HEAPS sky: one page of {@link #HEAPS_LAYERS}, drawn through one {@link HeapsEffects}. */
	private final Parallax_Heart[] heaps = new Parallax_Heart[SETTINGS.length];
	private final HeapsEffects[] heapsEffects = new HeapsEffects[SETTINGS.length];
	private final Parallax_Heart[] hearts = new Parallax_Heart[SETTINGS.length * (2 + OLD_KINDS)];
	/** Each setting's sun or moon, degrees round its arc; the clouds layer's own drift (its at rest speed), which the drift slider scales. */
	private final float[] sunAngle = new float[SETTINGS.length];
	private float ownDrift;
	private SelectElement view;
	private InputElement zoom, scroll, drift, coverage, size, tall, softness, churn, light;
	private Element readout;
	private final Element[] labels = new Element[2 * COLUMNS];
	private boolean clip;
	private SpriteBatch batch;
	private Texture disc;
	/** The shipped effects, which draw the WISPS panels (r558). */
	private final GdxLayerEffects shipped = new GdxLayerEffects();

	@Override
	public void create()
	{
		clip = "1".equals(com.google.gwt.user.client.Window.Location.getParameter("clip"));
		// HEAPS never reads the layer's image, so the GPU drops u_texture, which SpriteBatch sets by name (r290).
		ShaderProgram.pedantic = false;
		batch = new SpriteBatch();
		disc = discTexture();
		int n = 0;
		for (int s = 0; s < SETTINGS.length; s++)
		{
			WholePage_Model land = Utils_Page_Json.loadPage(PAGES[s]);
			for (int k = land.pageModel.pageList.size() - 1; k >= 0; k--)
				if (CLOUDS_REGION.equals(land.pageModel.pageList.get(k).regionName))
					land.pageModel.pageList.remove(k);
				else if (s == 1 && FOREST_HILLS.equals(land.pageModel.pageList.get(k).regionName))
					land.pageModel.pageList.get(k).regionName = FOREST_HILLS_STRIP;
			// One gradient down the whole view, the setting's sky; the page's fog toward its horizon.
			land.topHalfSize = 0;
			land.bottomHalfSize = 1;
			land.topHalf_top = color(SKY_TOP[s]);
			land.topHalf_bottom = color(SKY_LOW[s]);
			land.bottomHalf_top = color(SKY_LOW[s]);
			land.bottomHalf_bottom = color(SKY_LOW[s]);
			land.fogColor = color(SKY_LOW[s]);
			lands[s] = hearts[n++] = heart(land);
			lands[s].parallaxReader.addColorTransfert(color(TINT[s]), 0);
			for (int kind = 0; kind < OLD_KINDS; kind++)
			{
				boolean made = kind == WISPS;
				WholePage_Model sky = cloudsPage(CLOUDS_PAGE, CLOUDS_REGION, 1);
				Parallax_Model model = sky.pageModel.pageList.get(0);
				model.sizeRatio = made ? MADE_SIZE : PAINTED_SIZE;
				model.decal_Y_Ratio = made ? MADE_FOOT : PAINTED_FOOT;
				if (made)
					wispsLayer(model, s);
				skies[s][kind] = hearts[n++] = heart(sky);
				clouds[s][kind] = skies[s][kind].parallaxReader.layers.get(0);
				ownDrift = clouds[s][kind].getSpeedAtRest();
				if (made)
					skies[s][kind].parallaxReader.setLayerEffects(shipped);
				else
					skies[s][kind].parallaxReader.addColorTransfert(color(TINT[s]), 0);
			}
			// The HEAPS sky: calm's clouds layer three times over, for its quad alone (the shader never reads its image).
			WholePage_Model heapsSky = cloudsPage(CLOUDS_PAGE, CLOUDS_REGION, HEAPS_LAYERS.length);
			for (int i = 0; i < HEAPS_LAYERS.length; i++)
			{
				Parallax_Model model = heapsSky.pageModel.pageList.get(i);
				model.sizeRatio = HEAPS_LAYERS[i][0];
				model.decal_Y_Ratio = HEAPS_LAYERS[i][1];
				model.parallaxScalingSpeedX *= HEAPS_LAYERS[i][8];
				shaderLayer(model);
			}
			heaps[s] = hearts[n++] = heart(heapsSky);
			heaps[s].parallaxReader.setLayerEffects(heapsEffects[s] = new HeapsEffects(heaps[s].parallaxReader.layers, LIT[s], SHADE[s], SKY_LOW[s]));
		}
		buildControls();
		if (clip)
			LabKit.exportClip("cloudsLab", this);
	}

	/** A page of {@code page}'s layer {@code region} alone, {@code times} over. */
	private static WholePage_Model cloudsPage(String page, String region, int times)
	{
		WholePage_Model sky = null;
		for (int i = 0; i < times; i++)
		{
			WholePage_Model loaded = Utils_Page_Json.loadPage(page);
			Parallax_Model model = null;
			for (Parallax_Model each : loaded.pageModel.pageList)
				if (model == null && region.equals(each.regionName))
					model = each;
			if (model == null)
				throw new IllegalStateException(page + " has no layer " + region);
			if (sky == null)
			{
				sky = loaded;
				sky.pageModel.pageList.clear();
			}
			sky.pageModel.pageList.add(model);
		}
		return sky;
	}

	/** What a page would store: a SHADER layer, under FOG's periods until a cloud effect ships (the lab draws its own). */
	private static void shaderLayer(Parallax_Model model)
	{
		model.kind = Enum_LayerKind.SHADER;
		model.shaderEffect = Enum_ShaderEffect.FOG;
	}

	/** What a page stores for WISPS (r558): the setting's numbers, colours and sun, drawn by the shipped effect. */
	private static void wispsLayer(Parallax_Model model, int s)
	{
		model.kind = Enum_LayerKind.SHADER;
		model.shaderEffect = Enum_ShaderEffect.WISPS;
		float[] style = WISPS_STYLE[s];
		model.cloudCoverage = style[0];
		model.cloudCellHeight = style[1];
		model.cloudStretch = style[2];
		model.cloudSoftness = style[3];
		model.cloudBase = style[4];
		model.cloudFlatness = style[5];
		model.cloudLining = style[6];
		model.cloudOpacity = style[7];
		model.cloudChurn = style[8];
		model.cloudLit = color(LIT[s]);
		model.cloudShade = color(SHADE[s]);
	}

	private static Color color(float[] rgb)
	{return new Color(rgb[0], rgb[1], rgb[2], 1);}

	private Parallax_Heart heart(WholePage_Model page)
	{
		OrthographicCamera camera = new OrthographicCamera();
		camera.setToOrtho(false, WORLD_WIDTH, WORLD_HEIGHT);
		Parallax_Heart heart = new Parallax_Heart(camera, batch, WORLD_WIDTH, WORLD_HEIGHT);
		heart.setPage(page);
		return heart;
	}

	/** The sun or the moon: a full disc to 0.3 of the square's half, then a glow fading to nothing at its edge. */
	private static Texture discTexture()
	{
		int size = 128;
		Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
		pixmap.setBlending(Pixmap.Blending.None);
		for (int y = 0; y < size; y++)
			for (int x = 0; x < size; x++)
			{
				float r = Math.min(1, (float) Math.hypot(x + 0.5f - size / 2f, y + 0.5f - size / 2f) / (size / 2f));
				float edge = Math.max(0, Math.min(1, (0.3f - r) * size / 4f));
				pixmap.setColor(1, 1, 1, Math.max(edge, 0.45f * (1 - r) * (1 - r)));
				pixmap.drawPixel(x, y);
			}
		Texture texture = new Texture(pixmap);
		texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		pixmap.dispose();
		return texture;
	}

	private void buildControls()
	{
		Document document = Document.get();
		Element labelGrid = document.getElementById("clouds-labels");
		// Each chip's title in a span of its own: the frame rewrites it, the view's choice before it in the first stays.
		for (int i = 0; i < labels.length; i++)
		{
			Element chip = document.createDivElement();
			chip.setClassName("panel-label");
			labels[i] = document.createSpanElement();
			chip.appendChild(labels[i]);
			labelGrid.appendChild(chip);
		}
		view = LabControls.stageChoice(document, "clouds-labels", "view", "view (WISPS, shipped, over the painting it replaces in the three settings; or HEAPS, round 4, in the three settings)", VIEWS, 0);
		Element controls = document.getElementById("clouds-controls");
		zoom = LabControls.slider(document, controls, "zoom", "zoom (x the panel's view)", 1, 4, 0.25f, 1);
		scroll = LabControls.slider(document, controls, "cameraScroll", "camera scroll (world units/s)", 0, 120, 5, 20);
		drift = LabControls.slider(document, controls, "cloudDrift", "clouds' drift (x calm's own at rest speed: 0 to judge the churn alone)", 0, 3, 0.05f, 1);
		Element made = LabControls.section(document, controls, "HEAPS (round 4: each slider scales every layer's own number)");
		coverage = LabControls.slider(document, made, "cloudCoverage", "coverage (x the layer's: how much of the sky is cloud)", 0, 1.6f, 0.05f, 1);
		size = LabControls.slider(document, made, "cloudSize", "size (x the layer's: how large a cloud is)", 0.5f, 2, 0.05f, 1);
		tall = LabControls.slider(document, made, "cloudHeight", "height (x the layer's: how tall a cloud may stand)", 0.3f, 1.2f, 0.05f, 1);
		softness = LabControls.slider(document, made, "cloudSoftness", "softness (x the style's: 0 a cut-out edge)", 0, 4, 0.1f, 1);
		churn = LabControls.slider(document, made, "cloudChurn", "churn (x " + LabControls.text(HEAPS_CHURN) + " cells a second: how fast the clouds' edges move)", 0, 6, 0.25f, 1);
		light = LabControls.slider(document, made, "lightAngle", "light (degrees added to where the setting's sun or moon stands; the clouds' lit side follows, WISPS' too)", -60, 60, 2, 0);
		readout = LabControls.readout(document, controls, "clouds-readout");
	}

	/** Puts the sliders into every heart. */
	private void applyControls()
	{
		int v = LabControls.read(view);
		LabControls.read(zoom);
		float sc = LabControls.read(scroll), dr = LabControls.read(drift), li = LabControls.read(light);
		float co = LabControls.read(coverage), si = LabControls.read(size), he = LabControls.read(tall), so = LabControls.read(softness);
		float ch = LabControls.read(churn);
		for (int s = 0; s < SETTINGS.length; s++)
		{
			sunAngle[s] = SUN_ANGLE[s] + li;
			lands[s].screenSpeedConstantX = sc;
			heaps[s].screenSpeedConstantX = sc;
			HeapsEffects heap = heapsEffects[s];
			heap.softness = so;
			heap.churn = HEAPS_CHURN * ch;
			for (int i = 0; i < HEAPS_LAYERS.length; i++)
			{
				float[] layer = HEAPS_LAYERS[i];
				heaps[s].parallaxReader.layers.get(i).setSpeedAtRest(ownDrift * dr * layer[8]);
				// Whole slots across the layer: the clouds run on across its tiles.
				heap.slots[i] = Math.max(3, Math.round(layer[2] / si));
				heap.tall[i] = layer[5] * he;
				heap.coverage[i] = Math.min(1, layer[6] * co);
			}
			for (int kind = 0; kind < OLD_KINDS; kind++)
			{
				clouds[s][kind].setSpeedAtRest(ownDrift * dr);
				skies[s][kind].screenSpeedConstantX = sc;
			}
		}
		int[][] shown = VIEW_PANELS[v];
		for (int k = 0; k < labels.length; k++)
		{
			boolean titled = k < shown.length;
			// HEAPS' view names its settings alone (the view says HEAPS); WISPS' both, as its rows differ by kind.
			labels[k].setInnerText(!titled ? "" : (char) ('A' + k) + ": " + SETTINGS[shown[k][0]] + (shown[k][1] == HEAPS ? "" : ", " + KINDS[shown[k][1]]));
			// A chip over no panel is hidden, not a dark dash; it keeps its cell in the grid.
			labels[k].getParentElement().getStyle().setProperty("visibility", titled ? "visible" : "hidden");
		}
		int s = shown[0][0], kind = shown[0][1];
		if (kind != HEAPS)
		{
			readout.setInnerText("A (" + SETTINGS[s] + ", WISPS): the shipped effect (GdxLayerEffects.WISPS) at the layer's own numbers; under it, the painting a page "
					+ "wears today. Of the sliders, the drift, the scroll and the light move them. The world is " + round(WORLD_WIDTH) + " units wide.");
			return;
		}
		HeapsEffects h = heapsEffects[s];
		int near = HEAPS_LAYERS.length - 1;
		float width = heaps[s].parallaxReader.layers.get(near).getWidth();
		readout.setInnerText("A (" + SETTINGS[s] + ", HEAPS): three layers of one shader; the near clouds' slots " + round(width / h.slots[near]) + " world units ("
				+ Math.round(h.slots[near]) + " across the layer's " + round(width) + "), a cloud up to " + round(h.tall[near]) + " times its half width tall, coverage "
				+ round(h.coverage[near]) + "; softness " + round(HEAPS_STYLE[0] * so) + ", churn " + round(h.churn) + " cells/s. The world is " + round(WORLD_WIDTH)
				+ " units wide.");
	}

	private static float round(float value)
	{return Math.round(value * 100) / 100f;}

	@Override
	public void act(float seconds)
	{
		LabKit.clip(seconds, this::applyControls, hearts);
	}

	@Override
	public void render()
	{
		LabKit.live(clip, this::applyControls, hearts);
		int height = Gdx.graphics.getBackBufferHeight();
		int[][] shown = VIEW_PANELS[LabControls.read(view)];
		float z = Float.parseFloat(zoom.getValue());
		LabKit.beginPanels();
		for (int k = 0; k < shown.length; k++)
			if (shown[k][1] == HEAPS)
				panel(shown[k][0], shown[k][1], k * (PANEL_WIDTH + 4), height, PANEL_WIDTH, SKY_HEIGHT, z);
			else
				panel(shown[k][0], shown[k][1], (k % COLUMNS) * (PANEL_WIDTH + 4), k < COLUMNS ? height : height - PANEL_HEIGHT - 4, PANEL_WIDTH, PANEL_HEIGHT, z);
		LabKit.endPanels();
	}

	/**
	 * Draws setting {@code s} under the clouds of {@code kind} into the panel {@code w} by {@code h} whose top-left is
	 * at {@code x}, {@code top}. WISPS' and the painting's: through the page's 16:9 frame. A HEAPS sky's: through a view as
	 * tall as the panel, the page's world at its foot and that much more sky over it. Either {@code z} times the
	 * panel's width, its middle across at the panel's, its focus at the panel's middle up, kept over the whole panel.
	 * The sky's gradient, the sun or moon, the clouds, then the page's layers.
	 */
	private void panel(int s, int kind, int x, int top, int w, int h, float z)
	{
		boolean made = kind == HEAPS;
		float viewHeight = made ? WORLD_WIDTH * h / w : WORLD_HEIGHT;
		int frameWidth = Math.round(w * z), frameHeight = Math.round(frameWidth * viewHeight / WORLD_WIDTH);
		int bottom = Math.round(top - h / 2f - (made ? SKY_FOCUS : FOCUS) * frameHeight);
		bottom = Math.max(top - frameHeight, Math.min(top - h, bottom));
		if (!LabKit.frame(x, top - h, w, h, x - (frameWidth - w) / 2, bottom, frameWidth, frameHeight))
			return;
		Parallax_Heart land = lands[s], sky = made ? heaps[s] : skies[s][kind];
		see(land.worldCamera, viewHeight);
		see(sky.worldCamera, viewHeight);
		double angle = Math.toRadians(sunAngle[s]);
		float sunX = WORLD_WIDTH / 2 + 16 * (float) Math.cos(angle);
		float sunY = made ? SKY_SUN_FOOT + SKY_SUN_RISE * (float) Math.sin(angle) : SUN_FOOT + SUN_RISE * (float) Math.sin(angle);
		if (made)
			heapsEffects[s].see(sunX / WORLD_WIDTH, sunY / viewHeight, WORLD_WIDTH / viewHeight);
		else if (kind == WISPS)
			sky.parallaxReader.setCloudSun(sunX / WORLD_WIDTH, sunY / viewHeight);
		land.drawBackGround();
		batch.setProjectionMatrix(land.worldCamera.combined);
		batch.enableBlending();
		batch.begin();
		float r = SUN_RADIUS[s] / 0.3f;
		batch.setColor(DISC[s][0], DISC[s][1], DISC[s][2], 1);
		batch.draw(disc, sunX - r, sunY - r, 2 * r, 2 * r);
		batch.setColor(Color.WHITE);
		sky.parallaxReader.draw(sky.worldCamera, batch);
		land.parallaxReader.draw(land.worldCamera, batch);
		batch.end();
	}

	/** {@code camera} sees the world's width and {@code height} world units up from the world's floor. */
	private static void see(OrthographicCamera camera, float height)
	{
		camera.viewportHeight = height;
		camera.position.y = height / 2;
		camera.update();
	}

	@Override
	public void dispose()
	{
		batch.dispose();
		disc.dispose();
		shipped.dispose();
	}

	/** A HEAPS sky's effects: each of its layers through {@link #HEAPS_FRAGMENT}, at its own numbers. */
	static final class HeapsEffects extends LabKit.Effects
	{
		private final List<ParallaxLayer> layers;
		private final float[] lit, shade, horizon;
		final float[] coverage = new float[HEAPS_LAYERS.length], slots = new float[HEAPS_LAYERS.length], tall = new float[HEAPS_LAYERS.length];
		/** The sliders: x the style's softness; the churn, cells a second. */
		float softness = 1, churn;
		private float sunX, sunY, aspect = 1;
		private ShaderProgram previous;

		HeapsEffects(List<ParallaxLayer> layers, float[] lit, float[] shade, float[] horizon)
		{
			this.layers = layers;
			this.lit = lit;
			this.shade = shade;
			this.horizon = horizon;
		}

		/** What the next draw sees: the sun or moon in the view (0 to 1), the view's width over its height. */
		void see(float sunX, float sunY, float aspect)
		{
			this.sunX = sunX;
			this.sunY = sunY;
			this.aspect = aspect;
		}

		@Override
		public boolean begin(Batch batch, ParallaxLayer layer, float phase)
		{return begin(batch, layer, phase, 0, Color.WHITE);}

		@Override
		public boolean begin(Batch batch, ParallaxLayer layer, float phase, float fogAmount, Color fogColor)
		{
			int i = Math.max(0, layers.indexOf(layer));
			float[] numbers = HEAPS_LAYERS[i];
			ShaderProgram program = heapsProgram();
			previous = batch.getShader();
			batch.setShader(program);
			if (!batch.isDrawing())
				program.bind();
			LabKit.setEffect(program, numbers(layer, phase), numbers[7], horizon[0], horizon[1], horizon[2]);
			program.setUniformf(program.fetchUniformLocation("u_sun", false), sunX, sunY, aspect);
			program.setUniformf(program.fetchUniformLocation("u_lit", false), lit[0], lit[1], lit[2]);
			program.setUniformf(program.fetchUniformLocation("u_shade", false), shade[0], shade[1], shade[2]);
			// The softness in slots, as wide in the world on every layer: a near layer's slots are wider.
			float soft = HEAPS_STYLE[0] * softness * HEAPS_SOFT_SLOT * slots[i] / layer.getWidth();
			program.setUniformf(program.fetchUniformLocation("u_cloud", false), coverage[i], slots[i], soft, numbers[9]);
			program.setUniformf(program.fetchUniformLocation("u_shape", false), numbers[3], numbers[4], (float) (layer.getEffectTime() * churn % 100.0), tall[i]);
			program.setUniformf(program.fetchUniformLocation("u_tone", false), HEAPS_STYLE[1], HEAPS_STYLE[2], HEAPS_STYLE[3], HEAPS_STYLE[4]);
			return true;
		}

		@Override
		public void end(Batch batch, ParallaxLayer layer)
		{
			batch.setShader(previous);
			previous = null;
		}
	}

	private static ShaderProgram heapsShader;

	/** {@link #HEAPS_FRAGMENT}, compiled once. */
	static ShaderProgram heapsProgram()
	{
		if (heapsShader == null)
		{
			heapsShader = new ShaderProgram(GdxLayerEffects.vertex(), HEAPS_FRAGMENT);
			if (!heapsShader.isCompiled())
				throw new IllegalStateException("the lab's HEAPS does not compile: " + heapsShader.getLog());
		}
		return heapsShader;
	}

	/** What every shader here opens with, as GdxLayerEffects writes its own effects' head, and the light they share. */
	static final String HEAD = "#ifdef GL_ES\n"
			+ "#ifdef GL_FRAGMENT_PRECISION_HIGH\n"
			+ "precision highp float;\n"
			+ "#else\n"
			+ "precision mediump float;\n"
			+ "#endif\n"
			+ "#endif\n"
			+ "varying vec4 v_color;\n"
			+ "varying vec2 v_texCoords;\n"
			+ "varying vec2 v_view;\n"
			+ "uniform sampler2D u_texture;\n"
			+ "uniform vec4 u_region;\n"
			+ "uniform vec2 u_size;\n"
			+ "uniform vec3 u_effect;\n"
			+ "uniform float u_haze;\n"
			+ "uniform vec3 u_fog;\n"
			+ "uniform vec3 u_across;\n"
			+ "uniform vec3 u_up;\n"
			+ "uniform vec3 u_sun;\n"
			+ "uniform vec3 u_lit;\n"
			+ "uniform vec3 u_shade;\n"
			+ "const float TAU = 6.2831853;\n"
			+ "vec4 hazed(vec4 color)\n"
			+ "{\n"
			+ "	return vec4(mix(color.rgb, u_fog, u_haze), color.a);\n"
			+ "}\n"
			// Where the pixel is in its tile, world units from its bottom-left.
			+ "vec2 local()\n"
			+ "{\n"
			+ "	return vec2((v_texCoords.x - u_region.x) / (u_region.z - u_region.x) * u_size.x,\n"
			+ "		(u_region.w - v_texCoords.y) / (u_region.w - u_region.y) * u_size.y);\n"
			+ "}\n"
			// Toward the sun or moon from this pixel, in the view, y up; and how near it is, 1 on it to 0 half a view away.
			+ "vec2 sunward()\n"
			+ "{\n"
			+ "	vec2 d = (u_sun.xy - v_view) * vec2(u_sun.z, 1.0);\n"
			+ "	return d / max(length(d), 0.0001);\n"
			+ "}\n"
			+ "float sunNear()\n"
			+ "{\n"
			+ "	return 1.0 - smoothstep(0.0, 0.55, length((u_sun.xy - v_view) * vec2(u_sun.z, 1.0)));\n"
			+ "}\n";

	/** WISPS' two colours by how lit: smooth, or {@code u_tone.x} flat bands; y the silver lining, z the opacity. */
	static final String TONED = "uniform vec3 u_tone;\n"
			// The two colours by how lit: smooth, or u_tone.x flat bands.
			+ "vec3 toned(float lit)\n"
			+ "{\n"
			+ "	lit = clamp(lit, 0.0, 1.0);\n"
			+ "	if (u_tone.x > 0.5)\n"
			+ "		lit = floor(lit * u_tone.x + 0.5) / u_tone.x;\n"
			+ "	return mix(u_shade, u_lit, lit);\n"
			+ "}\n";

	/**
	 * HEAPS (r575, round 4, after Simon's "Not yet" on CUMULUS, no fault named): cumulus made in the shader for the
	 * stylised pages WISPS does not cover, written against what round 3 did wrong to our eye. Soft as WISPS (the one he
	 * keeps): no outline, no hard cut base, the volume only by light. The layer holds {@code u_cloud.y} slots across (a
	 * whole number: it tiles), each holding one cloud or none ({@code u_cloud.x} the share that do).
	 * <ul>
	 * <li>Every cloud its own: its width (many small, few large), its height ({@code u_shape.w} times its half width, at
	 * most), its base ({@code u_shape.x} up the layer, give or take half {@code u_shape.y}): no rows of clouds on one
	 * line.</li>
	 * <li>Its shape ({@code heaps}): seven round puffs on a heap's curve, the middle ones the largest, cut by a base that
	 * fades over its lowest part, never a line; two clouds melt into one another, one under the other where their bases
	 * differ. Every puff stays within two slots of its own, so the five slots round a pixel hold all that reach it, and
	 * inside the layer's quad.</li>
	 * <li>Its edge: soft lumps of value noise ({@code lumps}, four octaves, whole cells across, each finer one churning
	 * on the clock {@code u_shape.z}), {@code u_tone.w} of them, more at the crown than at the base; no detached puffs:
	 * the noise only moves an edge, never makes a cloud.</li>
	 * <li>Its light: how much cloud stands between the pixel and the sun or moon, three reads toward it
	 * ({@code u_tone.x} the absorption), between {@code u_shade} and {@code u_lit}: a crown lit by a noon sun, a belly
	 * by a low one, soft moonlit bulk at night, no normal. A silver lining ({@code u_tone.y}) on thin lit edges near the
	 * sun.</li>
	 * </ul>
	 * {@code u_cloud.z} is the edge's softness, {@code u_cloud.w} the layer's seed, {@code u_tone.z} the opacity.
	 * tools/r575-cumulus/probe.py draws this very text alone, in seconds: tune it there (heaps.frag, to_java.py).
	 */
	static final String HEAPS_FRAGMENT = HEAD
			+ "uniform vec4 u_cloud;\n"
			+ "uniform vec4 u_shape;\n"
			+ "uniform vec4 u_tone;\n"
			+ "float permute(float x)\n"
			+ "{\n"
			+ "	return mod((34.0 * x + 1.0) * x, 289.0);\n"
			+ "}\n"
			+ "float hash(float x, float y, float k)\n"
			+ "{\n"
			+ "	return permute(permute(permute(mod(x, 289.0)) + mod(y, 289.0)) + k) / 289.0;\n"
			+ "}\n"
			+ "float noise(vec2 p, float period, float k)\n"
			+ "{\n"
			+ "	vec2 i = floor(p);\n"
			+ "	vec2 f = p - i;\n"
			+ "	f = f * f * (3.0 - 2.0 * f);\n"
			+ "	float x0 = mod(i.x, period);\n"
			+ "	float x1 = mod(i.x + 1.0, period);\n"
			+ "	return mix(mix(hash(x0, i.y, k), hash(x1, i.y, k), f.x), mix(hash(x0, i.y + 1.0, k), hash(x1, i.y + 1.0, k), f.x), f.y);\n"
			+ "}\n"
			// Soft lumps, 0 to 1: four octaves, k cells a slot, each finer one churning on the clock.
			+ "float lumps(vec2 p, float t)\n"
			+ "{\n"
			+ "	float n = u_cloud.y;\n"
			+ "	float v = 0.5 * noise(1.0 * p + t * vec2(0.5, 0.2), 1.0 * n, u_cloud.w);\n"
			+ "	v += 0.25 * noise(2.0 * p + t * vec2(-0.8, 0.5), 2.0 * n, u_cloud.w + 1.0);\n"
			+ "	v += 0.125 * noise(4.0 * p + t * vec2(1.2, -0.7), 4.0 * n, u_cloud.w + 2.0);\n"
			+ "	v += 0.0625 * noise(8.0 * p + t * vec2(-1.5, -1.1), 8.0 * n, u_cloud.w + 3.0);\n"
			+ "	return v / 0.9375;\n"
			+ "}\n"
			// How deep an edge is, in slots: the softness and the fray are in it, so a large cloud's edge is as crisp as a small one's.
			+ "const float EDGE = 0.5;\n"
			// The heaps alone, in EDGE: over 0 inside one. Each slot may hold one: its own width, height and base, seven
			// round puffs on a soft flat base, the middle ones the largest; the clouds melt into one another (a soft max).
			+ "float heaps(vec2 p, out float up)\n"
			+ "{\n"
			+ "	float room = u_size.y * u_cloud.y / u_size.x;\n"
			+ "	float rise = u_shape.x * room;\n"
			+ "	float spread = u_shape.y * room;\n"
			+ "	float i0 = floor(p.x);\n"
			+ "	float sum = 0.0;\n"
			+ "	float foot = 0.0;\n"
			+ "	float high = 0.0;\n"
			+ "	for (int o = -2; o <= 2; o++)\n"
			+ "	{\n"
			+ "		float i = i0 + float(o);\n"
			+ "		float hi = mod(i, u_cloud.y);\n"
			+ "		if (hash(hi, 1.0, u_cloud.w) > u_cloud.x)\n"
			+ "			continue;\n"
			+ "		float s = hash(hi, 2.0, u_cloud.w);\n"
			+ "		float half_ = 0.35 + 0.55 * s * s;\n"
			+ "		float cx = i + 0.5 + 0.4 * (hash(hi, 3.0, u_cloud.w) - 0.5);\n"
			// Inside the layer's quad, which cuts what passes it: the base a fifth of the layer over its foot, the crown under
			// its top. One too tall for it is made smaller, not lower: it keeps its shape.
			+ "		float base = max(rise + spread * (hash(hi, 4.0, u_cloud.w) - 0.5), 0.2 * room);\n"
			+ "		float tall = half_ * u_shape.w * (0.5 + 0.8 * hash(hi, 5.0, u_cloud.w));\n"
			+ "		float fit = min(1.0, 0.85 * (room - base) / tall);\n"
			+ "		half_ *= fit;\n"
			+ "		tall *= fit;\n"
			// Every puff within two slots of its own: the five slots round the pixel hold every cloud that reaches it. The
			// puffs melt into one another (a soft max): no pinched waist between two, no ball on a string.
			+ "		float best = -2.0;\n"
			+ "		for (int j = 0; j < 7; j++)\n"
			+ "		{\n"
			+ "			float h = hash(hi, 6.0 + float(j), u_cloud.w);\n"
			+ "			float along = -0.78 + 0.26 * float(j) + 0.14 * (h - 0.5);\n"
			// Largest in the middle, as a heap stands; each its own height.
			+ "			float r = min(tall, 1.1 * half_) * (0.18 + 0.26 * (1.0 - along * along) + 0.1 * fract(7.0 * h));\n"
			+ "			vec2 c = vec2(cx + half_ * along, base + tall * (0.75 - 0.6 * along * along + 0.12 * (fract(13.0 * h) - 0.5)) - r);\n"
			+ "			float d = (r - length(p - c)) / EDGE;\n"
			+ "			float k = clamp(0.5 + 0.5 * (d - best) / 0.08, 0.0, 1.0);\n"
			+ "			best = mix(best, d, k) + 0.08 * k * (1.0 - k);\n"
			+ "		}\n"
			// Its own flat base (main softens it): two clouds at two heights overlap, one under the other.
			+ "		best = min(best, (p.y - base) / (1.2 * EDGE));\n"
			+ "		float w = exp(6.0 * clamp(best, -3.0, 2.0));\n"
			+ "		sum += w;\n"
			+ "		foot += w * base;\n"
			+ "		high += w * tall;\n"
			+ "	}\n"
			+ "	if (sum < 1e-6)\n"
			+ "		return -9.0;\n"
			+ "	foot /= sum;\n"
			+ "	high /= sum;\n"
			+ "	up = clamp((p.y - foot) / high, 0.0, 1.0);\n"
			+ "	return log(sum) / 6.0;\n"
			+ "}\n"
			+ "float density(vec2 p, float t, out float up)\n"
			+ "{\n"
			+ "	float d = heaps(p, up);\n"
			+ "	float n = lumps(p, t);\n"
			// Heaped toward the crown, calm toward the base.
			+ "	return d + u_tone.w * (0.35 + 0.9 * up) * (n - 0.5);\n"
			+ "}\n"
			+ "void main()\n"
			+ "{\n"
			+ "	vec2 l = local();\n"
			+ "	float slot = u_size.x / u_cloud.y;\n"
			+ "	vec2 p = l / slot;\n"
			+ "	float t = u_shape.z;\n"
			+ "	float up = 0.0;\n"
			+ "	float d = density(p, t, up);\n"
			+ "	float soft = max(u_cloud.z, 0.004);\n"
			// Softer toward the base, three times the crown's at its foot: never a ruled line.
			+ "	float alpha = smoothstep(0.0, soft * (3.0 - 2.0 * smoothstep(0.0, 0.4, up)), d);\n"
			+ "	if (alpha <= 0.0)\n"
			+ "		discard;\n"
			// Toward the sun, shorter on the sun itself, where the way is no way.
			+ "	vec2 s = sunward() * smoothstep(0.0, 0.06, length((u_sun.xy - v_view) * vec2(u_sun.z, 1.0)));\n"
			+ "	float o = 0.0;\n"
			+ "	float ignored = 0.0;\n"
			+ "	for (int j = 1; j <= 3; j++)\n"
			+ "		o += clamp(density(p + s * 0.18 * float(j), t, ignored), 0.0, 1.0);\n"
			+ "	float lit = exp(-u_tone.x * o);\n"
			+ "	vec3 color = mix(u_shade, u_lit, lit);\n"
			+ "	float thin = 1.0 - smoothstep(0.0, 2.0 * soft + 0.1, d);\n"
			+ "	float near = sunNear();\n"
			+ "	color = mix(color, min(vec3(1.0), 1.2 * u_lit), u_tone.y * thin * near * near * lit);\n"
			+ "	gl_FragColor = hazed(v_color * vec4(color, alpha * u_tone.z));\n"
			+ "}\n";

	/**
	 * What WISPS picks its shapes with (HEAPS holds its own copy): whole numbers in, a 289th out, by a permutation
	 * polynomial exact in a float's 24 bits, so every GPU draws the same sky (a sine hash does not: round 1's numpy
	 * model drew other clouds in float64 than in float32).
	 */
	static final String HASH = "uniform vec4 u_cloud;\n"
			+ "uniform vec3 u_shape;\n"
			+ "float permute(float x)\n"
			+ "{\n"
			+ "	return mod((34.0 * x + 1.0) * x, 289.0);\n"
			+ "}\n"
			+ "float hash(float x, float y, float k)\n"
			+ "{\n"
			+ "	return permute(permute(permute(mod(x, 289.0)) + mod(y, 289.0)) + k) / 289.0;\n"
			+ "}\n";

	/**
	 * WISPS (r556): streaks made in the shader, the layer's image never read. Value noise over a lattice of
	 * {@code u_cloud.z} whole cells across the layer (so it tiles), {@code u_cloud.w} world units tall, four octaves,
	 * each finer one sliding and rising on the churn's clock ({@code u_shape.z}) so the shapes change as they drift.
	 * A cloud is where the noise passes a threshold the coverage sets, less what its height costs: {@code u_shape.y}
	 * under the base, slowly above, and all of it toward the layer's foot and top. Lit by how the noise falls toward
	 * the sun (a second, three-octave read); a silver lining on thin edges near the sun.
	 */
	static final String WISPS_FRAGMENT = HEAD + TONED + HASH
			+ "float noise(vec2 p, float period)\n"
			+ "{\n"
			+ "	vec2 i = floor(p);\n"
			+ "	vec2 f = fract(p);\n"
			+ "	f = f * f * (3.0 - 2.0 * f);\n"
			+ "	float x0 = mod(i.x, period);\n"
			+ "	float x1 = mod(i.x + 1.0, period);\n"
			+ "	return mix(mix(hash(x0, i.y, 0.0), hash(x1, i.y, 0.0), f.x),\n"
			+ "		mix(hash(x0, i.y + 1.0, 0.0), hash(x1, i.y + 1.0, 0.0), f.x), f.y);\n"
			+ "}\n"
			+ "float field(vec2 p, float t)\n"
			+ "{\n"
			+ "	float n = 0.5 * noise(p, u_cloud.z);\n"
			+ "	n += 0.25 * noise(2.0 * p + t * vec2(1.0, -0.5), 2.0 * u_cloud.z);\n"
			+ "	n += 0.125 * noise(4.0 * p + t * vec2(-1.6, -1.1), 4.0 * u_cloud.z);\n"
			+ "	return n;\n"
			+ "}\n"
			+ "void main()\n"
			+ "{\n"
			+ "	vec2 l = local();\n"
			+ "	float up = l.y / u_size.y;\n"
			+ "	vec2 cell = vec2(u_size.x / u_cloud.z, u_cloud.w);\n"
			+ "	vec2 p = vec2(l.x, l.y) / cell;\n"
			+ "	float t = u_shape.z;\n"
			+ "	float n = field(p, t);\n"
			+ "	float fine = 0.0625 * noise(8.0 * p + t * vec2(2.3, -2.0), 8.0 * u_cloud.z);\n"
			+ "	float cost = up < u_shape.x ? (u_shape.x - up) * u_shape.y : (up - u_shape.x) / (1.0 - u_shape.x) * 0.16;\n"
			+ "	cost += 0.5 * (1.0 - smoothstep(0.0, 0.12, up) * smoothstep(0.0, 0.1, 1.0 - up));\n"
			+ "	float d = (n + fine) / 0.9375 - mix(0.72, 0.28, u_cloud.x) - cost;\n"
			+ "	float alpha = smoothstep(0.0, max(u_cloud.y, 0.004), d);\n"
			+ "	vec2 s = sunward();\n"
			+ "	float toward = field(p + 0.4 * s * cell.y / cell, t);\n"
			+ "	float lit = 0.5 + 4.5 * (n - toward) + 0.45 * (up - u_shape.x) - 0.6 * d;\n"
			+ "	vec3 color = toned(lit);\n"
			+ "	float thin = 1.0 - smoothstep(0.0, 3.0 * u_cloud.y + 0.06, d);\n"
			+ "	color = mix(color, min(vec3(1.0), 1.15 * u_lit), u_tone.y * thin * sunNear());\n"
			+ "	gl_FragColor = hazed(v_color * vec4(color, alpha * u_tone.z));\n"
			+ "}\n";
}
