package dev.rift.module;

import java.util.function.Predicate;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

	/** On or off only: the work is in a mixin. */
	public static final class Simple extends Module {
		Simple(String name, Category category, String description) { super(name, category, description); }
	}

	public static final class Esp extends Module {
		private final Setting.Toggle players = toggle("Players", "Outlines players", true), hostile = toggle("Hostile mobs", "Outlines monsters", true),
			other = toggle("Other mobs", "Outlines animals, villagers and the rest", true);
		private final Setting.Color playerColor = color("Player colour", "Outline of players", 0xFFFFFF),
			hostileColor = color("Hostile colour", "Outline of monsters", 0xFF5555), otherColor = color("Other colour", "Outline of other mobs", 0x55FF55);
		Esp() { super("ESP", Category.RENDER, "Outlines players and mobs through walls"); restricted = true; }
		public boolean outlines(Entity e) {
			if (!isActive() || e == MC.player || !(e instanceof Mob || e instanceof Player)) return false;
			return (e instanceof Player ? players : e instanceof Enemy ? hostile : other).on();
		}
		public int color(Entity e) { return (e instanceof Player ? playerColor : e instanceof Enemy ? hostileColor : otherColor).argb() & 0xFFFFFF; }
	}

	public static final class Fullbright extends Module {
		private final NumberSetting strength = number("Strength", "How far dark places are brightened, in percent", 100, 10, 100, 5);
		Fullbright() { super("Fullbright", Category.RENDER, "Lights dark places"); }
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
		TimeChanger() { super("TimeChanger", Category.RENDER, "Shows a fixed time of day, on your screen only"); }
		public long time() { return (long) time.get(); }
	}

	public static final class BlockOutline extends Module {
		private final Setting.Color color = color("Colour", "Colour of the outline", 0xDE3565);
		private final NumberSetting fill = number("Fill", "Tints the block itself, in percent", 0, 0, 80, 5);
		BlockOutline() { super("BlockOutline", Category.RENDER, "Colours the outline of the block you look at"); }
		public int color() { return color.argb(); }
		@Override protected void frame(Vec3 camera) {
			if (fill.get() <= 0 || MC.options.hideGui || !(MC.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
			var shape = MC.level.getBlockState(hit.getBlockPos()).getShape(MC.level, hit.getBlockPos());
			if (!shape.isEmpty()) Gizmos.cuboid(shape.bounds().move(hit.getBlockPos()).inflate(0.003), GizmoStyle.fill(color.argb(fill.get() / 100)));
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
			scoreboard = toggle("Scoreboard", "Hides the scoreboard on the right", false), particles = toggle("Particles", "Hides all particles", false);
		NoRender() { super("NoRender", Category.RENDER, "Hides overlays and effects you choose"); }
		public boolean hides(Setting.Toggle what) { return isActive() && what.on(); }
	}

	public static final class XRay extends Module {
		private record Ore(Setting.Toggle on, Predicate<BlockState> is) {}
		private final Ore[] ores = {
			ore("Coal", s -> s.is(BlockTags.COAL_ORES)), ore("Iron", s -> s.is(BlockTags.IRON_ORES)), ore("Copper", s -> s.is(BlockTags.COPPER_ORES)),
			ore("Gold", s -> s.is(BlockTags.GOLD_ORES)), ore("Redstone", s -> s.is(BlockTags.REDSTONE_ORES)), ore("Lapis", s -> s.is(BlockTags.LAPIS_ORES)),
			ore("Diamond", s -> s.is(BlockTags.DIAMOND_ORES)), ore("Emerald", s -> s.is(BlockTags.EMERALD_ORES)),
			ore("Quartz", s -> s.is(Blocks.NETHER_QUARTZ_ORE)), ore("Ancient debris", s -> s.is(Blocks.ANCIENT_DEBRIS))};
		/** So a dragged list of changes rebuilds the world once. */
		private boolean stale;
		XRay() { super("XRay", Category.RENDER, "Draws only ores"); restricted = true; }
		private Ore ore(String name, Predicate<BlockState> is) { return new Ore(toggle(name, "Shows " + name.toLowerCase() + (name.equals("Ancient debris") ? "" : " ore"), true), is); }
		/** Called from chunk building threads. */
		public boolean shows(BlockState s) {
			for (Ore o : ores) if (o.on.on() && o.is.test(s)) return true;
			return false;
		}
		private void rebuild() {
			updateCulling();
			stale = false;
			if (MC.level != null) MC.levelRenderer.allChanged();
		}
		@Override protected void onStart() { rebuild(); }
		@Override protected void onStop() { rebuild(); }
		@Override protected void onSettingChanged() { stale = true; }
		@Override protected void tick() { if (stale) rebuild(); }
	}

	public static final class Freecam extends Module {
		private final NumberSetting speed = number("Speed", "Blocks per tick. Sprint doubles it", 0.6, 0.1, 3, 0.1);
		private final Setting.Toggle stopWhenHurt = toggle("Stop when hurt", "Returns to your body if you lose health", true),
			blockClicks = toggle("Block clicks", "Stops your body mining or using things meanwhile", true);
		private Vec3 last = Vec3.ZERO, pos = Vec3.ZERO;
		private float health;
		public float yaw, pitch;
		Freecam() { super("Freecam", Category.RENDER, "Moves the camera while your player stands still"); restricted = true; }
		@Override protected void onStart() {
			last = pos = MC.player.getEyePosition();
			yaw = MC.player.getYRot();
			pitch = MC.player.getXRot();
			health = MC.player.getHealth();
			updateCulling();
		}
		@Override protected void onStop() { updateCulling(); }
		/** The camera's old position means nothing in another world. */
		@Override protected void onWorldChange() { enabled = false; }
		@Override protected void tick() {
			float now = MC.player.getHealth();
			if (MC.player.isDeadOrDying() || stopWhenHurt.on() && now < health) enabled = false;
			health = now;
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
		public void turn(double dx, double dy) {
			yaw += (float) dx * 0.15f;
			pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90, 90);
		}
	}
}
