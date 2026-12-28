package dev.rift.module;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Marks creatures, items and storage, from what the game already knows is there. Invisible things stay invisible. */
public final class Esp extends Module {
	/** With more than this in range, the nearest are marked. */
	private static final int MAX = 300;
	private static final int SCAN_TICKS = 10, SIGHT_TICKS = 5;

	private record Kind(Setting.Toggle on, Setting.Color color) {}
	private record Block(BlockPos pos, AABB box, Kind kind, String name) {}
	/** Entity is null for a block. Health is from 0 to 1, or -1 to show none. */
	private record Target(Entity entity, AABB box, String name, int color, String label, float health, double distance) {}

	{ group("Entities", "Players, mobs and items to mark"); }
	private final Kind players = kind("Players", "Player colour", "Players", true, 0xFFFFFF),
		hostile = kind("Hostile mobs", "Hostile colour", "Monsters", true, 0xFF5555),
		neutral = kind("Neutral mobs", "Neutral colour", "Wolves, bees, golems and others that fight back", true, 0xFFD040),
		other = kind("Other mobs", "Other colour", "Animals, villagers and the rest", true, 0x55FF55),
		items = kind("Items", "Item colour", "Items on the ground", false, 0x55FFFF);

	{ group("Storage", "Blocks to mark"); }
	private final Kind chests = kind("Chests", "Chest colour", "Chests, barrels, and boats or minecarts with storage", false, 0xFFAA33),
		ender = kind("Ender chests", "Ender colour", "Ender chests", false, 0xB266FF),
		shulkers = kind("Shulker boxes", "Shulker colour", "Shulker boxes", false, 0xFF77CC),
		machines = kind("Machines", "Machine colour", "Furnaces, hoppers, dispensers, droppers, crafters and brewing stands", false, 0xAAAAAA),
		spawners = kind("Spawners", "Spawner colour", "Monster spawners, trial spawners and vaults", false, 0x3FA7FF);
	private final NumberSetting storageRange = number("Storage range", "How far to look for storage, in blocks", 64, 16, 256, 16);

	{ group("Mob filter", "Mark only some kinds of mob"); }
	private final Setting.Choice filter = choice("Filter", "Which mobs to mark, going by the list below", "All", "Only listed", "Not listed");
	private final Setting.Names list = names("Mobs", "Names with commas between, such as zombie, creeper", BuiltInRegistries.ENTITY_TYPE);

	{ group("Look", "How marks are drawn"); }
	private final Setting.Choice style = choice("Style", "Outline follows the shape. Storage uses a box instead", "Outline", "Box", "Corners", "Flat"),
		colorBy = choice("Colour by", "Health is for mobs. Distance goes from red to green", "Kind", "Distance", "Health", "Team"),
		walls = choice("Show", "Whether walls matter", "Through walls", "Only in view", "Only hidden");
	private final NumberSetting width = number("Line width", "For every style but Outline", 2, 1, 6, 0.5), fill = number("Fill", "Tints the inside of boxes, in percent", 10, 0, 60, 5),
		range = number("Range", "Furthest creature or item to mark, in blocks. 0 is no limit", 0, 0, 256, 8);
	private final Setting.Toggle fade = toggle("Fade", "Makes far marks fainter", false);

	{ group("Labels", "Text above each mark"); }
	private final Setting.Toggle showName = toggle("Name", "Shows what it is", true), showDistance = toggle("Distance", "Shows how far it is", true);
	private final Setting.Choice showHealth = choice("Health", "Shows the health of mobs", "Off", "Bar", "Number");
	private final NumberSetting textSize = number("Text size", "In percent", 100, 50, 250, 10), labelRange = number("Label range", "Furthest mark to label, in blocks", 48, 8, 256, 8);

	private final List<Target> targets = new ArrayList<>();
	private final Int2IntOpenHashMap outlined = new Int2IntOpenHashMap();
	private final Map<Object, Boolean> seen = new HashMap<>();
	private List<Block> blocks = List.of();
	private int ticks;

	Esp() { super("ESP", Category.RENDER, "Marks players, mobs, items and storage"); }

	private Kind kind(String name, String colorName, String what, boolean on, int rgb) {
		return new Kind(toggle(name, what, on), color(colorName, "Colour for " + name.toLowerCase(java.util.Locale.ROOT), rgb));
	}

	@Override protected void onStart() { clear(); }
	@Override protected void onStop() { clear(); }
	@Override protected void onWorldChange() { clear(); }
	@Override protected void onSettingChanged() { ticks = 0; }

	private void clear() {
		targets.clear();
		outlined.clear();
		seen.clear();
		blocks = List.of();
		ticks = 0;
	}

	public boolean outlines(Entity e) { return isActive() && !MC.options.hideGui && outlined.containsKey(e.getId()); }
	public int color(Entity e) { return outlined.get(e.getId()); }

	@Override public String info() { return "" + targets.size(); }
	/** What is marked now, by name. */
	public List<String> marked() { return targets.stream().map(Target::name).toList(); }

	private Kind kindOf(Entity e) {
		if (e == MC.player || e.isInvisibleTo(MC.player)) return null;
		if (e instanceof Player) return players;
		if (e instanceof ItemEntity) return items;
		if (e instanceof ContainerEntity) return chests;
		if (!(e instanceof Mob)) return null;
		if (!filter.is("All") && list.has(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())) != filter.is("Only listed")) return null;
		return e instanceof Enemy ? hostile : e instanceof NeutralMob ? neutral : other;
	}

	private Kind kindOf(BlockEntityType<?> t) {
		if (t == BlockEntityType.CHEST || t == BlockEntityType.TRAPPED_CHEST || t == BlockEntityType.BARREL) return chests;
		if (t == BlockEntityType.ENDER_CHEST) return ender;
		if (t == BlockEntityType.SHULKER_BOX) return shulkers;
		if (t == BlockEntityType.MOB_SPAWNER || t == BlockEntityType.TRIAL_SPAWNER || t == BlockEntityType.VAULT) return spawners;
		return t == BlockEntityType.FURNACE || t == BlockEntityType.BLAST_FURNACE || t == BlockEntityType.SMOKER || t == BlockEntityType.HOPPER || t == BlockEntityType.DISPENSER
			|| t == BlockEntityType.DROPPER || t == BlockEntityType.CRAFTER || t == BlockEntityType.BREWING_STAND ? machines : null;
	}

	@Override protected void tick() {
		Vec3 from = Modules.FREECAM.isActive() ? Modules.FREECAM.position(1) : MC.player.getEyePosition();
		if (ticks % SCAN_TICKS == 0) scan(from);
		if (ticks++ % 200 == 0) seen.clear();
		targets.clear();
		outlined.clear();
		for (Entity e : MC.level.entitiesForRendering()) {
			Kind kind = kindOf(e);
			if (kind == null || !kind.on.on()) continue;
			AABB box = e.getBoundingBox();
			double d = box.getCenter().distanceTo(from);
			if (range.get() > 0 && d > range.get() || hidden(e.getId(), from, box.getCenter(), e.getEyePosition())) continue;
			String name = e instanceof ItemEntity i ? i.getItem().getHoverName().getString() + (i.getItem().getCount() > 1 ? " x" + i.getItem().getCount() : "") : e.getName().getString();
			// Only mobs: another player's health is of use only in a fight.
			float health = e instanceof Mob m ? Mth.clamp(m.getHealth() / m.getMaxHealth(), 0, 1) : -1;
			targets.add(new Target(e, null, name, color(kind, e, health, d), label(name, e instanceof Mob m ? m : null, d), health, d));
		}
		for (Block b : blocks) {
			double d = b.box.getCenter().distanceTo(from);
			if (b.kind.on.on() && !hidden(b.pos, from, b.box.getCenter())) targets.add(new Target(null, b.box, b.name, color(b.kind, null, -1, d), label(b.name, null, d), -1, d));
		}
		if (targets.size() > MAX) {
			targets.sort(Comparator.comparingDouble(Target::distance));
			targets.subList(MAX, targets.size()).clear();
		}
		if (style.is("Outline")) for (Target t : targets) if (t.entity != null) outlined.put(t.entity.getId(), t.color);
	}

	private void scan(Vec3 from) {
		List<Block> found = new ArrayList<>();
		blocks = found;
		if (!(chests.on.on() || ender.on.on() || shulkers.on.on() || machines.on.on() || spawners.on.on())) return;
		double far = storageRange.get();
		int cx = Mth.floor(from.x) >> 4, cz = Mth.floor(from.z) >> 4, r = Math.min((int) far / 16, MC.options.getEffectiveRenderDistance()) + 1;
		for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
			var chunk = MC.level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
			if (chunk == null) continue;
			for (BlockEntity b : chunk.getBlockEntities().values()) {
				Kind kind = kindOf(b.getType());
				if (kind == null || !kind.on.on() || b.getBlockPos().getCenter().distanceTo(from) > far) continue;
				AABB box = box(b);
				if (box != null) found.add(new Block(b.getBlockPos(), box, kind, b.getBlockState().getBlock().getName().getString()));
			}
		}
	}

	/** Null for one half of a double chest, as the other half stands for both. */
	private static AABB box(BlockEntity b) {
		BlockState state = b.getBlockState();
		var shape = state.getShape(MC.level, b.getBlockPos());
		AABB box = (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(b.getBlockPos());
		if (!state.hasProperty(ChestBlock.TYPE) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return box;
		return state.getValue(ChestBlock.TYPE) == ChestType.LEFT ? null : box.expandTowards(ChestBlock.getConnectedDirection(state).getUnitVec3().scale(0.9375));
	}

	/** Whether the choice about walls leaves this out. Each line of sight is checked a few times a second. */
	private boolean hidden(Object key, Vec3 from, Vec3... points) {
		if (walls.is("Through walls")) return false;
		Boolean known = seen.get(key);
		if (known == null || Math.floorMod(key.hashCode() + ticks, SIGHT_TICKS) == 0) {
			known = false;
			for (Vec3 p : points) {
				var hit = MC.level.clip(new ClipContext(from, p, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, MC.player));
				known |= hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(key);
			}
			seen.put(key, known);
		}
		return known != walls.is("Only in view");
	}

	private int color(Kind kind, Entity e, float health, double distance) {
		int own = kind.color.argb() & 0xFFFFFF;
		return switch (colorBy.get()) {
			case "Distance" -> redToGreen(distance / 64);
			case "Health" -> health < 0 ? own : redToGreen(health);
			case "Team" -> {
				var team = e == null ? null : e.getTeam();
				yield team == null || team.getColor().getColor() == null ? own : team.getColor().getColor();
			}
			default -> own;
		};
	}

	private static int redToGreen(double part) { return Mth.hsvToRgb((float) Math.clamp(part, 0, 1) / 3, 0.7f, 1) & 0xFFFFFF; }

	private String label(String name, Mob mob, double distance) {
		if (distance > labelRange.get()) return "";
		List<String> parts = new ArrayList<>();
		if (showName.on()) parts.add(name);
		if (mob != null && showHealth.is("Number")) parts.add((int) Math.ceil(mob.getHealth()) + "/" + (int) Math.ceil(mob.getMaxHealth()) + " HP");
		if (showDistance.on()) parts.add((int) distance + "m");
		return String.join(" ", parts);
	}

	@Override protected void frame(Vec3 camera, float partial) {
		if (MC.options.hideGui) return;
		Camera view = MC.gameRenderer.getMainCamera();
		Vec3 left = new Vec3(view.leftVector()), up = new Vec3(view.upVector());
		for (Target t : targets) {
			AABB box = t.box;
			if (t.entity != null) {
				if (t.entity.isRemoved()) continue;
				// Where it is drawn now, between two ticks.
				box = t.entity.getBoundingBox().move(t.entity.getPosition(partial).subtract(t.entity.position())).inflate(0.05);
			}
			double solid = fade.on() ? Math.clamp(1.1 - t.distance / (range.get() > 0 ? range.get() : 128), 0.2, 1) : 1;
			shape(t, box, solid, left, up);
			notes(t, box, solid, camera, left);
		}
	}

	private void shape(Target t, AABB box, double solid, Vec3 left, Vec3 up) {
		int line = shade(t.color, solid), inside = shade(t.color, solid * fill.get() / 100);
		String how = style.is("Outline") ? t.entity == null ? "Box" : "" : style.get();
		float w = (float) width.get();
		GizmoStyle both = fill.get() > 0 ? GizmoStyle.strokeAndFill(line, w, inside) : GizmoStyle.stroke(line, w);
		switch (how) {
			case "Box" -> show(Gizmos.cuboid(box, both));
			case "Corners" -> {
				if (fill.get() > 0) show(Gizmos.cuboid(box, GizmoStyle.fill(inside)));
				for (int i = 0; i < 8; i++) {
					boolean x = (i & 1) == 0, y = (i & 2) == 0, z = (i & 4) == 0;
					Vec3 at = new Vec3(x ? box.minX : box.maxX, y ? box.minY : box.maxY, z ? box.minZ : box.maxZ);
					show(Gizmos.line(at, at.add(box.getXsize() * (x ? 0.25 : -0.25), 0, 0), line, w));
					show(Gizmos.line(at, at.add(0, box.getYsize() * (y ? 0.25 : -0.25), 0), line, w));
					show(Gizmos.line(at, at.add(0, 0, box.getZsize() * (z ? 0.25 : -0.25)), line, w));
				}
			}
			case "Flat" -> {
				Vec3 mid = box.getCenter(), across = left.scale(Math.hypot(box.getXsize(), box.getZsize()) / 2), high = up.scale(box.getYsize() / 2);
				show(Gizmos.rect(mid.add(across).add(high), mid.add(across).subtract(high), mid.subtract(across).subtract(high), mid.subtract(across).add(high), both));
			}
			default -> {}
		}
	}

	private void notes(Target t, AABB box, double solid, Vec3 camera, Vec3 left) {
		Vec3 at = new Vec3(box.getCenter().x, box.maxY + 0.15, box.getCenter().z);
		boolean bar = t.health >= 0 && showHealth.is("Bar") && t.distance <= labelRange.get();
		if (bar) {
			double half = Math.max(0.35, box.getXsize() / 2);
			Vec3 start = at.add(left.scale(half)), end = at.subtract(left.scale(half)), mid = start.lerp(end, t.health);
			if (t.health < 1) show(Gizmos.line(mid, end, shade(0x202020, solid * 0.8), 5));
			show(Gizmos.line(start, mid, shade(redToGreen(t.health), solid), 5));
		}
		if (t.label.isEmpty()) return;
		// Grows with distance, so it stays about the same size on screen.
		double size = Math.max(5, at.distanceTo(camera)) * 0.045 * textSize.get() / 100;
		show(Gizmos.billboardText(t.label, at.add(0, (bar ? 0.12 : 0) + size * 0.4, 0), TextGizmo.Style.forColorAndCentered(shade(t.color, solid)).withScale((float) size)));
	}

	private void show(GizmoProperties g) { if (!walls.is("Only in view")) g.setAlwaysOnTop(); }

	private static int shade(int rgb, double solid) { return (int) Math.round(Math.clamp(solid, 0, 1) * 255) << 24 | rgb; }
}
