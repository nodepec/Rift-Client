package dev.rift.module;

import dev.rift.gui.Theme;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

/** HUD parts that are more than a line of text, or have settings of their own. */
public final class HudExtras {
	private HudExtras() {}

	private static final int PANEL = 0x90000000, CELL = 0x40FFFFFF;

	public static final class Compass extends HudModule {
		private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
		private static final int HEIGHT = 20;
		private final NumberSetting width = number("Width", "Length of the strip", 180, 80, 400, 10), view = number("View", "Degrees it covers", 180, 60, 360, 10);
		private final Setting.Toggle degrees = toggle("Degrees", "Shows your heading as a number", true), places = toggle("Waypoints", "Marks saved places, if Waypoints is on", true);
		Compass() {
			super("Compass", Category.HUD, "Shows a strip with the way you face");
			home = new int[] {1, 0, 0, 3};
		}
		@Override public int width() { return (int) width.get(); }
		@Override public int height() { return HEIGHT; }
		/** Where a direction falls on the strip, or -1 if it is outside. */
		private int at(float yaw, float facing) {
			double part = Mth.wrapDegrees(yaw - facing) / view.get() + 0.5;
			return part < 0.02 || part > 0.98 ? -1 : (int) Math.round(part * width.get());
		}
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			var t = Theme.get();
			float facing = Modules.FREE_LOOK.turns() ? Modules.FREE_LOOK.yaw : Modules.FREECAM.isActive() ? Modules.FREECAM.yaw : MC.player.getYRot();
			g.fill(x, y, x + width(), y + HEIGHT, PANEL);
			for (int d = 0; d < 360; d += 15) {
				int px = at(d, facing);
				if (px < 0) continue;
				if (d % 45 == 0) {
					String s = NAMES[d / 45];
					g.drawString(MC.font, s, x + px - MC.font.width(s) / 2, y + 2, s.length() == 1 ? s.equals("N") ? t.hud() : t.text() : t.muted());
				} else {
					g.fill(x + px, y + 4, x + px + 1, y + 8, t.muted());
				}
			}
			if (places.on() && Modules.WAYPOINTS.isActive()) for (var w : Utility.Waypoints.here()) {
				int px = at((float) Math.toDegrees(Math.atan2(-(w.x() + 0.5 - MC.player.getX()), w.z() + 0.5 - MC.player.getZ())), facing);
				if (px >= 0) g.fill(x + px - 1, y + 12, x + px + 2, y + 15, 0xFF000000 | (w.color() == 0 ? t.hud() : w.color()));
			}
			int middle = x + width() / 2;
			g.fill(middle, y + HEIGHT - 3, middle + 1, y + HEIGHT, t.hud());
			if (!degrees.on()) return;
			String s = Math.floorMod(Math.round(facing) + 180, 360) + "°";
			g.drawString(MC.font, s, middle - MC.font.width(s) / 2, y + HEIGHT + 1, t.text());
		}
	}

	public static final class Keystrokes extends HudModule {
		private static final int KEY = 18, GAP = 2, SIZE = KEY * 3 + GAP * 2;
		private final Setting.Toggle mouse = toggle("Mouse buttons", "Shows both mouse buttons", true), clicks = toggle("Clicks", "Counts your clicks in the last second", false), space = toggle("Jump", "Shows the jump key", true);
		private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
		private boolean leftDown, rightDown;
		Keystrokes() {
			super("Keystrokes", Category.HUD, "Shows the keys you are pressing");
			home = new int[] {2, 2, 3, 84};
		}
		@Override protected void onStop() { left.clear(); right.clear(); }
		@Override protected void frame(Vec3 camera, float partial) {
			boolean l = MC.options.keyAttack.isDown(), r = MC.options.keyUse.isDown();
			long now = System.currentTimeMillis();
			if (l && !leftDown) left.add(now);
			if (r && !rightDown) right.add(now);
			leftDown = l;
			rightDown = r;
			for (var q : List.of(left, right)) while (!q.isEmpty() && now - q.peek() > 1000) q.remove();
		}
		private int rows() { return 2 + (mouse.on() ? 1 : 0); }
		@Override public int width() { return SIZE; }
		@Override public int height() { return rows() * (KEY + GAP) - GAP + (space.on() ? 10 + GAP : 0); }
		private void key(GuiGraphics g, int x, int y, int w, int h, String label, boolean down) {
			g.fill(x, y, x + w, y + h, down ? Theme.get().hud() & 0xFFFFFF | 0xC0000000 : PANEL);
			if (!label.isEmpty()) g.drawString(MC.font, label, x + (w - MC.font.width(label) + 1) / 2, y + (h - 7) / 2, Theme.get().text());
		}
		private static String name(KeyMapping k) {
			String s = k.getTranslatedKeyMessage().getString();
			return s.length() <= 2 ? s.toUpperCase(Locale.ROOT) : s.substring(0, 1);
		}
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			var o = MC.options;
			int step = KEY + GAP;
			key(g, x + step, y, KEY, KEY, name(o.keyUp), o.keyUp.isDown());
			key(g, x, y + step, KEY, KEY, name(o.keyLeft), o.keyLeft.isDown());
			key(g, x + step, y + step, KEY, KEY, name(o.keyDown), o.keyDown.isDown());
			key(g, x + step * 2, y + step, KEY, KEY, name(o.keyRight), o.keyRight.isDown());
			y += step * 2;
			if (mouse.on()) {
				int half = (SIZE - GAP) / 2;
				key(g, x, y, half, KEY, clicks.on() ? "" + left.size() : "L", o.keyAttack.isDown());
				key(g, x + half + GAP, y, half, KEY, clicks.on() ? "" + right.size() : "R", o.keyUse.isDown());
				y += step;
			}
			if (!space.on()) return;
			key(g, x, y, SIZE, 10, "", o.keyJump.isDown());
			g.fill(x + SIZE / 3, y + 4, x + SIZE * 2 / 3, y + 6, Theme.get().text());
		}
	}

	public static final class InventoryView extends HudModule {
		private static final int SLOT = 18;
		private final Setting.Toggle hideEmpty = toggle("Hide when empty", "Shows nothing while you carry nothing", true);
		private boolean any;
		private ItemStack[] made;
		/** What is in a slot, or an example if there is nothing in any. */
		private ItemStack slot(int i) {
			if (!samples || any) return MC.player.getInventory().getItem(i + 9);
			if (made == null) made = new ItemStack[] {new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.OAK_LOG, 32), new ItemStack(Items.TORCH, 48), new ItemStack(Items.BREAD, 12), new ItemStack(Items.IRON_INGOT, 8),
				new ItemStack(Items.ENDER_PEARL, 5), new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.SPYGLASS)};
			return i % 2 == 0 && i / 2 < made.length ? made[i / 2] : ItemStack.EMPTY;
		}
		InventoryView() {
			super("Inventory", Category.HUD, "Shows what you carry without opening it");
			home = new int[] {2, 2, 3, 26};
		}
		@Override protected void tick() {
			any = false;
			for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE; i++) any |= !MC.player.getInventory().getItem(i).isEmpty();
		}
		@Override public int width() { return any || samples || !hideEmpty.on() ? 9 * SLOT : 0; }
		@Override public int height() { return 3 * SLOT; }
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			g.fill(x, y, x + 9 * SLOT, y + 3 * SLOT, PANEL);
			for (int i = 0; i < 27; i++) {
				ItemStack item = slot(i);
				int sx = x + i % 9 * SLOT + 1, sy = y + i / 9 * SLOT + 1;
				if (item.isEmpty()) continue;
				g.renderItem(item, sx, sy);
				g.renderItemDecorations(MC.font, item, sx, sy);
			}
		}
	}

	public static final class ItemCounter extends HudModule {
		private record Count(ItemStack icon, int n) {}
		private final Setting.Toggle held = toggle("Held item", "Counts what is in your hand", true), ammo = toggle("Arrows", "Counts arrows while you hold a bow or crossbow", true);
		private final Setting.Names items = names("Also count", "Items to count at all times", BuiltInRegistries.ITEM);
		private final Setting.Choice layout = choice("Layout", "How the counts are laid out", "Down", "Across");
		private List<Count> counts = List.of(), made;
		private int width;
		/** The counts, or an example if there are none. */
		private List<Count> listed() {
			if (!samples || !counts.isEmpty()) return counts;
			if (made == null) made = List.of(new Count(new ItemStack(Items.TORCH), 48), new Count(new ItemStack(Items.ARROW), 128), new Count(new ItemStack(Items.BREAD), 12));
			return made;
		}
		ItemCounter() { super("ItemCounter", Category.HUD, "Counts items across your whole inventory"); }
		private void count(List<Count> out, ItemStack icon) {
			if (icon.isEmpty() || out.stream().anyMatch(c -> c.icon.is(icon.getItem()))) return;
			int n = 0;
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) if (MC.player.getInventory().getItem(i).is(icon.getItem())) n += MC.player.getInventory().getItem(i).getCount();
			if (MC.player.getOffhandItem().is(icon.getItem())) n += MC.player.getOffhandItem().getCount();
			out.add(new Count(icon, n));
		}
		/** What is shown, such as "torch 12". */
		public List<String> shown() { return counts.stream().map(c -> BuiltInRegistries.ITEM.getKey(c.icon.getItem()).getPath() + " " + c.n).toList(); }
		@Override protected void onStop() { counts = List.of(); }
		@Override protected void tick() {
			List<Count> out = new ArrayList<>();
			ItemStack hand = MC.player.getMainHandItem();
			// One of a kind, such as a sword, needs no count.
			if (held.on() && hand.getMaxStackSize() > 1) count(out, hand.copyWithCount(1));
			if (ammo.on() && (hand.is(Items.BOW) || hand.is(Items.CROSSBOW))) count(out, Items.ARROW.getDefaultInstance());
			items.ids().stream().sorted().forEach(id -> BuiltInRegistries.ITEM.getOptional(id).map(Item::getDefaultInstance).ifPresent(i -> count(out, i)));
			counts = out;
			width = width(out);
		}
		private int width(List<Count> of) {
			int width = 0;
			for (Count c : of) width = layout.is("Down") ? Math.max(width, wide(c)) : width + wide(c) + 4;
			return width;
		}
		private static int wide(Count c) { return 19 + MC.font.width("" + c.n); }
		@Override public int width() { return samples ? width(listed()) : counts.isEmpty() ? 0 : width; }
		@Override public int height() { return layout.is("Down") ? listed().size() * 17 : 17; }
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			int width = width();
			for (Count c : listed()) {
				int at = alignRight && layout.is("Down") ? x + width - wide(c) : x;
				g.renderItem(c.icon, at, y);
				g.drawString(MC.font, "" + c.n, at + 19, y + 4, c.n == 0 ? Theme.get().muted() : Theme.get().text());
				if (layout.is("Down")) y += 17;
				else x += wide(c) + 4;
			}
		}
	}

	public static final class PlayerModel extends HudModule {
		private static final int WIDE = 40, HIGH = 62;
		private final Setting.Choice turn = choice("Turns", "Whether the model turns its head as you do", "With you", "Still");
		private float lean;
		PlayerModel() {
			super("PlayerModel", Category.HUD, "Shows your own player, with what you wear");
			home = new int[] {2, 1, 6, 0};
		}
		@Override public int width() { return WIDE; }
		@Override public int height() { return HIGH; }
		@Override public void draw(GuiGraphics g, int x, int y, boolean alignRight) {
			// The model is drawn into a picture of its own that knows nothing of our scale, so work out where that lands in the game's units.
			Vector2f a = g.pose().transformPosition(new Vector2f(x, y)), b = g.pose().transformPosition(new Vector2f(x + WIDE, y + HIGH));
			float mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2;
			if (turn.is("With you")) {
				lean = Mth.lerp(0.1f, lean, Mth.clamp(Mth.wrapDegrees(MC.player.getYHeadRot() - MC.player.yBodyRot), -60, 60));
				mx -= lean;
				my += MC.player.getXRot() * 0.6f;
			} else {
				mx += 14;
			}
			int size = Math.round((b.y - a.y) * 0.42f);
			g.pose().pushMatrix();
			g.pose().identity();
			InventoryScreen.renderEntityInInventoryFollowsMouse(g, Math.round(a.x), Math.round(a.y), Math.round(b.x), Math.round(b.y), size, 0.0625f, mx, my, MC.player);
			g.pose().popMatrix();
		}
	}

	/** Counts from when you joined this server or world, whether or not it is showing. */
	public static final class Session extends HudModules.Text {
		private final Setting.Toggle time = toggle("Time", "How long you have been here", true), walked = toggle("Distance", "How far you have travelled while this was on", true), deaths = toggle("Deaths", "How many times you died while this was on", false);
		private static long since;
		private static ClientPacketListener on;
		private double distance;
		private int died;
		private boolean dead;
		private ClientPacketListener counting;
		Session() { super("Session", "Shows how long you have played, and how far you went"); }
		@Override protected List<String> sample() { return List.of("Played 24:10", "Travelled 850 m"); }
		/** Every tick, so the time is right when this is switched on later. */
		static void watch() {
			if (MC.getConnection() == on) return;
			on = MC.getConnection();
			since = System.currentTimeMillis();
		}
		@Override protected void build(LocalPlayer p, List<String> out) {
			if (counting != MC.getConnection()) {
				counting = MC.getConnection();
				distance = died = 0;
				dead = false;
			}
			double step = Math.sqrt(Mth.square(p.getX() - p.xo) + Mth.square(p.getY() - p.yo) + Mth.square(p.getZ() - p.zo));
			// More than this in a tick is a teleport.
			if (step < 10) distance += step;
			if (p.isDeadOrDying() && !dead) died++;
			dead = p.isDeadOrDying();
			long s = (System.currentTimeMillis() - since) / 1000;
			if (time.on()) out.add("Played " + (s >= 3600 ? s / 3600 + ":" + String.format("%02d", s / 60 % 60) : "" + s / 60) + ":" + String.format("%02d", s % 60));
			if (walked.on()) out.add("Travelled " + (distance < 1000 ? (int) distance + " m" : String.format(Locale.ROOT, "%.1f km", distance / 1000)));
			if (deaths.on()) out.add("Deaths " + died);
		}
	}

	public static final class Flight extends HudModules.Text {
		Flight() {
			super("Flight", "Shows speed, height and elytra wear while you glide");
			example = List.of("Gliding 31 blocks/s", "Height 142, falling 3.2", "Pitch -6°", "Elytra 6:40 left");
		}
		@Override protected void build(LocalPlayer p, List<String> out) {
			if (!p.isFallFlying()) return;
			Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
			out.add(String.format(Locale.ROOT, "Gliding %.0f blocks/s", v.length() * 20));
			out.add(String.format(Locale.ROOT, "Height %.0f, %s %.1f", p.getY(), v.y < 0 ? "falling" : "rising", Math.abs(v.y) * 20));
			out.add(String.format(Locale.ROOT, "Pitch %.0f°", -p.getXRot()));
			ItemStack wings = p.getItemBySlot(EquipmentSlot.CHEST);
			if (wings.isDamageableItem()) {
				int left = wings.getMaxDamage() - wings.getDamageValue() - 1;
				// Gliding wears it by one a second.
				out.add("Elytra " + left / 60 + ":" + String.format("%02d", left % 60) + " left");
			}
		}
	}

	public static final class Server extends HudModules.Text {
		private final Setting.Toggle address = toggle("Address", "Shows the address. Leave it off if others can see your screen", false), players = toggle("Players", "Shows how many are in the player list", true),
			software = toggle("Software", "Shows what the server says it runs", false);
		Server() { super("Server", "Shows the server you are on"); }
		@Override protected void build(LocalPlayer p, List<String> out) {
			var server = MC.getCurrentServer();
			out.add(server == null ? "Single-player" : address.on() ? server.ip : server.name);
			if (players.on() && server != null) out.add("Players " + p.connection.getListedOnlinePlayers().size());
			if (software.on() && p.connection.serverBrand() != null) out.add("Runs " + p.connection.serverBrand());
		}
	}

	public static final class CustomText extends HudModules.Text {
		private static final Pattern PART = Pattern.compile("\\{([a-z]+)}");
		private final Setting.Text text = text("Text", "Can hold {name} {fps} {ping} {tps} {x} {y} {z} {biome} {day} {time} {held}. Use | for a new line", "Hello {name}");
		CustomText() { super("CustomText", "Shows a line you write yourself"); example = List.of("Your text"); }
		@Override protected void build(LocalPlayer p, List<String> out) {
			for (String line : text.text().split("\\|")) {
				String s = PART.matcher(line).replaceAll(m -> Matcher.quoteReplacement(value(m.group(1), p)));
				if (!s.isBlank()) out.add(s.strip());
			}
		}
		private static String value(String what, LocalPlayer p) {
			return switch (what) {
				case "name" -> p.getGameProfile().name();
				case "fps" -> "" + MC.getFps();
				case "ping" -> last(HudModules::ping, p, "Ping ");
				case "tps" -> Modules.TPS.rate();
				case "x" -> "" + p.getBlockX();
				case "y" -> "" + p.getBlockY();
				case "z" -> "" + p.getBlockZ();
				case "biome" -> last(HudModules::biome, p, "Biome ");
				case "day" -> "" + (p.level().getLevelData().getDayTime() / 24000 + 1);
				case "time" -> java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
				case "held" -> p.getMainHandItem().isEmpty() ? "nothing" : p.getMainHandItem().getHoverName().getString();
				// Left as typed, so a mistake can be seen.
				default -> "{" + what + "}";
			};
		}
		private static String last(HudModules.Source from, LocalPlayer p, String label) {
			List<String> out = new ArrayList<>();
			from.build(p, out);
			return out.isEmpty() ? "?" : out.getFirst().replace(label, "");
		}
	}
}
