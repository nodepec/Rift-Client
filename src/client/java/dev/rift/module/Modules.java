package dev.rift.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.Config;
import dev.rift.ServerGuard;
import dev.rift.module.Module.Category;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class Modules {
	public static final ClientModules.Interface INTERFACE = new ClientModules.Interface();

	public static final Visual.BlockOutline BLOCK_OUTLINE = new Visual.BlockOutline();
	public static final Visual.CameraDistance CAMERA_DISTANCE = new Visual.CameraDistance();
	public static final Visual.Esp ESP = new Visual.Esp();
	public static final Visual.Freecam FREECAM = new Visual.Freecam();
	public static final Visual.Fullbright FULLBRIGHT = new Visual.Fullbright();
	public static final Visual.HandView HAND_VIEW = new Visual.HandView();
	public static final Module NO_FIRE = simple("NoFireOverlay", Category.RENDER, "Hides the flames on screen when burning");
	public static final Module NO_HURT_CAM = simple("NoHurtCam", Category.RENDER, "Stops the camera shaking when hurt");
	public static final Visual.NoRender NO_RENDER = new Visual.NoRender();
	public static final Module NO_WEATHER = simple("NoWeather", Category.RENDER, "Hides rain and snow");
	public static final Visual.TimeChanger TIME = new Visual.TimeChanger();
	public static final Visual.XRay XRAY = new Visual.XRay();
	public static final Visual.Zoom ZOOM = new Visual.Zoom();

	public static final HudModules.Tps TPS = new HudModules.Tps();

	public static final Utility.Tooltips TOOLTIPS = new Utility.Tooltips();
	public static final Module CHAT_STACK = simple("ChatStacking", Category.UTILITY, "Joins repeated chat messages into one line with a count");
	public static final Module CHAT_TIME = simple("ChatTimestamps", Category.UTILITY, "Adds the time to chat messages");
	public static final Automation.InventorySort SORT = new Automation.InventorySort();
	public static final Utility.Waypoints WAYPOINTS = new Utility.Waypoints();

	/** In the order the menu shows them. HUD modules without a place of their own stack in this order too. */
	public static final List<Module> ALL = List.of(
		BLOCK_OUTLINE, new Guides.BuildGuide(), CAMERA_DISTANCE, ESP, FREECAM, FULLBRIGHT, HAND_VIEW, new Guides.LightLevels(),
		NO_FIRE, NO_HURT_CAM, NO_RENDER, NO_WEATHER, TIME, XRAY, ZOOM,

		HudModules.text("FPS", "Shows frames per second", true, (p, out) -> out.add("FPS " + Minecraft.getInstance().getFps())),
		new HudModules.Performance(),
		HudModules.text("Ping", "Shows your latency", false, HudModules::ping), TPS,
		new HudModules.Clock(), HudModules.text("GameTime", "Shows the day and the time in the world", false, HudModules::gameTime),
		new HudModules.Coordinates(), HudModules.text("Direction", "Shows the way you face", false, HudModules::direction),
		HudModules.text("Biome", "Shows the biome you are in", false, HudModules::biome),
		HudModules.text("Light", "Shows the light where you stand", false, HudModules::light),
		HudModules.text("Speed", "Shows how fast you are moving", false, HudModules::speed),
		HudModules.text("LookingAt", "Names what you point at", false, HudModules::lookingAt),
		HudModules.text("Effects", "Lists potion effects with time left", false, HudModules::effects),
		new HudModules.Armor(), new HudModules.ModuleList(),

		new Automation.AutoRespawn(), new Automation.AutoTool(), TOOLTIPS, CHAT_STACK, CHAT_TIME, new Utility.CleanScreenshot(),
		new Utility.DeathPoint(), new Utility.DurabilityWarning(), SORT, new Utility.JoinNotifier(), WAYPOINTS,

		INTERFACE, new ClientModules.ProfileList());

	private static ClientLevel level;

	private Modules() {}

	private static Module simple(String name, Category category, String description) { return new Visual.Simple(name, category, description); }

	public static void keyDown(int key) {
		if (key < 0) return;
		for (Module m : ALL) if (m.key == key && !m.alwaysOn) m.keyDown();
	}

	public static void keyUp(int key) {
		for (Module m : ALL) if (m.key == key) m.keyUp();
	}

	public static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			if (level != null) {
				Utility.Waypoints.claimOld();
				for (Module m : ALL) m.worldChanged();
			}
		}
		boolean allowed = ServerGuard.allowed();
		for (Module m : ALL) {
			// The key was let go where no event reached us, or was changed while down.
			if (m.isHeld() && (mc.screen != null || m.key < 0 || !InputConstants.isKeyDown(mc.getWindow(), m.key))) m.keyUp();
			m.update(allowed);
		}
	}

	public static void frame(Vec3 camera) {
		for (Module m : ALL) m.renderFrame(camera);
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
