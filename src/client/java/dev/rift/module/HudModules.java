package dev.rift.module;

import dev.rift.gui.Theme;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public final class HudModules {
	private HudModules() {}

	/** Lines of text, rebuilt once a tick and drawn as they are in between. */
	public abstract static class Text extends HudModule {
		private final List<String> lines = new ArrayList<>();
		private int width;

		protected Text(String name, Category category, String description) { super(name, category, description); }
		protected Text(String name, String description) { this(name, Category.HUD, description); }

		protected abstract void build(LocalPlayer p, List<String> out);

		public final List<String> lines() { return lines; }

		@Override protected void tick() {
			lines.clear();
			build(MC.player, lines);
			width = 0;
			for (String s : lines) width = Math.max(width, MC.font.width(s));
		}
		@Override protected void onStop() { lines.clear(); width = 0; }
		@Override public int width() { return width; }
		@Override public int height() { return lines.size() * 10; }
		protected int color() { return Theme.get().text(); }
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			for (int i = 0; i < lines.size(); i++)
				g.drawString(MC.font, lines.get(i), alignRight ? x + width - MC.font.width(lines.get(i)) : x, y + i * 10, color());
		}
	}

	interface Source { void build(LocalPlayer p, List<String> out); }

	static HudModule text(String name, String description, boolean on, Source source) {
		Text t = new Text(name, description) {
			@Override protected void build(LocalPlayer p, List<String> out) { source.build(p, out); }
		};
		t.enabled = on;
		return t;
	}

	public static final class Clock extends Text {
		private final Setting.Choice style = choice("Style", "24-hour or 12-hour time", "24-hour", "12-hour");
		private final Setting.Toggle seconds = toggle("Seconds", "Shows seconds too", false);
		private DateTimeFormatter format = DateTimeFormatter.ofPattern("HH:mm");
		Clock() { super("Clock", "Shows the real time"); }
		@Override protected void onSettingChanged() {
			boolean full = style.is("24-hour");
			format = DateTimeFormatter.ofPattern((full ? "HH:mm" : "h:mm") + (seconds.on() ? ":ss" : "") + (full ? "" : " a"), Locale.ENGLISH);
		}
		@Override protected void build(LocalPlayer p, List<String> out) { out.add("Time " + LocalTime.now().format(format)); }
	}

	public static final class Coordinates extends Text {
		private final Setting.Toggle other = toggle("Other dimension", "Shows the matching Nether or Overworld position", true);
		Coordinates() { super("Coordinates", "Shows your position"); enabled = true; }
		@Override protected void build(LocalPlayer p, List<String> out) {
			out.add(String.format(Locale.ROOT, "XYZ %.1f %.1f %.1f", p.getX(), p.getY(), p.getZ()));
			if (!other.on()) return;
			var here = p.level().dimension();
			if (here == Level.OVERWORLD) out.add("Nether " + Math.floorDiv(p.getBlockX(), 8) + " " + Math.floorDiv(p.getBlockZ(), 8));
			else if (here == Level.NETHER) out.add("Overworld " + p.getBlockX() * 8 + " " + p.getBlockZ() * 8);
		}
	}

	static void ping(LocalPlayer p, List<String> out) {
		var info = p.connection.getPlayerInfo(p.getUUID());
		if (info != null) out.add("Ping " + info.getLatency() + " ms");
	}

	static void direction(LocalPlayer p, List<String> out) {
		String d = p.getDirection().getName();
		String axis = switch (p.getDirection()) { case NORTH -> "-Z"; case SOUTH -> "+Z"; case WEST -> "-X"; default -> "+X"; };
		out.add("Facing " + Character.toUpperCase(d.charAt(0)) + d.substring(1) + " (" + axis + ")");
	}

	static void effects(LocalPlayer p, List<String> out) {
		for (var e : p.getActiveEffects()) out.add(Component.translatable(e.getDescriptionId()).getString() + " " + (e.getAmplifier() + 1) + "  "
			+ MobEffectUtil.formatDuration(e, 1, p.level().tickRateManager().tickrate()).getString());
	}

	static void light(LocalPlayer p, List<String> out) {
		var at = p.blockPosition();
		out.add("Light " + p.level().getBrightness(LightLayer.BLOCK, at) + " block, " + p.level().getBrightness(LightLayer.SKY, at) + " sky");
	}

	static void biome(LocalPlayer p, List<String> out) {
		p.level().getBiome(p.blockPosition()).unwrapKey()
			.ifPresent(k -> out.add("Biome " + Component.translatable(k.identifier().toLanguageKey("biome")).getString()));
	}

	static void speed(LocalPlayer p, List<String> out) {
		out.add(String.format(Locale.ROOT, "Speed %.1f blocks/s", Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 20));
	}

	/** The real time of day, even while TimeChanger shows another. */
	static void gameTime(LocalPlayer p, List<String> out) {
		long t = p.level().getLevelData().getDayTime(), minutes = Math.floorMod(t + 6000, 24000L) * 60 / 1000;
		// The day number changes at midnight, like the clock beside it.
		out.add(String.format(Locale.ROOT, "Day %d, %02d:%02d", (t + 6000) / 24000 + 1, minutes / 60, minutes % 60));
	}

	static void lookingAt(LocalPlayer p, List<String> out) {
		if (MC.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
			out.add("Looking at " + p.level().getBlockState(b.getBlockPos()).getBlock().getName().getString());
		} else if (MC.hitResult instanceof EntityHitResult e && !e.getEntity().isInvisible()) {
			out.add("Looking at " + e.getEntity().getName().getString());
		}
	}

	private static final net.minecraft.client.Minecraft MC = net.minecraft.client.Minecraft.getInstance();

	public static final class Performance extends Text {
		private final long[] frames = new long[600], sorted = new long[600];
		private int count, ticks, low;
		private long last;
		Performance() { super("Performance", "Shows your slowest frames and memory use"); }
		@Override protected void onStart() { count = ticks = low = 0; last = 0; }
		@Override protected void frame(net.minecraft.world.phys.Vec3 camera, float partial) {
			long now = System.nanoTime();
			if (last != 0) frames[count++ % frames.length] = now - last;
			last = now;
		}
		@Override protected void build(LocalPlayer p, List<String> out) {
			int n = Math.min(count, frames.length);
			if (ticks++ % 20 == 0 && n >= 100) {
				System.arraycopy(frames, 0, sorted, 0, n);
				Arrays.sort(sorted, 0, n);
				low = (int) (1_000_000_000L / Math.max(1, sorted[n - 1 - n / 100]));
			}
			Runtime r = Runtime.getRuntime();
			out.add("1% low " + (low == 0 ? "..." : low + " FPS"));
			out.add("Memory " + (r.totalMemory() - r.freeMemory() >> 20) + " / " + (r.maxMemory() >> 20) + " MB");
		}
	}

	/** Worked out from the time updates every server sends about once a second. */
	public static final class Tps extends Text {
		private final double[] samples = new double[10];
		private int count;
		private long lastNanos, lastTime;
		Tps() { super("TPS", "Estimates server speed. 20 is full speed"); }
		private void clear() { count = 0; lastNanos = 0; }
		@Override protected void onStart() { clear(); }
		@Override protected void onWorldChange() { clear(); }
		public void onTime(long gameTime) {
			long now = System.nanoTime(), ticks = gameTime - lastTime;
			double seconds = (now - lastNanos) / 1e9;
			// Updates that arrive in a burst say nothing about speed.
			if (lastNanos != 0 && ticks > 0 && seconds > 0.2) samples[count++ % samples.length] = Math.min(20, ticks / seconds);
			lastNanos = now;
			lastTime = gameTime;
		}
		@Override protected void build(LocalPlayer p, List<String> out) {
			int n = Math.min(count, samples.length);
			double sum = 0;
			for (int i = 0; i < n; i++) sum += samples[i];
			out.add(n == 0 ? "TPS ..." : String.format(Locale.ROOT, "TPS %.1f", sum / n));
			double quiet = lastNanos == 0 || MC.isPaused() ? 0 : (System.nanoTime() - lastNanos) / 1e9;
			if (quiet > 3) out.add(String.format(Locale.ROOT, "Server quiet for %.0f s", quiet));
		}
	}

	public static final class Armor extends HudModule {
		private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
		private final Setting.Choice show = choice("Show", "Durability as a percentage or as uses left", "Percent", "Uses left");
		private int rows;
		Armor() { super("Armor", Category.HUD, "Shows armour and held items with durability left"); }
		@Override protected void tick() {
			rows = 0;
			for (EquipmentSlot s : SLOTS) if (!MC.player.getItemBySlot(s).isEmpty()) rows++;
		}
		@Override protected void onStop() { rows = 0; }
		@Override public int width() { return rows == 0 ? 0 : 46; }
		@Override public int height() { return rows * 17; }
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			for (EquipmentSlot slot : SLOTS) {
				var item = MC.player.getItemBySlot(slot);
				if (item.isEmpty()) continue;
				g.renderItem(item, alignRight ? x + 30 : x, y);
				if (item.isDamageableItem()) {
					int uses = item.getMaxDamage() - item.getDamageValue(), percent = uses * 100 / item.getMaxDamage();
					String s = show.is("Percent") ? percent + "%" : "" + uses;
					g.drawString(MC.font, s, alignRight ? x + 27 - MC.font.width(s) : x + 19, y + 4, percent <= 10 ? Theme.get().hud() : Theme.get().text());
				}
				y += 17;
			}
		}
	}

	public static final class ModuleList extends Text {
		ModuleList() { super("ModuleList", "Lists running modules"); enabled = right = true; }
		@Override protected int color() { return Theme.get().hud(); }
		@Override protected void build(LocalPlayer p, List<String> out) {
			for (Module m : Modules.ALL) if (m.isActive() && m.category != Category.HUD && m.category != Category.CLIENT) out.add(m.name);
			out.sort(Comparator.comparingInt(s -> -MC.font.width(s)));
		}
	}
}
