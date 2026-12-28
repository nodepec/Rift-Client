package dev.rift.module;

import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Small changes to what the game already does. */
public final class Tweaks {
	private Tweaks() {}

	public static final class ToolSaver extends Module {
		private final NumberSetting uses = number("Uses left", "Stops mining with a tool at this many uses", 5, 1, 100, 1);
		private long told;
		ToolSaver() { super("ToolSaver", Category.UTILITY, "Stops you mining with a tool that is about to break"); }
		/** Only mining a block. It never holds back a hit on a creature. */
		public boolean stops() {
			if (!isActive() || MC.player == null || MC.player.isCreative() || !(MC.hitResult instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return false;
			ItemStack item = MC.player.getMainHandItem();
			int left = item.getMaxDamage() - item.getDamageValue();
			if (!item.isDamageableItem() || left > uses.get()) return false;
			long now = System.currentTimeMillis();
			if (now - told > 1000) {
				told = now;
				MC.gui.setOverlayMessage(Component.literal("Saved your " + item.getHoverName().getString() + ": " + left + (left == 1 ? " use left" : " uses left")), false);
			}
			return true;
		}
	}

	public static final class ItemHighlight extends Module {
		private final Setting.Names items = names("Items", "Names with commas between, such as diamond, bread", BuiltInRegistries.ITEM);
		private final Setting.Toggle same = toggle("Same as pointed at", "Marks every stack of the item under the mouse", true);
		private final Setting.Color color = color("Colour", "Colour behind those items", 0xFFD040);
		private final Setting.Choice style = choice("Style", "Colour the chosen items, or darken the rest", "Colour", "Darken others");
		private final NumberSetting strength = number("Strength", "In percent", 55, 10, 90, 5);
		/** The item under the mouse, in the screen being drawn. */
		private ItemStack pointed = ItemStack.EMPTY;
		ItemHighlight() { super("ItemHighlight", Category.UTILITY, "Marks chosen items in chests and your inventory"); }
		@Override protected void onStop() { pointed = ItemStack.EMPTY; }
		public void point(Slot under) { pointed = under == null ? ItemStack.EMPTY : under.getItem(); }
		public boolean marks(ItemStack item) {
			return !item.isEmpty() && (same.on() && item.is(pointed.getItem()) || items.has(BuiltInRegistries.ITEM.getKey(item.getItem())));
		}
		public void behind(GuiGraphics g, Slot s) {
			if (isActive() && style.is("Colour") && marks(s.getItem())) g.fill(s.x, s.y, s.x + 16, s.y + 16, color.argb(strength.get() / 100));
		}
		public void over(GuiGraphics g, Slot s) {
			// With nothing chosen or pointed at there is nothing to stand out from.
			if (isActive() && style.is("Darken others") && (!items.ids().isEmpty() || same.on() && !pointed.isEmpty()) && !marks(s.getItem()))
				g.fill(s.x, s.y, s.x + 16, s.y + 16, (int) (strength.get() * 2.55) << 24);
		}
	}

	public static final class SoundFilter extends Module {
		private record Kind(Setting.Toggle on, List<String> starts) {}
		private final List<Kind> kinds = List.of(
			kind("Rain", "Falling rain", "weather.rain"), kind("Thunder", "Thunder", "entity.lightning_bolt.thunder"),
			kind("Portals", "The hum of Nether portals", "block.portal.ambient"), kind("Villagers", "Villagers talking", "entity.villager.", "entity.wandering_trader."),
			kind("Endermen", "Endermen, with their scream", "entity.enderman."), kind("Bats", "Bats", "entity.bat."), kind("Water and lava", "Flowing water and popping lava", "block.water.ambient", "block.lava."),
			kind("Pistons", "Pistons moving", "block.piston."), kind("Minecarts", "Minecarts rolling", "entity.minecart."), kind("Anvils", "Anvils", "block.anvil."),
			kind("Note blocks", "Note blocks", "block.note_block."), kind("Fireworks", "Firework rockets", "entity.firework_rocket."), kind("Cave sounds", "The eerie sounds of caves", "ambient.cave"));
		private final Setting.Names more = names("Also mute", "Sound names with commas between, such as entity.cow.ambient", BuiltInRegistries.SOUND_EVENT);
		private final Setting.Toggle tell = toggle("Show names", "Shows the name of each sound above the hotbar, so you can mute it", false);
		private int muted;
		SoundFilter() { super("SoundFilter", Category.UTILITY, "Mutes the sounds you choose"); }
		private Kind kind(String name, String what, String... starts) { return new Kind(toggle(name, "Mutes: " + what.toLowerCase(java.util.Locale.ROOT), false), List.of(starts)); }
		public int muted() { return muted; }
		public boolean mutes(Identifier sound) {
			if (!isActive() || sound == null) return false;
			boolean yes = more.has(sound);
			if (sound.getNamespace().equals("minecraft")) for (Kind k : kinds) yes |= k.on.on() && k.starts.stream().anyMatch(sound.getPath()::startsWith);
			if (yes) muted++;
			else if (tell.on() && !sound.getPath().startsWith("ui.")) {
				String name = sound.getNamespace().equals("minecraft") ? sound.getPath() : sound.toString();
				MC.execute(() -> MC.gui.setOverlayMessage(Component.literal("Sound: " + name), false));
			}
			return yes;
		}
	}

	public static final class BetterTab extends Module {
		private final Setting.Toggle ping = toggle("Ping numbers", "Shows milliseconds in place of bars", true), self = toggle("Mark yourself", "Colours your own name", true);
		private final Setting.Color color = color("Your colour", "Colour of your own name", 0xFFD75E);
		private final NumberSetting most = number("Most players", "The game shows 80 at most", 200, 80, 500, 10), rows = number("Rows", "Players in one column. The game uses 20", 20, 10, 40, 1);
		BetterTab() { super("BetterTab", Category.UTILITY, "Improves the player list on Tab"); }
		public long most(long vanilla) { return isActive() ? (long) most.get() : vanilla; }
		public int rows(int vanilla) { return isActive() ? (int) rows.get() : vanilla; }
		/** Numbers need more room than bars. */
		public int room(int vanilla) { return isActive() && ping.on() ? vanilla + 12 : vanilla; }
		public Component name(PlayerInfo who, Component shown) {
			return isActive() && self.on() && MC.player != null && who.getProfile().id().equals(MC.player.getUUID()) ? Component.empty().append(shown).withColor(color.argb() & 0xFFFFFF) : shown;
		}
		/** True if it drew the ping. */
		public boolean ping(GuiGraphics g, int right, int y, int ms) {
			if (!isActive() || !ping.on()) return false;
			String s = ms < 0 ? "?" : "" + Math.min(ms, 9999);
			g.drawString(MC.font, s, right - 1 - MC.font.width(s), y, ms < 0 ? 0xFFA0A0A0 : ms < 100 ? 0xFF7CE38B : ms < 250 ? 0xFFFFD75E : 0xFFFF7B72);
			return true;
		}
	}

	public static final class Reconnect extends Module {
		private static ServerData last;
		Reconnect() { super("Reconnect", Category.UTILITY, "Adds a button to join the same server again after you are disconnected"); enabled = true; }
		public static void remember(ServerData server) { last = server; }
		/** Always listening, as this screen only shows once you have left the world and modules have stopped. */
		static void register() {
			ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
				if (!(screen instanceof DisconnectedScreen) || !Modules.RECONNECT.enabled || last == null || last.isRealm()) return;
				int low = 0;
				for (AbstractWidget b : Screens.getButtons(screen)) low = Math.max(low, b.getY() + b.getHeight());
				ServerData to = last;
				Screens.getButtons(screen).add(Button.builder(Component.literal("Reconnect"), b ->
					ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(to.ip), to, false, null))
					.bounds(w / 2 - 100, Math.min(low + 4, h - 24), 200, 20).build());
			});
		}
	}
}
