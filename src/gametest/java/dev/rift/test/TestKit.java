package dev.rift.test;

import dev.rift.Config;
import dev.rift.gui.Hud;
import dev.rift.module.HudModule;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.world.phys.Vec3;

/** What all parts of the test share. */
@SuppressWarnings("UnstableApiUsage")
abstract class TestKit implements FabricClientGameTest {
	private final List<String> failures = new ArrayList<>();
	protected ClientGameTestContext ctx;
	protected TestServerContext server;

	protected void check(String what, boolean ok, Object detail) {
		System.out.println("[RIFT-TEST] " + (ok ? "PASS " : "FAIL ") + what + ": " + detail);
		if (!ok) failures.add(what + ": " + detail);
	}

	/** Everything as it first comes but switched off, whatever an earlier run left in its folder. */
	protected void fresh() {
		ctx.runOnClient(mc -> {
			Modules.ALL.forEach(m -> {
				m.enabled = m.favorite = m.hidden = false;
				m.key = -1;
				m.hold = m.name.matches("Zoom|FreeLook");
				m.settings().forEach(Setting::reset);
				if (m instanceof HudModule h) h.place = null;
			});
			Config.windows.clear();
			Config.hiddenWindows.clear();
		});
	}

	protected static Module module(String name) {
		return Modules.ALL.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
	}

	@SuppressWarnings("unchecked")
	protected static <S extends Setting> S setting(String module, String name) {
		return (S) module(module).settings().stream().filter(s -> s.name.equals(name)).findFirst().orElseThrow();
	}

	protected void set(boolean on, String... names) {
		ctx.runOnClient(mc -> { for (String n : names) module(n).enabled = on; });
		ctx.waitTicks(2);
	}

	protected Vec3 pos() { return ctx.computeOnClient(mc -> mc.player.position()); }
	protected Vec3 camera() { return ctx.computeOnClient(mc -> mc.gameRenderer.getMainCamera().position()); }
	protected List<String> lines() { return ctx.computeOnClient(mc -> Hud.lines()); }

	@SuppressWarnings("unchecked")
	protected List<String> chat() {
		return ctx.computeOnClient(mc -> {
			try {
				var f = ChatComponent.class.getDeclaredField("allMessages");
				f.setAccessible(true);
				return ((List<GuiMessage>) f.get(mc.gui.getChat())).stream().map(m -> m.content().getString()).toList();
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** What the player really saw. The test's own screenshots are drawn during a tick, where shapes for one frame do not appear. */
	protected void photo(String name) {
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), 1, m -> {}));
		ctx.waitTicks(5);
	}

	protected void tp(String where) {
		server.runCommand("tp @p " + where);
		ctx.waitTicks(5);
	}

	/** Of the middle of the screen, from 0 to 255. */
	protected double brightness() { return brightness(0.4, 0.4, 0.6, 0.6); }

	/** Average from 0 to 255 of part of the screen, given as fractions of its size. */
	protected double brightness(double left, double top, double right, double bottom) {
		ctx.waitTicks(4);
		AtomicReference<Double> out = new AtomicReference<>();
		ctx.runOnClient(mc -> Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
			long sum = 0;
			int n = 0;
			for (int x = (int) (image.getWidth() * left); x < image.getWidth() * right; x += 4) for (int y = (int) (image.getHeight() * top); y < image.getHeight() * bottom; y += 4, n++) {
				int c = image.getPixel(x, y);
				sum += (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
			}
			out.set(sum / 3.0 / n);
			image.close();
		}));
		ctx.waitFor(mc -> out.get() != null);
		return out.get();
	}

	protected void choose(String module, String setting, String option) {
		ctx.runOnClient(mc -> { Setting.Choice c = setting(module, setting); while (!c.is(option)) c.step(1); });
	}

	/** Which part to run: 1, 2 or 3, or all without the property. */
	protected static boolean skips(int part) { return !System.getProperty("rift.test.part", "" + part).equals("" + part); }

	protected void finish() { if (!failures.isEmpty()) throw new AssertionError(String.join("; ", failures)); }

	/** Average colour of part of the screen, as red, green and blue from 0 to 255. */
	protected double[] color(double left, double top, double right, double bottom) {
		ctx.waitTicks(4);
		AtomicReference<double[]> out = new AtomicReference<>();
		ctx.runOnClient(mc -> Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
			double[] sum = new double[3];
			int n = 0;
			for (int x = (int) (image.getWidth() * left); x < image.getWidth() * right; x++) for (int y = (int) (image.getHeight() * top); y < image.getHeight() * bottom; y++, n++)
				for (int c = 0; c < 3; c++) sum[c] += image.getPixel(x, y) >> 16 - 8 * c & 255;
			for (int c = 0; c < 3; c++) sum[c] /= n;
			out.set(sum);
			image.close();
		}));
		ctx.waitFor(mc -> out.get() != null);
		return out.get();
	}
}
