package dev.rift.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.RiftClient;
import dev.rift.gui.Hud;
import dev.rift.module.Module.Category;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class Modules {
	public static final ClientModules.Interface INTERFACE = new ClientModules.Interface();

	public static final Visual.BlockOutline BLOCK_OUTLINE = new Visual.BlockOutline();
	public static final Visual.CameraDistance CAMERA_DISTANCE = new Visual.CameraDistance();
	public static final Esp ESP = new Esp();
	public static final Visual.Freecam FREECAM = new Visual.Freecam();
	public static final Visual.Fullbright FULLBRIGHT = new Visual.Fullbright();
	public static final Visual.HandView HAND_VIEW = new Visual.HandView();
	public static final Module NO_FIRE = simple("NoFireOverlay", Category.RENDER, "Hides the flames on screen when burning");
	public static final Module NO_HURT_CAM = simple("NoHurtCam", Category.RENDER, "Stops the camera shaking when hurt");
	public static final Visual.NoRender NO_RENDER = new Visual.NoRender();
	public static final Module NO_WEATHER = simple("NoWeather", Category.WORLD, "Hides rain and snow");
	public static final Visual.FreeLook FREE_LOOK = new Visual.FreeLook();
	public static final Visual.Crosshair CROSSHAIR = new Visual.Crosshair();
	public static final Module ITEM_PHYSICS = simple("ItemPhysics", Category.RENDER, "Dropped items tumble and lie on the ground");
	public static final Visual.TimeChanger TIME = new Visual.TimeChanger();
	public static final Visual.XRay XRAY = new Visual.XRay();
	public static final Visual.Zoom ZOOM = new Visual.Zoom();

	public static final Scene.Ambience AMBIENCE = new Scene.Ambience();
	public static final Scene.WeatherChanger WEATHER = new Scene.WeatherChanger();

	public static final Tweaks.ToolSaver TOOL_SAVER = new Tweaks.ToolSaver();
	public static final Tweaks.ItemHighlight ITEM_HIGHLIGHT = new Tweaks.ItemHighlight();
	public static final Tweaks.SoundFilter SOUND_FILTER = new Tweaks.SoundFilter();
	public static final Tweaks.BetterTab BETTER_TAB = new Tweaks.BetterTab();
	public static final Tweaks.Reconnect RECONNECT = new Tweaks.Reconnect();
	public static final Chat.BetterChat BETTER_CHAT = new Chat.BetterChat();
	public static final Chat.NameProtect NAME_PROTECT = new Chat.NameProtect();

	public static final HudModules.Tps TPS = new HudModules.Tps();

	public static final Utility.Tooltips TOOLTIPS = new Utility.Tooltips();
	public static final Module CHAT_STACK = simple("ChatStacking", Category.CHAT, "Joins repeated chat messages into one line with a count");
	public static final Utility.ChatTimestamps CHAT_TIME = new Utility.ChatTimestamps();
	public static final Automation.InventorySort SORT = new Automation.InventorySort();
	public static final Utility.Waypoints WAYPOINTS = new Utility.Waypoints();

	/** In the order the menu shows them. HUD modules without a place of their own stack in this order too. */
	public static final List<Module> ALL = List.of(
		BLOCK_OUTLINE, CAMERA_DISTANCE, CROSSHAIR, ESP, FREECAM, FREE_LOOK, FULLBRIGHT, HAND_VIEW, ITEM_PHYSICS, NO_FIRE, NO_HURT_CAM, NO_RENDER, XRAY, ZOOM,

		AMBIENCE, new BlockFinder(), new Guides.Breadcrumbs(), new Guides.BreakProgress(), new Guides.BuildGuide(), new Guides.LightLevels(), new Guides.Measure(),
		NO_WEATHER, TIME, WEATHER,

		HudModules.text("FPS", "Shows frames per second", true, (p, out) -> out.add("FPS " + Minecraft.getInstance().getFps())),
		new HudModules.Performance(),
		HudModules.text("Ping", "Shows your latency", false, HudModules::ping, "Ping 24 ms"), TPS,
		new HudModules.Clock(), HudModules.text("GameTime", "Shows the day and the time in the world", false, HudModules::gameTime),
		new HudModules.Coordinates(), HudModules.text("Direction", "Shows the way you face", false, HudModules::direction),
		HudModules.text("Biome", "Shows the biome you are in", false, HudModules::biome, "Biome Plains"),
		HudModules.text("Light", "Shows the light where you stand", false, HudModules::light),
		HudModules.text("Speed", "Shows how fast you are moving", false, HudModules::speed),
		HudModules.text("LookingAt", "Names what you point at", false, HudModules::lookingAt, "Looking at Oak Log"),
		HudModules.text("Rotation", "Shows the exact angles you face", false, (p, out) -> out.add(String.format(Locale.ROOT, "Yaw %.1f, pitch %.1f", Mth.wrapDegrees(p.getYRot()), p.getXRot()))),
		HudModules.text("Dimension", "Shows the dimension you are in", false, (p, out) -> out.add("In " + dimension(p.level().dimension().identifier().getPath()))),
		new HudExtras.Server(), new HudExtras.Session(), new HudExtras.Flight(), new HudModules.Effects(),
		new HudModules.Armor(), new HudExtras.ItemCounter(), new HudExtras.CustomText(),
		HudModules.text("Watermark", "Shows Rift and its version", false, (p, out) -> out.add("Rift " + RiftClient.VERSION)),
		new HudExtras.Compass(), new HudExtras.InventoryView(), new HudExtras.Keystrokes(), new HudExtras.PlayerModel(), new HudModules.ModuleList(),

		new Automation.AutoRespawn(), new Automation.AutoTool(), BETTER_TAB, TOOLTIPS, new Utility.CleanScreenshot(), new Utility.DeathPoint(), new Utility.DurabilityWarning(),
		SORT, ITEM_HIGHLIGHT, RECONNECT, SOUND_FILTER, TOOL_SAVER, WAYPOINTS,

		BETTER_CHAT, CHAT_STACK, CHAT_TIME, new Utility.JoinNotifier(), NAME_PROTECT,

		INTERFACE, new ClientModules.ProfileList());

	private static ClientLevel level;

	private Modules() {}

	private static Module simple(String name, Category category, String description) { return new Visual.Simple(name, category, description); }

	public static void keyDown(int key) {
		if (key < 0) return;
		for (Module m : ALL) {
			if (m.isActive()) m.guarded(() -> m.onKey(key));
			if (m.key != key || m.alwaysOn) continue;
			m.keyDown();
			// While a key is held you can see for yourself.
			if (!m.hold) Hud.notice(m.name, m.enabled);
		}
	}

	public static void keyUp(int key) {
		for (Module m : ALL) if (m.key == key) m.keyUp();
	}

	private static String dimension(String id) {
		String s = id.replace("the_", "").replace('_', ' ');
		return "the " + Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	public static void tick(Minecraft mc) {
		HudExtras.Session.watch();
		if (mc.level != level) {
			level = mc.level;
			if (level != null) {
				Utility.Waypoints.claimOld();
				for (Module m : ALL) m.worldChanged();
			}
		}
		for (Module m : ALL) {
			// The key was let go where no event reached us, or was changed while down.
			if (m.isHeld() && (mc.screen != null || m.key < 0 || !InputConstants.isKeyDown(mc.getWindow(), m.key))) m.keyUp();
			m.update();
		}
	}

	public static void frame(Vec3 camera, float partial) {
		for (Module m : ALL) m.renderFrame(camera, partial);
	}

	/** Which other keys of this mod or the game use a key, for a warning. */
	public static List<String> usersOf(int key, Object except) {
		if (key < 0) return List.of();
		var out = new java.util.ArrayList<String>();
		for (Module m : ALL) {
			if (m.key == key && m != except) out.add(m.name);
			for (Setting s : m.settings()) if (s instanceof Setting.Key k && k.get() == key && s != except && m != except) out.add(m.name + " " + s.name);
		}
		String name = InputConstants.Type.KEYSYM.getOrCreate(key).getName();
		for (var k : Minecraft.getInstance().options.keyMappings)
			if (k.saveString().equals(name)) out.add(net.minecraft.network.chat.Component.translatable(k.getName()).getString());
		return out;
	}
}
