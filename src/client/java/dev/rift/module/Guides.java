package dev.rift.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.mixin.GameModeAccess;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Drawings in the world that help you build and find your way. */
public final class Guides {
	private Guides() {}

	/** Marks floors where hostile mobs could appear, going by light and space alone. */
	public static final class LightLevels extends Module {
		private static final int DOWN = 6, UP = 3, MAX = 2500;
		private record Spot(Vec3 from, Vec3 to, boolean always) {}
		private final NumberSetting radius = number("Radius", "Blocks around you to check", 12, 4, 24, 1);
		private final Setting.Color dark = color("Any time", "Floors dark enough at any time", 0xFF4040), night = color("Night only", "Floors lit only by the sky", 0xFFD040);
		private final Setting.Toggle showNight = toggle("Show night only", "Marks floors that are safe by day", true);
		private final List<Spot> spots = new ArrayList<>();
		private int wait;
		private BlockPos from;
		LightLevels() { super("LightLevels", Category.WORLD, "Marks floors where monsters can spawn"); }

		@Override protected void onStart() { wait = 0; }
		@Override protected void onStop() { spots.clear(); }
		@Override protected void onWorldChange() { wait = 0; spots.clear(); }
		@Override protected void onSettingChanged() { wait = 0; }

		public int count(boolean always) { return (int) spots.stream().filter(s -> s.always == always).count(); }

		private void scan() {
			spots.clear();
			var level = MC.level;
			int r = (int) radius.get();
			// Mobs need block light at or under the dimension's limit, and total light at or under its test.
			int most = level.dimensionType().monsterSpawnLightTest().getMaxValue(), block = Math.min(level.dimensionType().monsterSpawnBlockLightLimit(), most);
			for (BlockPos at : BlockPos.betweenClosed(from.offset(-r, -DOWN, -r), from.offset(r, UP, r))) {
				if (level.getBrightness(LightLayer.BLOCK, at) > block || !SpawnPlacements.isSpawnPositionOk(EntityType.ZOMBIE, level, at)) continue;
				boolean always = level.getBrightness(LightLayer.SKY, at) <= most;
				if (!always && !showNight.on()) continue;
				double y = at.getY() + 0.02;
				spots.add(new Spot(new Vec3(at.getX() + 0.2, y, at.getZ() + 0.2), new Vec3(at.getX() + 0.8, y, at.getZ() + 0.8), always));
				if (spots.size() >= MAX) return;
			}
		}

		@Override protected void tick() {
			BlockPos now = MC.player.blockPosition();
			// Twice a second is enough for light changes, and moving a block asks sooner.
			if (wait-- <= 0 || from == null || wait < 6 && !now.equals(from)) {
				from = now;
				wait = 10;
				scan();
			}
			GizmoStyle red = GizmoStyle.fill(dark.argb(0.5)), yellow = GizmoStyle.fill(night.argb(0.4));
			for (Spot s : spots) Gizmos.rect(s.from, s.to, Direction.UP, s.always ? red : yellow);
		}
	}

	/** Shows where blocks go for a round or square build. It places nothing. */
	public static final class BuildGuide extends Module {
		private static final int FAR = 48, MAX = 1200;
		private final Setting.Choice shape = choice("Shape", "What to build", "Circle", "Cylinder", "Sphere", "Square");
		private final NumberSetting radius = number("Radius", "Blocks from the centre to the edge", 6, 1, 32, 1), height = number("Height", "For cylinders and squares", 4, 1, 64, 1);
		private final Setting.Toggle layer = toggle("One layer", "Shows only the layer at your feet", false), hideDone = toggle("Hide finished", "Skips places that already have a block", true);
		private final Setting.Color color = color("Colour", "Colour of the guide", 0x4AC8FF);
		private final Setting.Place centre = add(new Setting.Place("Centre", "Click to use the block you stand in"));
		private List<BlockPos> blocks = List.of();
		private boolean stale = true;
		private List<BlockPos> near = List.of();
		private int drawn, wait;
		BuildGuide() { super("BuildGuide", Category.WORLD, "Shows where blocks go for circles, spheres and more"); }

		@Override protected void onStart() { wait = 0; if (!centre.here()) centre.setHere(); }
		@Override protected void onWorldChange() { wait = 0; near = List.of(); }
		@Override protected void onSettingChanged() { stale = true; wait = 0; }

		@Override public String info() { return shape.get(); }
		public int size() { return blocks.size(); }
		public int drawn() { return drawn; }

		private boolean inside(int x, int y, int z, int r) {
			if (shape.is("Square")) return Math.max(Math.abs(x), Math.abs(z)) <= r;
			// Half a block further than the radius gives the familiar round outlines.
			return x * x + z * z + (shape.is("Sphere") ? y * y : 0) <= r * r + r;
		}

		private void rebuild() {
			int r = (int) radius.get(), low = shape.is("Sphere") ? -r : 0, high = shape.is("Sphere") ? r : shape.is("Circle") ? 0 : (int) height.get() - 1;
			List<BlockPos> out = new ArrayList<>();
			for (int y = low; y <= high; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
				if (!inside(x, y, z, r)) continue;
				boolean buried = inside(x + 1, y, z, r) && inside(x - 1, y, z, r) && inside(x, y, z + 1, r) && inside(x, y, z - 1, r)
					&& (!shape.is("Sphere") || inside(x, y + 1, z, r) && inside(x, y - 1, z, r));
				if (!buried) out.add(new BlockPos(centre.x() + x, centre.y() + y, centre.z() + z));
			}
			blocks = out;
			stale = false;
		}

		@Override protected void tick() {
			drawn = 0;
			if (!centre.here()) return;
			if (stale) rebuild();
			if (wait-- <= 0) {
				wait = 3;
				choose();
			}
			GizmoStyle style = GizmoStyle.strokeAndFill(color.argb(0.9), 1.5f, color.argb(0.15));
			for (BlockPos b : near) Gizmos.cuboid(b, style);
			drawn = near.size();
		}

		/** The blocks still to place, nearest first if there are too many to draw. */
		private void choose() {
			Vec3 me = MC.player.position();
			int feet = MC.player.blockPosition().getY();
			List<BlockPos> out = new ArrayList<>();
			for (BlockPos b : blocks) {
				if (layer.on() && !shape.is("Circle") && b.getY() != feet || b.distToCenterSqr(me) > FAR * FAR) continue;
				if (!hideDone.on() || MC.level.getBlockState(b).canBeReplaced()) out.add(b);
			}
			if (out.size() > MAX) {
				out.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(me)));
				out = out.subList(0, MAX);
			}
			near = out;
		}
	}

	/** The way you came, for finding it again. */
	public static final class Breadcrumbs extends Module {
		private static final double STEP = 0.6, JUMP = 8, FAR = 160;
		private final NumberSetting length = number("Length", "How much of your path to keep, in blocks", 500, 50, 3000, 50), width = number("Width", "Thickness of the line", 2, 1, 6, 0.5);
		private final Setting.Color color = color("Colour", "Colour of the line", 0xFFB347);
		private final Setting.Toggle fade = toggle("Fade", "Makes the oldest part fainter", true), walls = toggle("Through walls", "Shows the line behind blocks too", false);
		/** The last of a run has a break after it, where you teleported. */
		private record Crumb(Vec3 at, boolean last) {}
		private final ArrayDeque<Crumb> path = new ArrayDeque<>();
		Breadcrumbs() {
			super("Breadcrumbs", Category.WORLD, "Draws a line where you have been");
			button("Clear", "Forgets the path so far", path::clear);
		}
		public int size() { return path.size(); }
		@Override protected void onStop() { path.clear(); }
		@Override protected void onWorldChange() { path.clear(); }
		@Override protected void tick() {
			Vec3 now = MC.player.position().add(0, 0.12, 0);
			Crumb before = path.peekLast();
			double moved = before == null ? STEP : before.at.distanceTo(now);
			if (moved > JUMP) {
				path.removeLast();
				path.add(new Crumb(before.at, true));
			}
			if (moved >= STEP) path.add(new Crumb(now, false));
			while (path.size() > length.get() / STEP) path.removeFirst();
			if (MC.options.hideGui) return;
			Crumb from = null;
			int i = 0;
			for (Crumb to : path) {
				i++;
				if (from != null && !from.last && to.at.closerThan(now, FAR)) line(from.at, to.at, i);
				from = to;
			}
			if (from != null && !from.last) line(from.at, now, i);
		}
		private void line(Vec3 a, Vec3 b, int i) {
			var g = Gizmos.line(a, b, color.argb(fade.on() ? 0.15 + 0.85 * i / path.size() : 1), (float) width.get());
			if (walls.on()) g.setAlwaysOnTop();
		}
	}

	/** Two marked blocks, the box between them and its size. */
	public static final class Measure extends Module {
		private static final int REACH = 128;
		private final Setting.Key mark = add(new Setting.Key("Mark key", "Marks the block you look at: first one corner, then the other", InputConstants.KEY_N));
		private final Setting.Color color = color("Colour", "Colour of the box", 0x7CFC9A);
		private BlockPos a, b;
		Measure() {
			super("Measure", Category.WORLD, "Measures between two blocks. Look at one and press N");
			button("Clear", "Forgets both corners", () -> a = b = null);
		}
		@Override protected void onStop() { a = b = null; }
		@Override protected void onWorldChange() { a = b = null; }
		@Override protected void onKey(int key) {
			if (key != mark.get()) return;
			if (!(MC.player.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
				say("No block there to mark");
			} else if (a == null || b != null) {
				a = hit.getBlockPos();
				b = null;
				say("First corner marked. Now mark the other");
			} else {
				b = hit.getBlockPos();
				say(size());
			}
		}
		private static void say(String s) { MC.gui.setOverlayMessage(Component.literal(s), false); }
		/** Counts both end blocks, as you would when building. */
		public String size() {
			if (a == null || b == null) return "";
			int x = Math.abs(a.getX() - b.getX()) + 1, y = Math.abs(a.getY() - b.getY()) + 1, z = Math.abs(a.getZ() - b.getZ()) + 1;
			return x + " x " + y + " x " + z + ", " + (long) x * y * z + " blocks, " + String.format(Locale.ROOT, "%.1f", Math.sqrt(a.distSqr(b))) + " apart";
		}
		@Override public String info() { return a != null && b != null ? (Math.abs(a.getX() - b.getX()) + 1) + "x" + (Math.abs(a.getY() - b.getY()) + 1) + "x" + (Math.abs(a.getZ() - b.getZ()) + 1) : ""; }
		@Override protected void tick() {
			if (a == null || MC.options.hideGui) return;
			BlockPos to = b == null ? a : b;
			var box = AABB.encapsulatingFullBlocks(a, to).inflate(0.01);
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color.argb(), 2.5f, color.argb(0.12))).setAlwaysOnTop();
			if (b == null) return;
			Vec3 at = box.getCenter();
			Gizmos.billboardText(size(), at, TextGizmo.Style.forColorAndCentered(0xFFFFFFFF)
				.withScale((float) (Math.max(4, at.distanceTo(MC.player.getEyePosition())) * 0.045))).setAlwaysOnTop();
		}
	}

	/** Your own mining only. */
	public static final class BreakProgress extends Module {
		private final Setting.Choice style = choice("Style", "How the box moves as you mine", "Shrink", "Grow", "None");
		private final Setting.Toggle percent = toggle("Percent", "Shows how far through you are", true), time = toggle("Time left", "Shows the seconds left at this speed", true);
		private final NumberSetting fill = number("Fill", "Tints the box, in percent", 30, 0, 80, 5);
		private String label = "";
		BreakProgress() { super("BreakProgress", Category.WORLD, "Shows how far through a block you are"); }
		public String label() { return label; }
		@Override protected void onStop() { label = ""; }
		@Override protected void frame(Vec3 camera, float partial) {
			label = "";
			if (MC.options.hideGui || !MC.gameMode.isDestroying()) return;
			var mining = (GameModeAccess) MC.gameMode;
			BlockPos at = mining.rift$at();
			var state = MC.level.getBlockState(at);
			var shape = state.getShape(MC.level, at);
			float each = state.getDestroyProgress(MC.player, MC.level, at);
			if (shape.isEmpty() || each <= 0) return;
			double done = Math.clamp(mining.rift$progress() + each * partial, 0, 1);
			var whole = shape.bounds().move(at);
			int rgb = Mth.hsvToRgb((float) done / 3, 0.75f, 1) & 0xFFFFFF;
			if (!style.is("None")) {
				double gone = style.is("Shrink") ? done : 1 - done;
				var box = whole.inflate(0.004 - whole.getXsize() / 2 * gone, 0.004 - whole.getYsize() / 2 * gone, 0.004 - whole.getZsize() / 2 * gone);
				Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xFF000000 | rgb, 2, (int) (fill.get() * 2.55) << 24 | rgb)).setAlwaysOnTop();
			}
			List<String> parts = new ArrayList<>();
			if (percent.on()) parts.add((int) (done * 100) + "%");
			if (time.on()) parts.add(String.format(Locale.ROOT, "%.1fs", (1 - done) / each / 20));
			label = String.join("  ", parts);
			// Just off the block, on the side you see.
			Vec3 middle = whole.getCenter(), out = camera.subtract(middle).normalize().scale(0.95);
			if (!label.isEmpty()) Gizmos.billboardText(label, middle.add(out), TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(0.2f)).setAlwaysOnTop();
		}
	}
}
