package jks.tools2d.parallax.browsertest;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.dom.client.InputElement;
import com.google.gwt.dom.client.SelectElement;

import jks.tools2d.parallax.heart.Parallax_Heart;
import jks.tools2d.parallax.pages.Utils_Page_Json;
import jks.tools2d.parallax.pages.WholePage_Model;

/**
 * The texture lab (r568, Simon: « texture, process we can use on a element to make it feel a certain way. We need a lab
 * for that »; d23: baked into the strips' pixels, « applied after, so we can test multiple bakes on one base image »):
 * a finished page, first Ficelle's deux-generaux Mise en scène card, drawn twice by the real reader, each panel's atlas
 * one take: the card as it ships, or one recipe of tools/texture/texture.py baked over it (paper, for the MeS). The
 * takes are tools/texture/make_lab.py's, in build/texture-lab (tools/texture-lab.sh bakes them first). The view shows
 * the whole card, as a 1280x800 screen does, or at 1:1 (a panel pixel one of the 1280x800 screen's, where the paper's grain is
 * judged) or three times closer; the camera drifts to and fro as the card's 'drift' take does.
 * <p>
 * {@code &clip=1}: nothing moves by itself, {@code window.textureLabAct(seconds)} steps both hearts at 1/60 s.
 */
public class TextureLab extends ApplicationAdapter implements LabKit.Clip
{
	static final String ROOT = "texture-lab/", TAKES = ROOT + "takes.json";
	/** The card's own world: 40 wide (lib/plaxcard.js WORLD_W), 16:10 as the 1280x800 screen it was baked for. */
	static final float WORLD_WIDTH = 40, WORLD_HEIGHT = 25;
	/** Two panels side by side, each the card's whole 16:10 frame. */
	static final int FRAME_WIDTH = 760, FRAME_HEIGHT = 475;
	static final String[] VIEWS = { "the card", "its middle, 1:1", "its middle, x3" };
	/**
	 * Each view's scale, in panel pixels to one of the base's screen (0: the card, the frame a screen sees, fitted to
	 * the panel). Every view is centred on the card's middle, as the screen is: a camera moved off it would slide the
	 * layers apart by their speeds, another picture than the card's.
	 */
	static final float[] SCALES = { 0, 1, 3 };
	/** The drift's period, seconds: the camera goes and comes back in it. */
	static final float PERIOD = 12;
	static final float DRIFT = 1.5f;

	private final Parallax_Heart[] hearts = new Parallax_Heart[2];
	private final OrthographicCamera[] cameras = new OrthographicCamera[2];
	private String[] bases, names, dirs, steps;
	/** Each base's screen width and --wide (the margin lib/plaxcard.js keeps round what the screen sees). */
	private float[] screens, wides;
	private final SelectElement[] picks = new SelectElement[2];
	private SelectElement base, view;
	private InputElement drift;
	private Element readout;
	private final int[][] showing = { { -1, -1, -1 }, { -1, -1, -1 } };
	private boolean clip, missing;
	private float time;
	private SpriteBatch batch;

	@Override
	public void create()
	{
		clip = "1".equals(com.google.gwt.user.client.Window.Location.getParameter("clip"));
		FileHandle takes = Gdx.files.internal(TAKES);
		missing = !takes.exists();
		if (missing)
		{
			bases = new String[] { "none" };
			screens = new float[] { 1280 };
			wides = new float[] { 1 };
			names = dirs = steps = new String[] { "none" };
		}
		else
		{
			JsonValue root = new JsonReader().parse(takes);
			JsonValue b = root.get("bases");
			bases = new String[b.size];
			screens = new float[b.size];
			wides = new float[b.size];
			for (int i = 0; i < b.size; i++)
			{
				bases[i] = b.get(i).getString("name");
				screens[i] = b.get(i).get("screen").getFloat(0);
				wides[i] = b.get(i).getFloat("wide");
			}
			JsonValue list = root.get("takes");
			names = new String[list.size];
			dirs = new String[list.size];
			steps = new String[list.size];
			for (int i = 0; i < list.size; i++)
			{
				names[i] = list.get(i).getString("name");
				dirs[i] = list.get(i).getString("dir");
				steps[i] = list.get(i).getString("steps");
			}
		}
		batch = new SpriteBatch();
		for (int i = 0; i < hearts.length; i++)
		{
			OrthographicCamera camera = cameras[i] = new OrthographicCamera();
			camera.setToOrtho(false, WORLD_WIDTH, WORLD_HEIGHT);
			hearts[i] = new Parallax_Heart(camera, batch, WORLD_WIDTH, WORLD_HEIGHT);
		}
		buildControls();
		applyControls();
		if (clip)
			LabKit.exportClip("textureLab", this);
	}

	private int indexOf(String dir, int otherwise)
	{
		for (int i = 0; i < dirs.length; i++)
			if (dirs[i].equals(dir))
				return i;
		return otherwise;
	}

	private void buildControls()
	{
		Document document = Document.get();
		LabControls.panelLabels(document, "texture-labels", "A", "B");
		Element titles = document.getElementById("texture-labels");
		picks[0] = LabControls.panelChoice(document, (Element) titles.getChild(0), "A: ", "textureA", "A's take (the recipe baked into the left panel's atlas)", names, indexOf("cut-paper", 0));
		picks[1] = LabControls.panelChoice(document, (Element) titles.getChild(1), "B: ", "textureB", "B's take (the recipe baked into the right panel's atlas)", names, 0);
		view = LabControls.stageChoice(document, "texture-labels", "view", "view (the whole card as a 1280x800 screen sees it; its middle at 1:1, a panel pixel one of that screen's, where the grain is judged; three times closer)", VIEWS, 0);
		Element controls = document.getElementById("texture-controls");
		base = LabControls.choice(document, controls, "base", "base (the finished page every take is baked over)", bases, 0);
		drift = LabControls.slider(document, controls, "drift", "drift (world units the camera goes to and fro, as the card's drift take)", 0, 6, 0.5f, DRIFT);
		readout = LabControls.readout(document, controls, "texture-readout");
	}

	private void applyControls()
	{
		if (missing)
		{
			readout.setInnerText("No takes: run tools/texture-lab.sh (it bakes them into core/build/texture-lab before the build).");
			return;
		}
		int b = LabControls.read(base), v = LabControls.read(view);
		for (int i = 0; i < hearts.length; i++)
		{
			int t = LabControls.read(picks[i]);
			if (showing[i][0] == t && showing[i][1] == b && showing[i][2] == v)
				continue;
			hearts[i].setPage(page(b, t));
			cameras[i].zoom = zoom(b, v);
			cameras[i].position.set(WORLD_WIDTH / 2, WORLD_HEIGHT / 2, 0);
			cameras[i].update();
			time = 0;
			showing[i][0] = t;
			showing[i][1] = b;
			showing[i][2] = v;
		}
		StringBuilder line = new StringBuilder();
		for (int i = 0; i < hearts.length; i++)
		{
			int t = LabControls.read(picks[i]);
			line.append(i == 0 ? "A " : "; B ").append(names[t]).append(": ").append(steps[t]);
		}
		readout.setInnerText(line.toString());
	}

	/**
	 * View {@code v}'s camera zoom on base {@code b}: the card, what its screen sees (the frame less its --wide margin);
	 * 1:1, a panel pixel one of the screen's (the frame, 40 world units, is the screen's width times --wide); x3, three
	 * panel pixels to one.
	 */
	private float zoom(int b, int v)
	{return SCALES[v] == 0 ? 1 / wides[b] : FRAME_WIDTH / (screens[b] * wides[b] * SCALES[v]);}

	/** Base {@code b}'s card, its atlas take {@code t}'s. */
	private WholePage_Model page(int b, int t)
	{
		String folder = ROOT + bases[b] + "/" + dirs[t] + "/";
		WholePage_Model page = Utils_Page_Json.loadPage(folder + "p.jplax");
		page.pageModel.atlasName = folder + page.pageModel.atlasName;
		return page;
	}

	/** One step of the clip's clock: the camera's to and fro set by the time, then both hearts stepped. */
	private void step(float delta)
	{
		time += delta;
		float speed = LabControls.read(drift) * (float) (2 * Math.PI / PERIOD * Math.cos(2 * Math.PI * time / PERIOD));
		for (Parallax_Heart heart : hearts)
		{
			heart.screenSpeedConstantX = speed;
			heart.act(delta);
		}
	}

	@Override
	public void act(float seconds)
	{
		applyControls();
		for (int n = LabKit.clipSteps(seconds); n > 0; n--)
			step(1 / 60f);
	}

	@Override
	public void render()
	{
		if (!clip)
		{
			applyControls();
			step(LabKit.liveDelta());
		}
		LabKit.row(hearts.length, FRAME_WIDTH, FRAME_HEIGHT, FRAME_HEIGHT, 0, i -> hearts[i].render());
	}

	@Override
	public void dispose()
	{batch.dispose();}
}
