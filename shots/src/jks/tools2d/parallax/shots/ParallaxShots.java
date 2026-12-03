package jks.tools2d.parallax.shots;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;

import org.lwjgl.glfw.GLFW;

import jks.tools2d.parallax.LayerDetail;
import jks.tools2d.parallax.heart.Gvars_Parallax;
import jks.tools2d.parallax.heart.Parallax_Heart;
import jks.tools2d.parallax.pages.Utils_Page_Json;
import jks.tools2d.parallax.pages.WholePage_Model;
import jks.tools2d.parallax.rounds.Round;
import jks.tools2d.parallax.rounds.Round.Hook;
import jks.tools2d.parallax.rounds.Round.Scene;
import jks.tools2d.parallax.rounds.Round.Transfer;

/**
 * The reference renderer (r130): stills of every scene of a round, drawn by the libGDX runtime, the frames the Godot and
 * jME readers are compared with. The shots mode of the demo's grading lab (ParallaxLab, r73), split out so that the
 * library checks its readers without the demo. tools/parallax-lab-shots.sh runs it off screen:
 *
 * <pre>
 * java -cp "shots/build/install/shots/lib/*" jks.tools2d.parallax.shots.ParallaxShots ROUND_DIR OUT_DIR
 * </pre>
 *
 * A round is a folder holding round.json, read by {@link Round} (engines/rounds/reader): what a scene holds is described
 * there. Each scene scrolls at 60 units/s stepped at 1/60 s and is saved {@code <id>-t0/-t6/-t12.png}, 0, 6 and 12 s
 * in, 1280x720, and its film's frames {@code <id>-f0000.png} on.
 * engines/godot/tests/shots.gd and engines/jme's JmeParallaxShots step the same way.
 */
public class ParallaxShots extends ApplicationAdapter
{
	private static final float SPEED = 60;
	private static final float[] SHOT_TIMES = { 0, 6, 12 };

	private final Path roundDir;
	private final Path shotsDir;
	private List<Scene> scenes;

	private Parallax_Heart heart;
	/** The layer names the scene on screen hooked. */
	private final List<String> hooked = new ArrayList<>();
	/** The layer names the scene on screen drew from levels of their own (r464). */
	private final List<String> detailed = new ArrayList<>();

	public ParallaxShots(Path roundDir, Path shotsDir)
	{
		this.roundDir = roundDir;
		this.shotsDir = shotsDir;
	}

	/**
	 * Keeps the window on X11 (Xwayland on a Wayland desktop), as before LWJGL 3.3.6: its GLFW 3.4 opens a native
	 * Wayland window whenever WAYLAND_DISPLAY is set, which libGDX 1.14 cannot place and cage draws shifted (r163).
	 * Called before new Lwjgl3Application, whose glfwInit reads the hint. Without an X display GLFW picks for itself.
	 */
	static void keepX11()
	{
		if (System.getenv("DISPLAY") != null && GLFW.glfwPlatformSupported(GLFW.GLFW_PLATFORM_X11))
			GLFW.glfwInitHint(GLFW.GLFW_PLATFORM, GLFW.GLFW_PLATFORM_X11);
	}

	public static void main(String[] args)
	{
		if (args.length != 2)
		{
			System.err.println("usage: ParallaxShots ROUND_DIR OUT_DIR");
			System.exit(2);
		}
		Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
		config.setTitle("Parallax shots - " + Paths.get(args[0]).getFileName());
		config.setWindowedMode(1280, 720);
		config.useVsync(true);
		keepX11();
		new Lwjgl3Application(new ParallaxShots(Paths.get(args[0]), Paths.get(args[1])), config);
	}

	@Override
	public void create()
	{
		scenes = Round.read(roundDir).scenes;

		heart = new Parallax_Heart();
		takeShots();
		Gdx.app.exit();
	}

	/** Shows {@code scene} from its start. */
	private void show(Scene scene)
	{
		Round.seedRandom(scene);
		WholePage_Model page = Utils_Page_Json.loadPage(new FileHandle(Paths.get(scene.page).toFile()));
		heart.relativePath = Paths.get(scene.atlasDir).toAbsolutePath().toString();
		heart.setPage(page);
		heart.parallaxReader.resetPositions();
		for (String name : hooked)
			heart.parallaxReader.setLayerHook(name, null);
		hooked.clear();
		for (Hook hook : scene.hooks)
		{
			TextureRegion region = Round.findRegion(page.getLoadedAtlas(), hook.region, hook.position);
			boolean planet = hook.planet;
			Vector2 foot = new Vector2();
			heart.parallaxReader.setLayerHook(hook.layer, (batch, layer, x, y, width, height) ->
			{
				if (!planet)
				{
					batch.draw(region, x, y, width, height);
					return;
				}
				// Stood on its tile's foot, leaning as the planet says (r347).
				heart.parallaxReader.planetPlaceAt(layer, x + width / 2, y, foot);
				batch.draw(region, foot.x - width / 2, foot.y, width / 2, 0, width, height, 1, 1,
						heart.parallaxReader.planetAngleAt(layer, x + width / 2));
			});
			hooked.add(hook.layer);
		}
		if (scene.sequenceSeed != null)
			heart.parallaxReader.setSequenceSeed(scene.sequenceSeed);
		else
			heart.parallaxReader.clearSequenceSeed();
		// A tint outlives setPage: the scene before may have left one.
		heart.parallaxReader.addColorTransfert(Color.WHITE, 0);
		heart.parallaxReader.setDolly(scene.dolly);
		heart.parallaxReader.setDetail(scene.detail);
		if (scene.cloudSun != null)
			heart.parallaxReader.setCloudSun(scene.cloudSun[0], scene.cloudSun[1]);
		else
			heart.parallaxReader.clearCloudSun();
		heart.parallaxReader.setLayerDefaultDetail(scene.detailDefault);
		for (String name : detailed)
			heart.parallaxReader.setLayerDetail(name, null);
		detailed.clear();
		for (Map.Entry<String, LayerDetail> named : scene.layerDetails.entrySet())
		{
			heart.parallaxReader.setLayerDetail(named.getKey(), named.getValue());
			detailed.add(named.getKey());
		}
	}

	/** Stills of every scene at a few moments of the same scroll. */
	private void takeShots()
	{
		try
		{Files.createDirectories(shotsDir);}
		catch (IOException e)
		{throw new RuntimeException(e);}
		float step = 1 / 60f;
		heart.screenSpeedConstantX = SPEED;
		for (Scene scene : scenes)
		{
			resizeWindow(1280, 720);
			show(scene);
			heart.screenSpeedConstantY = scene.speedY;
			float time = 0;
			int transferred = 0;
			boolean tinted = false, resized = false;
			for (int shot = 0; shot < SHOT_TIMES.length + scene.filmFrames; shot++)
			{
				// A film frame is a whole number of steps on from the last (half a step short: the float sum drifts), so
				// the scroll does not stutter; the stills keep the sum they always had, the readers' frames step the same.
				float at = shot < SHOT_TIMES.length ? SHOT_TIMES[shot] : time + (Math.round(60f / scene.filmFps) - 0.5f) * step;
				for (; time < at; time += step)
				{
					while (transferred < scene.transfers.size() && time >= scene.transfers.get(transferred).at)
					{
						Transfer transfer = scene.transfers.get(transferred++);
						WholePage_Model into = heart.currentPage;
						if (transfer.page != null)
						{
							into = Utils_Page_Json.loadPage(new FileHandle(Paths.get(transfer.page).toFile()));
							heart.relativePath = Paths.get(transfer.atlasDir).toAbsolutePath().toString();
						}
						heart.transfertIntoPage(into, transfer.seconds, transfer.style);
					}
					if (!resized && scene.resizeAt >= 0 && time >= scene.resizeAt)
					{
						resized = true;
						resizeWindow(scene.resizeWidth, scene.resizeHeight);
					}
					if (!tinted && scene.tintAt >= 0 && time >= scene.tintAt)
					{
						tinted = true;
						heart.parallaxReader.addColorTransfert(scene.tint, scene.tintSeconds);
					}
					heart.act(step);
				}
				heart.worldCamera.zoom = scene.zoomAt(at);
				ScreenUtils.clear(Color.BLACK);
				heart.render();
				Pixmap pixmap = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
				String name = shot < SHOT_TIMES.length ? scene.id + "-t" + (int) at : String.format("%s-f%04d", scene.id, shot - SHOT_TIMES.length);
				PixmapIO.writePNG(new FileHandle(shotsDir.resolve(name + ".png").toFile()), pixmap, shot < SHOT_TIMES.length ? 6 : 1, true);
				pixmap.dispose();
			}
		}
	}

	/**
	 * Resizes the window from inside create(): GLFW only reports the new size when its events are polled, and it does not
	 * call resize() on a listener still in create(), so this waits for the size and calls it. Mesa's software X11 drawable
	 * (llvmpipe under Xvfb, CI) keeps its old size until a buffer swap: without one, the rows past it read back black (r96).
	 */
	private void resizeWindow(int width, int height)
	{
		if (Gdx.graphics.getBackBufferWidth() == width && Gdx.graphics.getBackBufferHeight() == height)
			return;
		Gdx.graphics.setWindowedMode(width, height);
		long giveUp = System.nanoTime() + 5_000_000_000L;
		while ((Gdx.graphics.getBackBufferWidth() != width || Gdx.graphics.getBackBufferHeight() != height) && System.nanoTime() < giveUp)
		{
			GLFW.glfwPollEvents();
			try
			{Thread.sleep(10);}
			catch (InterruptedException e)
			{Thread.currentThread().interrupt();}
		}
		if (Gdx.graphics.getBackBufferWidth() != width || Gdx.graphics.getBackBufferHeight() != height)
			throw new IllegalStateException("the window stayed " + Gdx.graphics.getBackBufferWidth() + "x" + Gdx.graphics.getBackBufferHeight()
					+ ", not " + width + "x" + height);
		GLFW.glfwSwapBuffers(((Lwjgl3Graphics) Gdx.graphics).getWindow().getWindowHandle());
		Gdx.gl.glViewport(0, 0, width, height);
		resize(width, height);
	}

	@Override
	public void resize(int width, int height)
	{
		heart.resize(width, height);
	}

	@Override
	public void dispose()
	{
		heart.dispose();
		Gvars_Parallax.getManager().dispose();
	}
}
