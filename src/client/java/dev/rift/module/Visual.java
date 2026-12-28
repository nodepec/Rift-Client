package dev.rift.module;

import dev.rift.mixin.LightTextureAccess;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Modules that change only what is drawn on this screen. They send nothing to the server. */
public final class Visual {
	private Visual() {}

	/** Occlusion culling hides caves from a camera inside rock, so it is off for these two. */
	private static void updateCulling() {
		Module.MC.smartCull = !(Modules.XRAY.isActive() || Modules.FREECAM.isActive());
	}

	/** Some mods skip light updates when nothing they know of has changed, so ask for one. */
	private static void relight() { ((LightTextureAccess) Module.MC.gameRenderer.lightTexture()).rift$update(true); }

	/** On or off only: the work is in a mixin. */
	public static final class Simple extends Module {
		Simple(String name, Category category, String description) { super(name, category, description); }
	}

	public static final class Fullbright extends Module {
		private final NumberSetting strength = number("Strength", "How far dark places are brightened, in percent", 100, 10, 100, 5);
		Fullbright() { super("Fullbright", Category.RENDER, "Lights dark places"); }
		@Override protected void onStart() { relight(); }
		@Override protected void onStop() { relight(); }
		@Override protected void onSettingChanged() { if (isActive()) relight(); }
		/** 0 to 1. XRay needs it all, as buried ores have no light. */
		public float amount() { return Modules.XRAY.isActive() ? 1 : isActive() ? (float) strength.get() / 100 : 0; }
	}

	public static final class Zoom extends Module {
		private final NumberSetting factor = number("Factor", "How many times closer", 4, 1.5, 10, 0.5);
		private final Setting.Toggle smooth = toggle("Smooth", "Eases in and out", true), scroll = toggle("Scroll to adjust", "The mouse wheel changes the zoom while it is on", true),
			slow = toggle("Slow mouse", "Turns more slowly to match", true);
		private double current = 1, extra = 1;
		private long last;
		Zoom() { super("Zoom", Category.RENDER, "Narrows the field of view. Holds by default: set a key"); hold = true; }
		@Override public String info() { return String.format(Locale.ROOT, "%.1fx", current); }
		@Override protected void onStart() { extra = 1; }
		public float apply(float fov) {
			double target = isActive() ? Math.max(1, factor.get() * extra) : 1;
			long now = System.nanoTime();
			if (smooth.on()) {
				current += (target - current) * (1 - Math.exp(-Math.min((now - last) / 1e9, 0.1) * 14));
				if (Math.abs(target - current) < 0.01) current = target;
			} else {
				current = target;
			}
			last = now;
			return (float) (fov / current);
		}
		/** True if the wheel was used up here. */
		public boolean scroll(double by) {
			if (!isActive() || !scroll.on() || by == 0) return false;
			extra = Math.clamp(extra * (by > 0 ? 1.15 : 1 / 1.15), 1 / factor.get(), 30 / factor.get());
			return true;
		}
		public double mouseScale() { return slow.on() ? 1 / current : 1; }
	}

	public static final class TimeChanger extends Module {
		private final NumberSetting time = number("Time", "In game ticks: 0 is sunrise, 6000 noon, 18000 midnight", 6000, 0, 23500, 500);
		TimeChanger() { super("TimeChanger", Category.WORLD, "Shows a fixed time of day, on your screen only"); }
		@Override public String info() { return String.format(Locale.ROOT, "%02d:%02d", (int) (time.get() / 1000 + 6) % 24, (int) (time.get() % 1000 * 0.06)); }
		public long time() { return (long) time.get(); }
	}

	public static final class BlockOutline extends Module {
		private final Setting.Color color = color("Colour", "Colour of the outline", 0xDE3565);
		private final NumberSetting width = number("Width", "How many times the normal thickness", 1, 0.5, 5, 0.5), fill = number("Fill", "Tints the block itself, in percent", 0, 0, 80, 5);
		BlockOutline() { super("BlockOutline", Category.RENDER, "Colours the outline of the block you look at"); }
		public int color() { return color.argb(); }
		public float width(float vanilla) { return isActive() ? vanilla * (float) width.get() : vanilla; }
		@Override protected void frame(Vec3 camera, float partial) {
			if (fill.get() <= 0 || MC.options.hideGui || Modules.FREECAM.blocksClicks() || !(MC.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
			var shape = MC.level.getBlockState(hit.getBlockPos()).getShape(MC.level, hit.getBlockPos());
			// Part by part, so stairs and fences are not filled out to a whole block.
			for (var part : shape.toAabbs()) Gizmos.cuboid(part.move(hit.getBlockPos()).inflate(0.003), GizmoStyle.fill(color.argb(fill.get() / 100)));
		}
	}

	public static final class HandView extends Module {
		public final NumberSetting x = number("X", "Left or right", 0, -1, 1, 0.05), y = number("Y", "Down or up", -0.1, -1, 1, 0.05),
			z = number("Z", "Away or closer", -0.2, -1, 1, 0.05), size = number("Size", "Size of hands and items", 1, 0.3, 1.5, 0.05);
		HandView() { super("HandView", Category.RENDER, "Moves and resizes your hands on screen"); }
	}

	public static final class CameraDistance extends Module {
		private final NumberSetting distance = number("Distance", "Blocks from you in third person. Vanilla is 4", 8, 2, 20, 0.5);
		CameraDistance() { super("CameraDistance", Category.RENDER, "Moves the third-person camera. Walls still block it"); }
		public float apply(float vanilla) { return isActive() ? (float) distance.get() : vanilla; }
	}

	public static final class NoRender extends Module {
		public final Setting.Toggle pumpkin = toggle("Pumpkin", "Hides the carved pumpkin overlay", true), totem = toggle("Totem", "Hides the totem animation", false),
			vignette = toggle("Vignette", "Hides the dark screen edges", true), bossBars = toggle("Boss bars", "Hides boss bars", false),
			scoreboard = toggle("Scoreboard", "Hides the scoreboard on the right", false), particles = toggle("Particles", "Hides all particles", false),
			nausea = toggle("Nausea", "Stops the view wobbling from nausea", false), blindness = toggle("Blindness", "Hides the dark of the Blindness and Darkness effects", false),
			fog = toggle("Distance fog", "Hides the haze at the edge of what you can see", false), thickFog = toggle("Thick fog", "Clears the view in water, lava and powder snow", false),
			titles = toggle("Titles", "Hides large text in the middle of the screen", false), itemNames = toggle("Item names", "Hides the name above the hotbar when you change item", false),
			glint = toggle("Enchant glint", "Hides the shimmer on enchanted items", false), frost = toggle("Frost", "Hides the icy edges in powder snow", false), portal = toggle("Portal", "Hides the purple swirl inside a Nether portal", false),
			effects = toggle("Effect icons", "Hides potion icons at the top right", false), popups = toggle("Pop-ups", "Hides recipe and advancement pop-ups", false);
		NoRender() { super("NoRender", Category.RENDER, "Hides overlays and effects you choose"); }
		public boolean hides(Setting.Toggle what) { return isActive() && what.on(); }
	}

	/** Turns the camera round you. Your player keeps facing, and walking, the way it was. */
	public static final class FreeLook extends Module {
		private final Setting.Toggle limit = toggle("Limit up and down", "Stops at straight up and straight down", true);
		private CameraType before;
		public float yaw, pitch;
		FreeLook() { super("FreeLook", Category.RENDER, "Looks around you without turning. Holds by default: set a key"); hold = true; }
		@Override protected void onStart() {
			yaw = MC.player.getYRot();
			pitch = MC.player.getXRot();
			before = MC.options.getCameraType();
			// From your own eyes the crosshair would point at one thing and your hand at another.
			if (before.isFirstPerson()) MC.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		@Override protected void onStop() {
			if (before != null && before.isFirstPerson()) MC.options.setCameraType(before);
			before = null;
		}
		public boolean turns() { return isActive() && !Modules.FREECAM.isActive() && !MC.options.getCameraType().isFirstPerson(); }
		public void turn(double dx, double dy) {
			yaw += (float) dx * 0.15f;
			pitch += (float) dy * 0.15f;
			if (limit.on()) pitch = Mth.clamp(pitch, -90, 90);
		}
	}

	public static final class Crosshair extends Module {
		private final Setting.Choice style = choice("Style", "Shape of the crosshair", "Cross", "Dot", "Cross and dot", "T", "Square", "None");
		private final Setting.Color color = color("Colour", "Colour of the crosshair", 0xFFFFFF);
		private final NumberSetting length = number("Length", "How long each arm is, in pixels", 10, 1, 40, 1), gap = number("Gap", "Space in the middle, in pixels", 4, 0, 30, 1),
			thick = number("Thickness", "In pixels", 2, 1, 10, 1), opacity = number("Opacity", "In percent", 100, 10, 100, 5);
		private final Setting.Toggle outline = toggle("Outline", "Puts a dark edge round it, so it shows on any background", true);
		Crosshair() { super("Crosshair", Category.RENDER, "Draws a crosshair of your own"); }
		public void draw(GuiGraphics g) {
			float unit = 1f / MC.getWindow().getGuiScale();
			int w = MC.getWindow().getWidth(), h = MC.getWindow().getHeight(), t = (int) thick.get(), n = (int) length.get(), o = (int) gap.get();
			// In screen pixels, so it is sharp and centred at any GUI scale.
			int x = (w - t) / 2, y = (h - t) / 2;
			g.pose().pushMatrix();
			g.pose().scale(unit, unit);
			List<int[]> parts = new ArrayList<>();
			boolean cross = style.is("Cross") || style.is("Cross and dot") || style.is("T");
			if (cross) {
				if (!style.is("T")) parts.add(new int[] {x, y - o - n, t, n});
				parts.add(new int[] {x, y + t + o, t, n});
				parts.add(new int[] {x - o - n, y, n, t});
				parts.add(new int[] {x + t + o, y, n, t});
			}
			if (style.is("Dot") || style.is("Cross and dot")) parts.add(new int[] {x, y, t, t});
			if (style.is("Square")) {
				int left = x - o - t, top = y - o - t, side = o * 2 + t * 3;
				parts.add(new int[] {left, top, side, t});
				parts.add(new int[] {left, top + side - t, side, t});
				parts.add(new int[] {left, top + t, t, side - 2 * t});
				parts.add(new int[] {left + side - t, top + t, t, side - 2 * t});
			}
			double solid = opacity.get() / 100;
			if (outline.on()) for (int[] p : parts) g.fill(p[0] - 1, p[1] - 1, p[0] + p[2] + 1, p[1] + p[3] + 1, (int) (solid * 200) << 24);
			for (int[] p : parts) g.fill(p[0], p[1], p[0] + p[2], p[1] + p[3], color.argb(solid));
			g.pose().popMatrix();
		}
	}

	public static final class XRay extends Module {
		private record Ore(Setting.Toggle on, Predicate<BlockState> is) {}
		private final Ore[] ores = {
			ore("Coal", s -> s.is(BlockTags.COAL_ORES)), ore("Iron", s -> s.is(BlockTags.IRON_ORES)), ore("Copper", s -> s.is(BlockTags.COPPER_ORES)),
			ore("Gold", s -> s.is(BlockTags.GOLD_ORES)), ore("Redstone", s -> s.is(BlockTags.REDSTONE_ORES)), ore("Lapis", s -> s.is(BlockTags.LAPIS_ORES)),
			ore("Diamond", s -> s.is(BlockTags.DIAMOND_ORES)), ore("Emerald", s -> s.is(BlockTags.EMERALD_ORES)),
			ore("Quartz", s -> s.is(Blocks.NETHER_QUARTZ_ORE)), ore("Ancient debris", s -> s.is(Blocks.ANCIENT_DEBRIS))};
		private final Setting.Toggle lava = toggle("Lava", "Shows lava", true), water = toggle("Water", "Shows water", true);
		private final Setting.Names more = names("Also show", "Names with commas between, such as spawner, obsidian", BuiltInRegistries.BLOCK);
		private volatile Set<Block> extra = Set.of();
		/** So a dragged list of changes rebuilds the world once. */
		private boolean stale;
		/** Whether whatever draws the world has asked us what to hide. */
		private volatile boolean asked;
		private int waited;
		XRay() { super("XRay", Category.RENDER, "Draws only ores"); }
		private Ore ore(String name, Predicate<BlockState> is) { return new Ore(toggle(name, "Shows " + name.toLowerCase() + (name.equals("Ancient debris") ? "" : " ore"), true), is); }
		/** Called from chunk building threads. */
		public boolean shows(BlockState s) {
			for (Ore o : ores) if (o.on.on() && o.is.test(s)) return true;
			return extra.contains(s.getBlock());
		}
		public boolean hides(BlockState s) {
			if (!isActive()) return false;
			if (!asked) asked = true;
			return !shows(s);
		}
		public boolean hides(FluidState f) { return isActive() && !(f.is(FluidTags.LAVA) ? lava : water).on(); }
		public boolean asked() { return asked; }
		private void rebuild() {
			updateCulling();
			relight();
			stale = false;
			Set<Block> chosen = new HashSet<>();
			for (var id : more.ids()) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(chosen::add);
			extra = chosen;
			if (MC.level != null) MC.levelRenderer.allChanged();
		}
		@Override protected void onStart() {
			asked = false;
			waited = 0;
			rebuild();
		}
		@Override protected void onStop() { rebuild(); }
		@Override protected void onSettingChanged() { stale = true; }
		@Override protected void tick() {
			if (stale) rebuild();
			if (!asked && ++waited == 200) Utility.tell("XRay has no effect here. Another mod draws the world in a way Rift does not know");
		}
	}

	public static final class Freecam extends Module {
		private final NumberSetting speed = number("Speed", "Blocks per tick. Sprint doubles it", 0.6, 0.1, 3, 0.1);
		private final Setting.Toggle stopWhenHurt = toggle("Stop when hurt", "Returns to your body if you lose health", true),
			blockClicks = toggle("Block clicks", "Stops your body mining or using things meanwhile", true),
			scroll = toggle("Scroll for speed", "The mouse wheel changes the speed", true);
		private Vec3 last = Vec3.ZERO, pos = Vec3.ZERO, body = Vec3.ZERO;
		private float health;
		public float yaw, pitch;
		Freecam() { super("Freecam", Category.RENDER, "Moves the camera while your player stands still"); }
		@Override public String info() { return speed.text(); }
		@Override protected void onStart() {
			last = pos = MC.player.getEyePosition();
			yaw = MC.player.getYRot();
			pitch = MC.player.getXRot();
			health = MC.player.getHealth();
			body = MC.player.position();
			updateCulling();
		}
		@Override protected void onStop() { updateCulling(); }
		/** The camera's old position means nothing in another world. */
		@Override protected void onWorldChange() { enabled = false; }
		@Override protected void tick() {
			float now = MC.player.getHealth();
			// A teleport leaves the camera behind, looking at places that are no longer loaded.
			boolean moved = MC.player.position().distanceTo(body) > 16;
			if (MC.player.isDeadOrDying() || moved || stopWhenHurt.on() && now < health) enabled = false;
			health = now;
			body = MC.player.position();
			last = pos;
			if (MC.screen != null) return;
			var o = MC.options;
			double f = axis(o.keyUp.isDown(), o.keyDown.isDown()), l = axis(o.keyLeft.isDown(), o.keyRight.isDown());
			double y = axis(o.keyJump.isDown(), o.keyShift.isDown());
			double r = Math.toRadians(yaw), len = Math.max(1, Math.hypot(f, l)), s = speed.get() * (o.keySprint.isDown() ? 2 : 1);
			pos = pos.add((l * Math.cos(r) - f * Math.sin(r)) / len * s, y * s, (f * Math.cos(r) + l * Math.sin(r)) / len * s);
		}
		private static double axis(boolean plus, boolean minus) { return (plus ? 1 : 0) - (minus ? 1 : 0); }
		public boolean blocksClicks() { return isActive() && blockClicks.on(); }
		public Vec3 position(float partial) { return last.lerp(pos, partial); }
		/** True if the wheel was used up here. */
		public boolean scroll(double by) {
			if (!isActive() || !scroll.on() || by == 0) return false;
			speed.set(speed.get() + Math.signum(by) * speed.step);
			MC.gui.setOverlayMessage(Component.literal("Freecam speed " + speed.text()), false);
			return true;
		}
		public void turn(double dx, double dy) {
			yaw += (float) dx * 0.15f;
			pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90, 90);
		}
	}
}
