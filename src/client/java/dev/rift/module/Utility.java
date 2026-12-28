package dev.rift.module;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.rift.Config;
import dev.rift.Config.Waypoint;
import dev.rift.Profiles;
import dev.rift.RiftClient;
import dev.rift.gui.ContainerPreview;
import dev.rift.gui.MapPreview;
import dev.rift.gui.Theme;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Conveniences built only from what the game already shows you. Messages here appear on this screen only. */
public final class Utility {
	private Utility() {}

	static void tell(String text) {
		if (Module.MC.player != null) Module.MC.player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE), false);
	}

	public static final class Waypoints extends HudModules.Text {
		private static final String[] ARROWS = {"↑", "↑→", "→", "↓→", "↓", "←↓", "←", "←↑"};
		/** Far markers are drawn this close, or they would be clipped. */
		private static final double REACH = 32;
		private record Marker(String label, Vec3 at, int color) {}

		private final NumberSetting listed = number("List", "How many of the nearest to list on the HUD", 6, 0, 20, 1);
		private final Setting.Toggle markers = toggle("Markers", "Shows them in the world", true);
		private final NumberSetting range = number("Range", "Hides markers further off, in blocks. 0 shows all", 0, 0, 5000, 100);
		private final Setting.Toggle beams = toggle("Beams", "Draws a tall line at each place", false);
		private final Setting.Key quick = add(new Setting.Key("Save key", "Saves where you stand, as Place 1, Place 2 and so on", -1));
		private final List<Marker> shown = new ArrayList<>();

		Waypoints() {
			super("Waypoints", Category.UTILITY, "Shows saved places. Add them here or with /wp add <name>");
			example = List.of("↑ Home 120m", "→ Village 340m");
		}

		private void saveHere() {
			if (MC.player == null) return;
			int n = 1;
			while (named("Place " + n)) n++;
			put("Place " + n, MC.player.blockPosition(), 0);
			tell("Saved Place " + n + ". For a name of your own, use /wp add <name>");
		}
		private static boolean named(String name) { return here().stream().anyMatch(w -> w.name().equalsIgnoreCase(name)); }

		@Override protected void onKey(int key) { if (key == quick.get()) saveHere(); }

		/** The places come and go, so their rows are made each time. */
		@Override public List<Setting> settings() {
			List<Setting> out = new ArrayList<>(super.settings());
			out.add(new Setting.Button("Save this spot", "Saves where you stand", this::saveHere));
			if (MC.level == null || here().isEmpty()) return out;
			out.add(REMOVE);
			for (Waypoint w : here()) out.add(new Setting.Button("Remove " + w.name(), "At " + w.x() + " " + w.y() + " " + w.z() + ". This cannot be undone", () -> remove(w.name())));
			return out;
		}
		/** One object, as the menu remembers which groups are open. */
		private static final Setting.Group REMOVE = new Setting.Group("Remove a place", "Places saved in this dimension");

		public static List<Waypoint> here() { return Config.waypoints.getOrDefault(Worlds.key(), List.of()); }

		/** Single-player waypoints from DetectLab were saved under the world's name. The first world of that name takes them. */
		static void claimOld() {
			String old = Worlds.oldKey(), key = Worlds.key();
			if (old == null || !Config.oldWaypointKeys.remove(old)) return;
			if (!old.equals(key)) {
				List<Waypoint> moved = Config.waypoints.remove(old);
				if (moved != null) Config.waypoints.computeIfAbsent(key, k -> new ArrayList<>()).addAll(moved);
			}
			Config.markDirty();
		}

		static void put(String name, BlockPos at, int color) {
			List<Waypoint> all = Config.waypoints.computeIfAbsent(Worlds.key(), k -> new ArrayList<>());
			all.removeIf(w -> w.name().equalsIgnoreCase(name));
			all.add(new Waypoint(name, at.getX(), at.getY(), at.getZ(), color));
			Config.markDirty();
		}

		static boolean remove(String name) {
			List<Waypoint> all = Config.waypoints.get(Worlds.key());
			boolean gone = all != null && all.removeIf(w -> w.name().equalsIgnoreCase(name));
			if (gone) Config.markDirty();
			return gone;
		}

		private static double distance(Waypoint w, LocalPlayer p) { return Math.hypot(w.x() + 0.5 - p.getX(), w.z() + 0.5 - p.getZ()); }

		@Override protected void onStop() {
			super.onStop();
			shown.clear();
		}

		@Override protected void build(LocalPlayer p, List<String> out) {
			shown.clear();
			List<Waypoint> all = new ArrayList<>(here());
			all.sort(Comparator.comparingDouble(w -> distance(w, p)));
			for (Waypoint w : all) {
				int d = (int) distance(w, p);
				if (out.size() < listed.get()) {
					double angle = Math.toDegrees(Math.atan2(-(w.x() + 0.5 - p.getX()), w.z() + 0.5 - p.getZ())) - p.getYRot();
					out.add(ARROWS[Math.floorMod(Math.round(Mth.wrapDegrees((float) angle) / 45), 8)] + " " + w.name() + " " + d + "m");
				}
				if (markers.on() && (range.get() == 0 || d <= range.get()))
					shown.add(new Marker(w.name() + " " + d + "m", new Vec3(w.x() + 0.5, w.y() + 1.5, w.z() + 0.5), w.color()));
			}
		}

		@Override protected void frame(Vec3 camera, float partial) {
			if (MC.options.hideGui) return;
			for (Marker m : shown) {
				Vec3 to = m.at.subtract(camera);
				double d = to.length(), near = Math.min(d, REACH);
				if (d < 2) continue;
				int color = 0xFF000000 | (m.color == 0 ? Theme.get().hud() : m.color);
				if (beams.on()) {
					// Drawn close like the label, and as tall as it would look from here.
					Vec3 foot = camera.add(new Vec3(to.x, 0, to.z).scale(Math.min(1, REACH / Math.max(0.1, Math.hypot(to.x, to.z)))));
					Gizmos.line(foot.add(0, -REACH, 0), foot.add(0, REACH * 2, 0), color & 0xFFFFFF | 0xA0000000, 3).setAlwaysOnTop();
				}
				Gizmos.billboardText(m.label, camera.add(to.scale(near / d)), TextGizmo.Style.forColorAndCentered(color).withScale((float) (near * 0.045))).setAlwaysOnTop();
			}
		}
	}

	public static final class ChatTimestamps extends Module {
		private final Setting.Choice style = choice("Style", "24-hour or 12-hour time", "24-hour", "12-hour");
		ChatTimestamps() { super("ChatTimestamps", Category.CHAT, "Adds the time to chat messages"); }
		public Component stamp(Component message) {
			String time = LocalTime.now().format(DateTimeFormatter.ofPattern(style.is("24-hour") ? "HH:mm" : "h:mm a", Locale.ENGLISH));
			return Component.empty().append(Component.literal("[" + time + "] ").withStyle(ChatFormatting.GRAY)).append(message);
		}
	}

	public static final class DeathPoint extends Module {
		private boolean wasDead;
		DeathPoint() { super("DeathPoint", Category.UTILITY, "Tells you where you died and saves a waypoint"); }
		@Override protected void tick() {
			boolean dead = MC.player.isDeadOrDying();
			if (dead && !wasDead) {
				var at = MC.player.blockPosition();
				Waypoints.put("Last death", at, 0xFF5555);
				tell("You died at " + at.getX() + " " + at.getY() + " " + at.getZ());
			}
			wasDead = dead;
		}
	}

	public static final class DurabilityWarning extends Module {
		private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
		private final NumberSetting percent = number("Percent", "Warns at this much durability left", 10, 1, 50, 1);
		private final Setting.Choice where = choice("Show in", "Where the warning appears", "Chat", "Above hotbar");
		private final Setting.Toggle sound = toggle("Sound", "Plays a note too", true);
		/** What was last warned about in each slot. */
		private final ItemStack[] warned = new ItemStack[SLOTS.length];
		DurabilityWarning() { super("DurabilityWarning", Category.UTILITY, "Warns when gear is about to break"); }
		@Override protected void onStart() { java.util.Arrays.fill(warned, null); }
		@Override protected void tick() {
			for (int i = 0; i < SLOTS.length; i++) {
				ItemStack item = MC.player.getItemBySlot(SLOTS[i]), before = warned[i];
				int left = item.getMaxDamage() - item.getDamageValue();
				if (!item.isDamageableItem() || left * 100.0 / item.getMaxDamage() > percent.get()) {
					warned[i] = null;
					continue;
				}
				// The same tool only wears a little at a time. Anything else is another tool.
				int worn = before == null ? -1 : item.getDamageValue() - before.getDamageValue();
				boolean same = before != null && before.is(item.getItem()) && worn >= 0 && worn <= 10;
				if (!same || worn > 0) warned[i] = item.copy();
				if (same) continue;
				String text = item.getHoverName().getString() + " is about to break: " + left + " uses left";
				if (where.is("Chat")) tell(text);
				else MC.gui.setOverlayMessage(Component.literal(text), false);
				if (sound.on()) MC.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 0.7f));
			}
		}
	}

	public static final class JoinNotifier extends Module {
		/** More than this at once is the server moving people, not people coming and going. */
		private static final int CROWD = 5;
		private ClientPacketListener connection;
		private Set<String> known;
		private int ticks;
		JoinNotifier() { super("JoinNotifier", Category.CHAT, "Says when players appear in or leave the tab list"); }
		private void restart() { known = null; ticks = 0; }
		@Override protected void onStart() { restart(); }
		@Override protected void onWorldChange() { restart(); }
		@Override protected void tick() {
			if (connection != MC.getConnection()) {
				connection = MC.getConnection();
				restart();
			}
			// The list fills over the first moments after joining.
			if (connection == null || ++ticks % 20 != 0 || ticks < 60) return;
			Set<String> now = new HashSet<>();
			for (var p : connection.getListedOnlinePlayers()) now.add(p.getProfile().name());
			if (known != null) {
				report(now, known, "joined");
				report(known, now, "left");
			}
			known = now;
		}
		private static void report(Set<String> in, Set<String> notIn, String what) {
			List<String> names = in.stream().filter(n -> !notIn.contains(n)).toList();
			if (names.size() > CROWD) tell(names.size() + " players " + what);
			else for (String n : names) tell(n + " " + what);
		}
	}

	public static final class Tooltips extends Module {
		private final Setting.Toggle durability = toggle("Durability", "Shows uses left", true), food = toggle("Food", "Shows hunger and saturation", true),
			contents = toggle("Containers", "Shows what is inside shulker boxes", true), maps = toggle("Maps", "Shows the picture of maps you have seen", true),
			fuel = toggle("Fuel", "Shows how many items it smelts", false), repair = toggle("Repair cost", "Shows the extra levels an anvil asks for past repairs", false);
		Tooltips() { super("BetterTooltips", Category.UTILITY, "Adds more to item tooltips"); }
		public Optional<TooltipComponent> picture(ItemStack item) {
			Optional<TooltipComponent> inside = isActive() && contents.on() ? ContainerPreview.of(item) : Optional.empty();
			return inside.isPresent() || !isActive() || !maps.on() ? inside : MapPreview.of(item);
		}
		private void add(ItemStack item, boolean advanced, List<Component> lines) {
			if (!isActive()) return;
			// Vanilla's advanced tooltips (F3+H) already show durability.
			if (durability.on() && item.isDamageableItem() && !advanced)
				lines.add(Component.literal("Durability: " + (item.getMaxDamage() - item.getDamageValue()) + " / " + item.getMaxDamage()).withStyle(ChatFormatting.GRAY));
			var f = item.get(DataComponents.FOOD);
			if (food.on() && f != null)
				lines.add(Component.literal(String.format(Locale.ROOT, "Food: %d, saturation: %.1f", f.nutrition(), f.saturation())).withStyle(ChatFormatting.GRAY));
			int burns = fuel.on() && MC.level != null ? MC.level.fuelValues().burnDuration(item) : 0, cost = item.getOrDefault(DataComponents.REPAIR_COST, 0);
			// A furnace takes 200 ticks for each item.
			if (burns > 0) lines.add(Component.literal("Fuel: smelts " + (burns % 200 == 0 ? "" + burns / 200 : String.format(Locale.ROOT, "%.1f", burns / 200.0))).withStyle(ChatFormatting.GRAY));
			if (repair.on() && cost > 0) lines.add(Component.literal("Repair cost: " + cost + (cost == 1 ? " level more" : " levels more")).withStyle(ChatFormatting.GRAY));
		}
	}

	/** Hides the interface for one frame, saves the picture, and switches itself off. */
	public static final class CleanScreenshot extends Module {
		private boolean hidden;
		private int frames;
		CleanScreenshot() { super("CleanScreenshot", Category.UTILITY, "Takes one screenshot without the HUD or hand. Set a key"); }
		@Override protected void onStart() {
			hidden = MC.options.hideGui;
			MC.options.hideGui = true;
			frames = 0;
		}
		@Override protected void onStop() { MC.options.hideGui = hidden; }
		@Override protected void frame(Vec3 camera, float partial) { frames++; }
		@Override protected void tick() {
			// With a menu open the picture would show the menu, so wait for it to close.
			if (MC.screen != null) frames = 0;
			// Ticks come between frames, so after one the picture on screen is complete.
			if (frames < 1) return;
			enabled = false;
			Screenshot.grab(MC.gameDirectory, MC.getMainRenderTarget(), m -> MC.execute(() -> MC.gui.getChat().addMessage(m)));
		}
	}

	public static void register() {
		ItemTooltipCallback.EVENT.register((item, context, type, lines) -> Modules.TOOLTIPS.guarded(() -> Modules.TOOLTIPS.add(item, type.isAdvanced(), lines)));
		TooltipComponentCallback.EVENT.register(c -> c instanceof ContainerPreview p ? p : c instanceof MapPreview m ? m : null);
		Tweaks.Reconnect.register();
		// Client commands: these are handled here and never reach the server.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
			dispatcher.register(literal("wp")
				.then(literal("add").then(argument("name", StringArgumentType.greedyString()).executes(c ->
					added(StringArgumentType.getString(c, "name"), c.getSource().getPlayer().blockPosition()))))
				.then(literal("addat").then(argument("x", IntegerArgumentType.integer()).then(argument("y", IntegerArgumentType.integer())
					.then(argument("z", IntegerArgumentType.integer()).then(argument("name", StringArgumentType.greedyString()).executes(c ->
						added(StringArgumentType.getString(c, "name"), new BlockPos(IntegerArgumentType.getInteger(c, "x"),
							IntegerArgumentType.getInteger(c, "y"), IntegerArgumentType.getInteger(c, "z")))))))))
				.then(literal("remove").then(argument("name", StringArgumentType.greedyString())
					.suggests((c, b) -> SharedSuggestionProvider.suggest(Waypoints.here().stream().map(Waypoint::name), b)).executes(c -> {
						String name = StringArgumentType.getString(c, "name");
						tell(Waypoints.remove(name) ? "Removed " + name : "No waypoint called " + name);
						return 1;
					})))
				.then(literal("list").executes(c -> {
					if (Waypoints.here().isEmpty()) tell("No waypoints in this dimension");
					for (Waypoint w : Waypoints.here()) tell(w.name() + ": " + w.x() + " " + w.y() + " " + w.z());
					return 1;
				})));
			dispatcher.register(literal("rift").executes(c -> {
				RiftClient.openNext = true;
				return 1;
			}).then(literal("toggle").then(argument("module", StringArgumentType.word())
				.suggests((c, b) -> SharedSuggestionProvider.suggest(Modules.ALL.stream().filter(m -> !m.alwaysOn).map(m -> m.name), b)).executes(c -> {
					String name = StringArgumentType.getString(c, "module");
					Module m = Modules.ALL.stream().filter(k -> !k.alwaysOn && k.name.equalsIgnoreCase(name)).findFirst().orElse(null);
					if (m != null) m.toggle();
					tell(m == null ? "No module called " + name : m.name + (m.enabled ? " is on" : " is off"));
					return 1;
				}))).then(literal("profile")
				.then(literal("save").then(profile(Profiles::save)))
				.then(literal("load").then(profile(Profiles::load)))
				.then(literal("delete").then(profile(Profiles::delete)))
				.then(literal("undo").executes(c -> {
					tell(Profiles.undo());
					return 1;
				}))
				.then(literal("list").executes(c -> {
					tell(Profiles.names().isEmpty() ? "No profiles yet" : "Profiles: " + String.join(", ", Profiles.names()));
					return 1;
				}))));
		});
	}

	private static int added(String name, BlockPos at) {
		Waypoints.put(name, at, 0);
		tell("Saved waypoint " + name + (Modules.WAYPOINTS.isActive() ? "" : ". Turn on Waypoints to see it"));
		return 1;
	}

	private static com.mojang.brigadier.builder.ArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource, ?> profile(java.util.function.UnaryOperator<String> action) {
		return argument("name", StringArgumentType.greedyString()).suggests((c, b) -> SharedSuggestionProvider.suggest(Profiles.names(), b)).executes(c -> {
			tell(action.apply(StringArgumentType.getString(c, "name")));
			return 1;
		});
	}
}
