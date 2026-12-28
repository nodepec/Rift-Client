package dev.rift.module;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/** Marks chosen blocks in the chunks the game has loaded. It looks through them a few at a time, round and round, nearest first. */
public final class BlockFinder extends Module {
	private static final int CHUNKS_PER_TICK = 4, PER_CHUNK = 256, MAX = 400, LABELS = 24, CHOOSE_TICKS = 5;
	private final Setting.Names blocks = names("Blocks", "Names with commas between, such as spawner, beehive", BuiltInRegistries.BLOCK, "diamond_ore, deepslate_diamond_ore, ancient_debris");
	private final NumberSetting range = number("Range", "How far to look, in blocks", 64, 16, 256, 16);
	private final Setting.Choice colorBy = choice("Colour by", "One colour for each kind, or one for all", "Kind", "One colour");
	private final Setting.Color color = color("Colour", "Used when there is one colour for all", 0x55FFFF);
	private final NumberSetting fill = number("Fill", "Tints the inside of marks, in percent", 15, 0, 60, 5), width = number("Line width", "Thickness of the edges", 2, 1, 6, 0.5);
	private final Setting.Toggle names = toggle("Names", "Names the nearest and says how far they are", false);

	private record Found(BlockPos pos, Block block) {}
	private final Map<Long, List<BlockPos>> chunks = new HashMap<>();
	private List<Found> near = List.of();
	/** Colour of each wanted block. */
	private final Map<Block, Integer> wanted = new HashMap<>();
	/** Chunks to visit, as steps from the one you are in. */
	private List<ChunkPos> round = List.of();
	private int next, wait;

	BlockFinder() { super("BlockFinder", Category.WORLD, "Marks the blocks you name, through walls"); }

	@Override public String info() { return "" + near.size(); }
	/** What is marked now, nearest first. */
	public List<BlockPos> found() { return near.stream().map(Found::pos).toList(); }

	private void restart() {
		chunks.clear();
		near = List.of();
		next = wait = 0;
		wanted.clear();
		var ids = blocks.ids().stream().sorted().toList();
		for (int i = 0; i < ids.size(); i++) {
			int hue = Mth.hsvToRgb((i * 0.618f + 0.5f) % 1, 0.65f, 1) & 0xFFFFFF;
			BuiltInRegistries.BLOCK.getOptional(ids.get(i)).ifPresent(b -> wanted.put(b, hue));
		}
		int r = Math.min((int) range.get() / 16 + 1, MC.options.getEffectiveRenderDistance() + 1);
		List<ChunkPos> all = new ArrayList<>();
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) all.add(new ChunkPos(x, z));
		all.sort(Comparator.comparingInt(c -> c.x * c.x + c.z * c.z));
		round = all;
	}

	@Override protected void onStart() {
		restart();
		if (wanted.isEmpty()) Utility.tell("BlockFinder has no blocks to look for. Type some in its settings");
	}
	@Override protected void onWorldChange() { restart(); }
	@Override protected void onSettingChanged() { if (isActive()) restart(); }
	@Override protected void onStop() {
		chunks.clear();
		near = List.of();
	}

	private void scan(ChunkPos at) {
		LevelChunk chunk = MC.level.getChunkSource().getChunk(at.x, at.z, ChunkStatus.FULL, false) instanceof LevelChunk c ? c : null;
		List<BlockPos> found = new ArrayList<>();
		for (int i = 0; chunk != null && i < chunk.getSectionsCount() && found.size() < PER_CHUNK; i++) {
			LevelChunkSection section = chunk.getSection(i);
			// The section lists which blocks it holds, so most are passed over at once.
			if (section.hasOnlyAir() || !section.maybeHas(s -> wanted.containsKey(s.getBlock()))) continue;
			int base = chunk.getSectionYFromSectionIndex(i) << 4;
			for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
				if (found.size() < PER_CHUNK && wanted.containsKey(section.getBlockState(x, y, z).getBlock())) found.add(new BlockPos(at.getMinBlockX() + x, base + y, at.getMinBlockZ() + z));
		}
		if (found.isEmpty()) chunks.remove(at.toLong());
		else chunks.put(at.toLong(), found);
	}

	@Override protected void tick() {
		Vec3 from = Modules.FREECAM.isActive() ? Modules.FREECAM.position(1) : MC.player.getEyePosition();
		if (wanted.isEmpty()) return;
		int cx = Mth.floor(from.x) >> 4, cz = Mth.floor(from.z) >> 4;
		for (int i = 0; i < CHUNKS_PER_TICK; i++) {
			ChunkPos step = round.get(next);
			scan(new ChunkPos(cx + step.x, cz + step.z));
			if (++next < round.size()) continue;
			next = 0;
			int far = round.getLast().x;
			chunks.keySet().removeIf(k -> Math.abs(ChunkPos.getX(k) - cx) > Math.abs(far) || Math.abs(ChunkPos.getZ(k) - cz) > Math.abs(far));
		}
		if (wait-- <= 0) {
			wait = CHOOSE_TICKS;
			choose(from);
		}
		if (MC.options.hideGui) return;
		for (int i = 0; i < near.size(); i++) {
			Found f = near.get(i);
			int rgb = colorBy.is("Kind") ? wanted.getOrDefault(f.block, 0xFFFFFF) : color.argb() & 0xFFFFFF;
			GizmoStyle style = fill.get() > 0 ? GizmoStyle.strokeAndFill(0xFF000000 | rgb, (float) width.get(), (int) (fill.get() * 2.55) << 24 | rgb) : GizmoStyle.stroke(0xFF000000 | rgb, (float) width.get());
			Gizmos.cuboid(f.pos, style).setAlwaysOnTop();
			if (!names.on() || i >= LABELS) continue;
			Vec3 at = Vec3.atCenterOf(f.pos).add(0, 0.8, 0);
			double d = at.distanceTo(from);
			Gizmos.billboardText(f.block.getName().getString() + " " + (int) d + "m", at, TextGizmo.Style.forColorAndCentered(0xFF000000 | rgb).withScale((float) (Math.max(5, d) * 0.04))).setAlwaysOnTop();
		}
	}

	/** Those in range that are still there. */
	private void choose(Vec3 from) {
		double far = range.get() * range.get();
		List<Found> out = new ArrayList<>();
		for (List<BlockPos> some : chunks.values()) for (BlockPos p : some) {
			if (p.distToCenterSqr(from) > far) continue;
			Block b = MC.level.getBlockState(p).getBlock();
			if (wanted.containsKey(b)) out.add(new Found(p, b));
		}
		out.sort(Comparator.comparingDouble(f -> f.pos.distToCenterSqr(from)));
		near = out.size() > MAX ? List.copyOf(out.subList(0, MAX)) : out;
	}
}
