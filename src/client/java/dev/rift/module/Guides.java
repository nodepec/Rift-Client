package dev.rift.module;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** Drawings in the world that help you build. */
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
		LightLevels() { super("LightLevels", Category.RENDER, "Marks floors where monsters can spawn"); }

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
		BuildGuide() { super("BuildGuide", Category.RENDER, "Shows where blocks go for circles, spheres and more"); }

		@Override protected void onStart() { wait = 0; if (!centre.here()) centre.setHere(); }
		@Override protected void onWorldChange() { wait = 0; near = List.of(); }
		@Override protected void onSettingChanged() { stale = true; wait = 0; }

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
				out.sort(java.util.Comparator.comparingDouble(b -> b.distToCenterSqr(me)));
				out = out.subList(0, MAX);
			}
			near = out;
		}
	}
}
