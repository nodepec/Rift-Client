package dev.rift.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.rift.Config;
import dev.rift.Profiles;
import dev.rift.gui.ClickGui;
import dev.rift.gui.Hud;
import dev.rift.gui.HudEditor;
import dev.rift.module.Guides;
import dev.rift.module.HudModule;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.NumberSetting;
import dev.rift.module.Setting;
import dev.rift.module.Utility;
import dev.rift.module.Worlds;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.MixinEnvironment;

@SuppressWarnings("UnstableApiUsage")
public final class RiftTest implements FabricClientGameTest {
	private final List<String> failures = new ArrayList<>();
	private ClientGameTestContext ctx;
	private TestServerContext server;

	private void check(String what, boolean ok, Object detail) {
		System.out.println("[RIFT-TEST] " + (ok ? "PASS " : "FAIL ") + what + ": " + detail);
		if (!ok) failures.add(what + ": " + detail);
	}

	private static Module module(String name) {
		return Modules.ALL.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
	}

	@SuppressWarnings("unchecked")
	private static <S extends Setting> S setting(String module, String name) {
		return (S) module(module).settings().stream().filter(s -> s.name.equals(name)).findFirst().orElseThrow();
	}

	private void set(boolean on, String... names) {
		ctx.runOnClient(mc -> { for (String n : names) module(n).enabled = on; });
		ctx.waitTicks(2);
	}

	private Vec3 pos() { return ctx.computeOnClient(mc -> mc.player.position()); }
	private Vec3 camera() { return ctx.computeOnClient(mc -> mc.gameRenderer.getMainCamera().position()); }
	private List<String> lines() { return ctx.computeOnClient(mc -> Hud.lines()); }

	@SuppressWarnings("unchecked")
	private List<String> chat() {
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
	private void photo(String name) {
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), 1, m -> {}));
		ctx.waitTicks(5);
	}

	private void tp(String where) {
		server.runCommand("tp @p " + where);
		ctx.waitTicks(5);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		ctx = context;
		context.runOnClient(mc -> MixinEnvironment.getCurrentEnvironment().audit());
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			try {
				config();
				profiles();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			server = world.getServer();
			server.runCommand("gamemode survival @p");
			server.runCommand("difficulty peaceful");
			world.getClientWorld().waitForChunksRender();
			hud();
			keys();
			visuals(world);
			esp();
			guides();
			inventory();
			gui();
			worldChange(world);
			ctx.runOnClient(mc -> Modules.ALL.forEach(m -> m.enabled = false));
			ctx.waitTicks(2);
			check("All modules stop", Modules.ALL.stream().noneMatch(m -> m.isActive() && !m.alwaysOn), "none active");
		}
		if (!failures.isEmpty()) throw new AssertionError(String.join("; ", failures));
	}

	private static void reload(String detectlab, String rift) throws IOException {
		Path old = Config.FILE.resolveSibling("detectlab.json");
		Files.deleteIfExists(old);
		Files.deleteIfExists(Config.FILE);
		if (detectlab != null) Files.writeString(old, detectlab);
		if (rift != null) Files.writeString(Config.FILE, rift);
		Config.load();
	}

	private void config() throws IOException {
		JsonObject defaults = Config.settings();
		String old = """
			{"allowedServers": ["Test.Example.com"],
			 "modules": {"BlockOutline": {"enabled": true, "key": 75, "settings": {"Red": 10, "Green": 200, "Blue": 255}},
				"Zoom": {"enabled": false, "key": -1, "settings": {"Factor": 6}}},
			 "windows": {"HUD": [12, 34]},
			 "waypoints": {"Play.Example.COM:25565|minecraft:overworld": [{"name": "Base", "x": 1, "y": 70, "z": -3}],
				"world:My World|minecraft:overworld": [{"name": "Hut", "x": 5, "y": 64, "z": 5}]}}""";
		reload(old, null);
		check("Old settings come over", setting("BlockOutline", "Colour").toJson().getAsString().equals("#0AC8FF") && module("BlockOutline").key == 75
			&& !module("BlockOutline").hold && Modules.ZOOM.hold && ((NumberSetting) setting("Zoom", "Factor")).get() == 6 && Config.windows.get("HUD")[1] == 34, "colour, key, factor and window");
		check("Old waypoints come over", Config.waypoints.get("play.example.com|minecraft:overworld").getFirst().name().equals("Base")
			&& Config.oldWaypointKeys.contains("world:My World|minecraft:overworld"), Config.waypoints.keySet());
		check("Old file untouched", Files.readString(Config.FILE.resolveSibling("detectlab.json")).equals(old), "same text");

		reload(null, "{ \"version\": 3, oops");
		module("Clock").enabled = true;
		Config.save();
		check("Broken file is kept", Files.readString(Config.FILE).contains("oops") && Config.problem != null, Config.problem);

		reload(null, """
			{"version": 3, "modules": {"Zoom": {"enabled": "yes", "settings": {"Factor": 9999, "Smooth": 3}},
				"Interface": {"settings": {"Theme": "Nope"}}, "Gone": {"enabled": true}}, "hud": {"FPS": [1, 2]}, "windows": {"HUD": "x"}}""");
		check("Bad values are ignored", ((NumberSetting) setting("Zoom", "Factor")).get() == 10 && ((Setting.Toggle) setting("Zoom", "Smooth")).on()
			&& Modules.INTERFACE.theme.is("Rose") && ((HudModule) module("FPS")).place == null, "clamped, or left as they were");

		reload(null, null);
		Config.applySettings(defaults);
		Config.waypoints.clear();
		Config.oldWaypointKeys.clear();
		Config.save();
		JsonObject saved = JsonParser.parseString(Files.readString(Config.FILE)).getAsJsonObject();
		check("Server names", Worlds.server("Play.Example.COM:25565").equals("play.example.com") && Worlds.server("a.b:25570").equals("a.b:25570"), "one spelling each");
		check("Saved file reads back", saved.getAsJsonObject("modules").equals(defaults.getAsJsonObject("modules")), "same modules");
	}

	private void profiles() {
		NumberSetting factor = setting("Zoom", "Factor");
		factor.set(7);
		check("Profile save", Profiles.save("Test one").startsWith("Saved") && Profiles.names().equals(List.of("Test one")), Profiles.names());
		factor.set(3);
		Profiles.load("Test one");
		check("Profile load", factor.get() == 7, factor.get());
		Profiles.undo();
		check("Profile undo", factor.get() == 3, factor.get());
		check("Profile names stay in the folder", Profiles.save("../evil").startsWith("Profile names") && Profiles.delete("..\\rift").startsWith("No profile"), "refused");
		check("Profile rejects other text", Profiles.importText("hello").startsWith("That is not") && Profiles.importText("{\"modules\":{}}").startsWith("That is not"), "refused");
		JsonObject shared = JsonParser.parseString(Profiles.export()).getAsJsonObject();
		check("Profile keeps places private", !shared.has("waypoints") && !Profiles.export().contains("Centre"), "no waypoints or build centre");
		Profiles.delete("Test one");
		check("Profile delete", Profiles.names().isEmpty(), "gone");
		factor.reset();
	}

	private void hud() {
		ctx.runOnClient(mc -> Modules.ALL.stream().filter(m -> m instanceof HudModule || m.name.matches("BetterTooltips|Chat.*|DeathPoint|DurabilityWarning|JoinNotifier")).forEach(m -> m.enabled = true));
		server.runCommand("item replace entity @p armor.chest with minecraft:diamond_chestplate[damage=500]");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe[damage=240]");
		server.runCommand("item replace entity @p hotbar.1 with minecraft:iron_pickaxe[damage=228]");
		server.runCommand("item replace entity @p hotbar.2 with minecraft:shulker_box[container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}},{slot:13,item:{id:\"minecraft:bread\",count:9}}]]");
		server.runCommand("effect give @p minecraft:speed 90 1");
		tp("0.5 -60 0.5 0 0");
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("wp add Home base"));
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("wp addat 40 -50 60 Far tower"));
		ctx.waitTicks(3);
		tp("0.5 -60 -19.5 -90 0");
		check("Waypoint to the right", lines().contains("→ Home base 20m"), lines());
		tp("0.5 -60 -19.5 0 0");
		check("Waypoint ahead", lines().contains("↑ Home base 20m"), lines());
		for (String start : new String[] {"Speed 2", "Nether 0 -3", "Biome Plains", "Light 0 block, 15 sky", "Day 1,", "Memory", "Speed 0.0"})
			check("HUD " + start, lines().stream().anyMatch(l -> l.startsWith(start)), "listed");
		long worn = chat().stream().filter(l -> l.contains("Iron Pickaxe is about to break")).count();
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
		ctx.waitTicks(3);
		check("Durability warns for the next tool", worn == 1 && chat().stream().filter(l -> l.contains("Iron Pickaxe is about to break")).count() == 2, chat());
		List<String> tip = ctx.computeOnClient(mc -> mc.player.getMainHandItem()
			.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList());
		check("Tooltip", tip.contains("Durability: 22 / 250"), tip);
		check("Shulker preview", ctx.computeOnClient(mc -> mc.player.getInventory().getItem(2).getTooltipImage().isPresent()), "has a picture");
		ctx.runOnClient(mc -> { for (int i = 0; i < 3; i++) mc.gui.getChat().addMessage(Component.literal("same again")); });
		check("Chat stacks and shows the time", chat().getFirst().matches("\\[\\d\\d:\\d\\d] same again \\(x3\\)") && !chat().get(1).contains("same again"), chat().getFirst());
		// Hitboxes left on count as the game's debug screen, which used to hide the HUD.
		ctx.runOnClient(mc -> mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.ALWAYS_ON));
		ctx.waitTicks(3);
		check("HUD shows with hitboxes always on", ctx.computeOnClient(mc -> mc.getDebugOverlay().showDebugScreen() && Hud.showing()), "the game says debug screen, the HUD stays");
		photo("0-hud");
		ctx.runOnClient(mc -> mc.debugEntries.setOverlayVisible(true));
		check("HUD hides behind F3", !ctx.computeOnClient(mc -> Hud.showing()), "hidden");
		ctx.runOnClient(mc -> {
			mc.debugEntries.setOverlayVisible(false);
			mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.NEVER);
		});
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitTicks(3);
		ctx.getInput().setCursorPos(816, 808);
		photo("0b-shulker-preview");
		ctx.setScreen(() -> null);
		set(true, "AutoRespawn");
		server.runCommand("kill @p");
		ctx.waitTicks(5);
		check("DeathPoint", ctx.computeOnClient(mc -> Utility.Waypoints.here().stream().anyMatch(w -> w.name().equals("Last death") && w.z() == -20)), "saved where the player died");
		ctx.waitFor(mc -> mc.player != null && !mc.player.isDeadOrDying() && mc.screen == null);
		check("AutoRespawn", true, "respawned without a click");
		ctx.waitTicks(10);
		check("TPS", lines().stream().anyMatch(l -> l.matches("TPS [\\d.]+")), lines().stream().filter(l -> l.startsWith("TPS")).toList());
		ctx.runOnClient(mc -> Modules.ALL.forEach(m -> m.enabled = List.of("FPS", "Coordinates", "ModuleList").contains(m.name)));
	}

	private void keys() {
		ctx.runOnClient(mc -> {
			module("Zoom").key = InputConstants.KEY_F9; // not used by any mod this is tested with
			module("Clock").key = InputConstants.KEY_F10;
		});
		ctx.getInput().holdKey(InputConstants.KEY_F9);
		ctx.waitTicks(3);
		boolean on = Modules.ZOOM.isActive(), chosen = Modules.ZOOM.savedEnabled();
		ctx.waitTicks(20);
		float near = Modules.ZOOM.apply(70);
		ctx.getInput().scroll(3);
		ctx.waitTicks(20);
		float nearer = Modules.ZOOM.apply(70);
		ctx.getInput().releaseKey(InputConstants.KEY_F9);
		ctx.waitTicks(20);
		check("Hold key", on && !chosen && !Modules.ZOOM.isActive(), "on while held, and not saved as on");
		check("Zoom eases and scrolls", Math.abs(near - 17.5) < 0.5 && nearer < near - 0.5 && Math.abs(Modules.ZOOM.apply(70) - 70) < 0.5, near + " then " + nearer);
		ctx.getInput().pressKey(InputConstants.KEY_F10);
		boolean first = module("Clock").enabled;
		ctx.getInput().pressKey(InputConstants.KEY_F10);
		check("Toggle key", first && !module("Clock").enabled, "on, then off");
		ctx.runOnClient(mc -> module("Zoom").key = module("Clock").key = -1);
		Module m = module("NoWeather");
		set(true, "NoWeather");
		ctx.runOnClient(mc -> m.guarded(() -> { throw new IllegalStateException("made up for the test"); }));
		check("A failing module is switched off", !m.enabled && !m.isActive() && chat().getFirst().contains("NoWeather hit a problem"), chat().getFirst());
	}

	private void visuals(TestSingleplayerContext world) {
		server.runCommand("gamemode creative @p");
		server.runCommand("fill -6 -60 8 6 -52 14 minecraft:stone");
		server.runCommand("setblock -2 -58 10 minecraft:diamond_ore");
		server.runCommand("setblock 2 -57 11 minecraft:gold_ore");
		server.runCommand("summon minecraft:cow 0 -60 17 {NoAI:1b}");
		server.runCommand("summon minecraft:armor_stand 1 -60 4");
		server.runCommand("time set midnight");
		server.runCommand("weather rain");
		tp("0.5 -60 0.5 0 0");
		world.getClientWorld().waitForChunksRender();
		ctx.waitTicks(40);
		double dark = brightness();
		set(true, "Fullbright");
		double lit = brightness();
		set(false, "Fullbright");
		double again = brightness();
		check("Fullbright at once", lit > dark * 1.5 && again < lit / 1.5, String.format("%.0f, on %.0f, off %.0f", dark, lit, again));
		set(true, "Fullbright", "ESP", "NoWeather", "XRay");
		ctx.runOnClient(mc -> ((Setting.Toggle) setting("XRay", "Gold")).set(false));
		ctx.waitTicks(3);
		world.getClientWorld().waitForChunksRender();
		ctx.waitTicks(40); // new chunks fade in
		photo("1-xray-esp-no-gold");
		double ore = brightness(0.57, 0.41, 0.6, 0.46);
		check("XRay ores are bright", ore > 60, String.format("%.0f", ore));
		check("XRay is used by the renderer", Modules.XRAY.asked(), "it asked what to hide");
		ctx.runOnClient(mc -> ((Setting.Toggle) setting("XRay", "Gold")).reset());
		server.runCommand("weather clear");
		set(false, "XRay");
		world.getClientWorld().waitForChunksRender();
		server.runCommand("setblock 0 -60 2 minecraft:stone");
		tp("0.5 -60 0 0 25");
		Vec3 body = pos();
		set(true, "Freecam");
		ctx.waitTicks(2);
		ctx.getInput().holdKeyFor(o -> o.keyDown, 12);
		ctx.getInput().holdKeyFor(o -> o.keyJump, 6);
		ctx.getInput().holdKeyFor(o -> o.keyAttack, 4);
		ctx.waitTicks(3);
		check("Freecam", pos().distanceTo(body) < 0.01 && camera().distanceTo(body) > 5, "camera moved " + (int) camera().distanceTo(body) + " blocks, body still");
		check("Freecam blocks clicks", !server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, -60, 2)).isAir()), "the block in front of the body is still there");
		photo("2-freecam");
		double speed = ((NumberSetting) setting("Freecam", "Speed")).get();
		ctx.getInput().scroll(1);
		ctx.waitTicks(2);
		check("Freecam scroll", ((NumberSetting) setting("Freecam", "Speed")).get() > speed, "faster");
		ctx.runOnClient(mc -> setting("Freecam", "Speed").reset());
		tp("40.5 -60 0 0 25");
		check("Freecam stops after a teleport", !Modules.FREECAM.isActive(), "back in the body");
		tp("0.5 -60 0 0 25");
		set(false, "Freecam", "Fullbright", "ESP");
		ctx.getInput().holdKeyFor(o -> o.keyAttack, 4);
		ctx.waitTicks(3);
		check("The same click works without Freecam", server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, -60, 2)).isAir()), "so the check above means something");
		server.runCommand("setblock 0 -60 2 minecraft:stone");

		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		tp("0.5 -60 0.5 0 0");
		double vanilla = camera().distanceTo(pos().add(0, 1.62, 0));
		set(true, "CameraDistance");
		double far = camera().distanceTo(pos().add(0, 1.62, 0));
		check("CameraDistance", Math.abs(vanilla - 4) < 0.5 && Math.abs(far - 8) < 0.5, vanilla + " to " + far);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

		server.runCommand("item replace entity @p armor.head with minecraft:carved_pumpkin");
		ctx.waitTicks(3);
		ctx.takeScreenshot("3-pumpkin");
		set(true, "NoRender");
		ctx.takeScreenshot("4-no-pumpkin");
		server.runCommand("item replace entity @p armor.head with minecraft:air");

		ctx.runOnClient(mc -> ((NumberSetting) setting("BlockOutline", "Fill")).set(40));
		set(true, "TimeChanger", "BlockOutline", "HandView", "NoFireOverlay", "NoHurtCam");
		server.runCommand("gamemode survival @p");
		ctx.waitFor(mc -> mc.level.getRainLevel(1) == 0); // rain would put the fire out
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe");
		server.runCommand("effect give @p minecraft:fire_resistance 30");
		tp("0.5 -60 0 0 25");
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().igniteForSeconds(10));
		ctx.waitTicks(10);
		check("TimeChanger", ctx.computeOnClient(mc -> mc.level.getDayTime()) == 6000
			&& server.computeOnServer(s -> s.overworld().getDayTime()) != 6000, "client noon, server unchanged");
		boolean[] still = new boolean[2];
		set(false, "NoHurtCam");
		server.runCommand("effect clear @p");
		server.runCommand("damage @p 1");
		ctx.waitTicks(2);
		still[0] = hurtTilt();
		ctx.runOnClient(mc -> module("NoHurtCam").enabled = true);
		ctx.waitTick();
		still[1] = hurtTilt();
		check("NoHurtCam", still[0] && !still[1], "the view tilts without it, and not with it");
		server.runCommand("effect give @p minecraft:fire_resistance 30");
		check("Player burning", ctx.computeOnClient(mc -> mc.player.isOnFire()), "so the hidden overlay is a real test");
		photo("5-time-outline-hand-nofire");
		set(false, "NoFireOverlay", "HandView", "BlockOutline", "CameraDistance", "NoRender", "NoHurtCam");
		ctx.takeScreenshot("6-same-without");
		int before = shots();
		ctx.runOnClient(mc -> module("CleanScreenshot").toggle());
		ctx.waitTicks(20);
		check("CleanScreenshot", !module("CleanScreenshot").enabled && !ctx.computeOnClient(mc -> mc.options.hideGui) && shots() == before + 1, "one picture, HUD back");
	}

	private boolean hurtTilt() {
		return ctx.computeOnClient(mc -> {
			try {
				var bob = net.minecraft.client.renderer.GameRenderer.class.getDeclaredMethod("bobHurt", PoseStack.class, float.class);
				bob.setAccessible(true);
				PoseStack pose = new PoseStack();
				bob.invoke(mc.gameRenderer, pose, 0.5f);
				return !pose.last().pose().equals(new org.joml.Matrix4f(), 1e-5f);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** Of the middle of the screen, from 0 to 255. */
	private double brightness() { return brightness(0.4, 0.4, 0.6, 0.6); }

	/** Average from 0 to 255 of part of the screen, given as fractions of its size. */
	private double brightness(double left, double top, double right, double bottom) {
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

	private List<String> marked() {
		ctx.waitTicks(12);
		return ctx.computeOnClient(mc -> Modules.ESP.marked());
	}

	private void choose(String module, String setting, String option) {
		ctx.runOnClient(mc -> { Setting.Choice c = setting(module, setting); while (!c.is(option)) c.step(1); });
	}

	private void esp() {
		server.runCommand("gamemode creative @p");
		server.runCommand("difficulty easy");
		server.runCommand("time set midnight");
		tp("-99.5 -60 0.5 0 0");
		server.runCommand("fill -104 -60 6 -101 -57 6 minecraft:stone");
		server.runCommand("summon minecraft:cow -102 -60 9 {NoAI:1b}");
		server.runCommand("summon minecraft:zombie -98 -60 6 {NoAI:1b,PersistenceRequired:1b,Health:8f}");
		server.runCommand("summon minecraft:wolf -96 -60 5 {NoAI:1b}");
		server.runCommand("summon minecraft:pig -97 -60 5 {NoAI:1b,active_effects:[{id:\"minecraft:invisibility\",duration:-1,show_particles:0b}]}");
		server.runCommand("summon minecraft:item -99.5 -60 4 {PickupDelay:32767,Item:{id:\"minecraft:diamond\",count:5}}");
		server.runCommand("setblock -106 -60 8 minecraft:chest[type=left,facing=north]");
		server.runCommand("setblock -105 -60 8 minecraft:chest[type=right,facing=north]");
		server.runCommand("setblock -94 -60 8 minecraft:ender_chest");
		set(true, "ESP", "Fullbright");
		List<String> now = marked();
		check("ESP marks creatures", now.containsAll(List.of("Zombie", "Cow", "Wolf")) && !now.contains("Pig") && !now.contains("Chest") && !now.contains("Diamond x5"), now);
		photo("e1-outline");
		ctx.runOnClient(mc -> { for (String n : new String[] {"Items", "Chests", "Ender chests"}) ((Setting.Toggle) setting("ESP", n)).set(true); });
		now = marked();
		check("ESP marks items and storage", now.contains("Diamond x5") && now.contains("Ender Chest") && now.stream().filter("Chest"::equals).count() == 1, now);
		choose("ESP", "Style", "Box");
		choose("ESP", "Health", "Bar");
		photo("e2-box");
		choose("ESP", "Style", "Corners");
		choose("ESP", "Colour by", "Distance");
		photo("e3-corners");
		choose("ESP", "Style", "Flat");
		choose("ESP", "Colour by", "Health");
		choose("ESP", "Health", "Number");
		photo("e4-flat");
		choose("ESP", "Show", "Only in view");
		now = marked();
		check("ESP only in view", now.contains("Zombie") && now.contains("Ender Chest") && !now.contains("Cow"), now);
		choose("ESP", "Show", "Only hidden");
		now = marked();
		check("ESP only hidden", !now.contains("Zombie") && now.contains("Cow"), now);
		choose("ESP", "Show", "Through walls");
		choose("ESP", "Filter", "Only listed");
		Setting.Names mobs = setting("ESP", "Mobs");
		ctx.runOnClient(mc -> mobs.set("zombie, Iron Golem, banana"));
		now = marked();
		check("ESP filter", now.contains("Zombie") && !now.contains("Cow") && !now.contains("Wolf") && mobs.unknown().equals(List.of("banana")) && mobs.ids().size() == 2, now + ", not known " + mobs.unknown());
		choose("ESP", "Filter", "Not listed");
		ctx.runOnClient(mc -> ((NumberSetting) setting("ESP", "Range")).set(8));
		now = marked();
		check("ESP range", !now.contains("Zombie") && !now.contains("Cow") && now.contains("Wolf") && now.contains("Diamond x5"), now);
		ctx.runOnClient(mc -> module("ESP").settings().forEach(Setting::reset));
		set(false, "ESP", "Fullbright");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("difficulty peaceful");
		tp("0.5 -60 0.5 0 0");
		ctx.waitTicks(20);
	}

	private int shots() {
		return ctx.computeOnClient(mc -> {
			String[] all = new java.io.File(mc.gameDirectory, "screenshots").list((d, n) -> n.matches("\\d{4}-.*\\.png"));
			return all == null ? 0 : all.length;
		});
	}

	private void guides() {
		server.runCommand("gamemode creative @p");
		server.runCommand("effect clear @p");
		// A dark room to the left, a torch to the right.
		server.runCommand("fill 20 -61 20 28 -55 28 minecraft:stone hollow");
		server.runCommand("fill 20 -60 20 23 -56 28 minecraft:air");
		tp("24.5 -60 24.5 0 30");
		ctx.waitTicks(20);
		set(true, "LightLevels");
		Guides.LightLevels light = (Guides.LightLevels) module("LightLevels");
		int dark = light.count(true), night = light.count(false);
		server.runCommand("setblock 25 -60 26 minecraft:torch");
		ctx.waitTicks(25);
		check("LightLevels", dark > 0 && night > 0 && light.count(true) < dark, dark + " dark, " + night + " night only, " + light.count(true) + " dark after a torch");
		tp("19.5 -60 14.5 0 25");
		ctx.takeScreenshot("7-light-levels");
		set(false, "LightLevels");

		tp("0.5 -60 -30.5 0 35");
		set(true, "BuildGuide");
		Guides.BuildGuide guide = (Guides.BuildGuide) module("BuildGuide");
		ctx.waitTicks(2);
		int drawn = guide.drawn();
		server.runCommand("setblock 6 -60 -31 minecraft:stone");
		ctx.waitTicks(5);
		check("BuildGuide", drawn == guide.size() && drawn > 20 && guide.drawn() == drawn - 1, drawn + " blocks, one fewer once placed");
		tp("0.5 -52 -44.5 0 40");
		ctx.takeScreenshot("8-build-guide");
		ctx.runOnClient(mc -> ((Setting.Choice) setting("BuildGuide", "Shape")).step(2));
		ctx.waitTicks(3);
		ctx.takeScreenshot("9-build-guide-sphere");
		ctx.runOnClient(mc -> ((Setting.Choice) setting("BuildGuide", "Shape")).reset());
		set(false, "BuildGuide");
	}

	private void inventory() {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with minecraft:dirt");
		server.runCommand("item replace entity @p hotbar.3 with minecraft:wooden_shovel");
		server.runCommand("item replace entity @p hotbar.5 with minecraft:diamond_pickaxe");
		server.runCommand("setblock 0 -60 2 minecraft:obsidian");
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		tp("0.5 -60 0 0 25");
		set(true, "AutoTool", "InventorySort");
		ctx.getInput().holdKey(o -> o.keyAttack);
		ctx.waitTicks(5);
		int mining = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		ctx.getInput().releaseKey(o -> o.keyAttack);
		ctx.waitTicks(3);
		int after = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		check("AutoTool", mining == 5 && after == 0, "slot " + mining + " while mining, back to " + after);

		server.runCommand("setblock 0 -60 2 minecraft:chest");
		String[] items = {"3 dirt 10", "7 diamond 3", "8 dirt 60", "12 iron_sword 1", "20 diamond 64", "26 apple 5", "0 bread 2", "15 apple 1"};
		for (String i : items) {
			String[] p = i.split(" ");
			server.runCommand("item replace block 0 -60 2 container." + p[0] + " with minecraft:" + p[1] + " " + p[2]);
		}
		tp("0.5 -60 0 0 25");
		ctx.getInput().holdKeyFor(o -> o.keyUse, 2);
		ctx.waitForScreen(ContainerScreen.class);
		ctx.getInput().setCursorPos(960, 440);
		ctx.waitTicks(5);
		ctx.getInput().pressKey(InputConstants.KEY_R);
		ctx.waitTicks(40);
		List<String> chest = server.computeOnServer(s -> {
			var c = (net.minecraft.world.Container) s.overworld().getBlockEntity(new BlockPos(0, -60, 2));
			List<String> out = new ArrayList<>();
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack k = c.getItem(i);
				out.add(k.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(k.getItem()).getPath() + " " + k.getCount());
			}
			return out;
		});
		List<String> full = chest.stream().filter(s -> !s.isEmpty()).toList();
		check("InventorySort", !Modules.SORT.sorting() && full.equals(chest.subList(0, full.size())) && full.size() == 7
			&& full.containsAll(List.of("dirt 64", "dirt 6", "diamond 64", "diamond 3", "apple 6", "bread 2", "iron_sword 1")), full);
		ctx.takeScreenshot("10-sorted");
		ctx.setScreen(() -> null);
		server.runCommand("setblock 0 -60 2 minecraft:air");
		server.runCommand("setblock 0 -60 2 minecraft:chest{CustomName:\"Shop\",Items:[{Slot:5b,id:\"minecraft:dirt\",count:1}]}");
		ctx.waitTicks(3);
		ctx.getInput().holdKeyFor(o -> o.keyUse, 2);
		ctx.waitForScreen(ContainerScreen.class);
		ctx.getInput().setCursorPos(960, 440);
		ctx.waitTicks(3);
		ctx.getInput().pressKey(InputConstants.KEY_R);
		ctx.waitTicks(10);
		check("InventorySort leaves server menus alone", ctx.computeOnClient(mc -> mc.player.containerMenu.getSlot(5).hasItem()) && chat().getFirst().contains("Not sorted"), chat().getFirst());
		ctx.setScreen(() -> null);
		set(false, "AutoTool", "InventorySort");
	}

	/** The middle of a row, in pixels. Windows are 118 wide with gaps of 4, centred, from y 54, at 2 pixels a unit. */
	private void click(int window, int row, int button) {
		ctx.getInput().setCursorPos((238 + window * 122 + 40) * 2, (54 + 13 + row * 12 + 6) * 2);
		ctx.waitTick();
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(2);
	}

	private void gui() {
		ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
		ctx.waitForScreen(ClickGui.class);
		click(0, 14, 0);
		check("GUI click", module("Zoom").enabled, "clicking Zoom turned it on");
		click(0, 14, 2);
		check("GUI favourite", module("Zoom").favorite, "middle click starred Zoom");
		click(0, 0, 1);
		click(3, 0, 1);
		click(3, 1, 0);
		check("GUI choice", Modules.INTERFACE.theme.is("Ocean"), Modules.INTERFACE.theme.get());
		ctx.takeScreenshot("11-gui-ocean");
		// Zoom is first now: factor, three toggles, then its key.
		click(0, 5, 0);
		ctx.getInput().pressKey(InputConstants.KEY_E);
		ctx.waitTicks(2);
		List<String> clashes = ctx.computeOnClient(mc -> Modules.usersOf(InputConstants.KEY_E, module("Zoom")));
		check("GUI bind", module("Zoom").key == InputConstants.KEY_E && !clashes.isEmpty(), "bound to E, which clashes with " + clashes);
		ctx.runOnClient(mc -> { while (!Modules.INTERFACE.theme.is("High contrast")) Modules.INTERFACE.theme.step(1); });
		ctx.waitTicks(2);
		ctx.takeScreenshot("12-gui-high-contrast");
		ctx.runOnClient(mc -> {
			module("Zoom").key = -1;
			module("Zoom").favorite = module("Zoom").enabled = false;
			Modules.INTERFACE.theme.reset();
		});
		// ESP is fourth: open it, its filter group, then type into the list.
		click(0, 3, 1);
		click(0, 6, 0);
		click(0, 8, 0);
		ctx.getInput().typeChars("zombie, bat");
		ctx.waitTicks(2);
		check("GUI typed list", ((Setting.Names) setting("ESP", "Mobs")).ids().size() == 2, ((Setting.Names) setting("ESP", "Mobs")).text());
		ctx.takeScreenshot("12b-gui-esp");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		click(0, 6, 0);
		click(0, 3, 1);
		ctx.runOnClient(mc -> setting("ESP", "Mobs").reset());
		ctx.getInput().typeChars("spawn");
		ctx.waitTicks(2);
		ctx.takeScreenshot("13-gui-search");
		ctx.setScreen(HudEditor::new);
		ctx.waitTicks(2);
		// The text starts beside the minimap if there is one.
		ctx.getInput().setCursorPos(FabricLoader.getInstance().isModLoaded("xaerominimap") ? 347 : 40, 32);
		ctx.waitTick();
		ctx.getInput().holdMouse(0);
		ctx.waitTick();
		ctx.getInput().setCursorPos(1880, 1060);
		ctx.waitTicks(2);
		ctx.takeScreenshot("14-hud-editor");
		ctx.getInput().releaseMouse(0);
		ctx.waitTicks(2);
		HudModule coords = (HudModule) module("Coordinates");
		check("HUD editor", coords.place != null && coords.place[0] == 2 && coords.place[1] == 2, java.util.Arrays.toString(coords.place));
		ctx.getInput().pressMouse(1);
		ctx.waitTicks(2);
		check("HUD reset", coords.place == null, "right click put it back");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	private void worldChange(TestSingleplayerContext world) {
		set(true, "Freecam", "LightLevels", "Waypoints");
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("wp add Before"));
		server.runCommand("execute in minecraft:the_nether run tp @p 0 100 0");
		ctx.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.NETHER && mc.screen == null, 400);
		ctx.waitTicks(10);
		check("Dimension change", !Modules.FREECAM.isActive() && module("LightLevels").isActive() && camera().distanceTo(pos()) < 3
			&& lines().stream().noneMatch(l -> l.contains("Before")), "Freecam stopped, others carried on, waypoints are per dimension");
		String old = "world:" + server.computeOnServer(s -> s.getWorldData().getLevelName()) + "|minecraft:overworld";
		ctx.runOnClient(mc -> {
			Config.waypoints.computeIfAbsent(old, k -> new ArrayList<>()).add(new Config.Waypoint("Old hut", 1, 64, 1, 0));
			Config.oldWaypointKeys.add(old);
		});
		server.runCommand("execute in minecraft:overworld run tp @p 0 -60 0");
		ctx.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.OVERWORLD && mc.screen == null, 400);
		ctx.waitTicks(10);
		check("Old single-player waypoints move in", lines().stream().anyMatch(l -> l.contains("Old hut")) && lines().stream().anyMatch(l -> l.contains("Before"))
			&& !Config.oldWaypointKeys.contains(old), "beside the ones already there");
	}
}
