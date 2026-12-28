package dev.rift.module;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Conveniences that act for you. Some servers count these as automation. */
public final class Automation {
	private Automation() {}

	public static final class AutoRespawn extends Module {
		private final NumberSetting delay = number("Delay", "Seconds to wait first", 1, 0.5, 10, 0.5);
		private int dead;
		AutoRespawn() { super("AutoRespawn", Category.UTILITY, "Presses Respawn for you. Never in hardcore"); }
		@Override protected void tick() {
			if (!MC.player.isDeadOrDying() || MC.level.getLevelData().isHardcore()) {
				dead = 0;
			} else if (++dead >= delay.get() * 20) {
				// Tries again after the same wait, in case the server did not act on it.
				dead = 0;
				MC.player.respawn();
			}
		}
	}

	public static final class AutoTool extends Module {
		private final Setting.Toggle back = toggle("Switch back", "Returns to the item you held", true), spare = toggle("Spare worn tools", "Skips tools with 5 uses or fewer", true);
		private int before = -1, chosen = -1;
		AutoTool() { super("AutoTool", Category.UTILITY, "Picks the best hotbar tool as you mine"); }
		@Override protected void onStop() { before = -1; }
		@Override protected void tick() {
			Inventory inv = MC.player.getInventory();
			boolean mining = MC.options.keyAttack.isDown() && MC.screen == null && !MC.player.isCreative() && !MC.player.isSpectator() && !Modules.FREECAM.isActive()
				&& MC.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK;
			if (!mining) {
				// If you changed slot yourself since, leave it there.
				if (before >= 0 && back.on() && inv.getSelectedSlot() == chosen) inv.setSelectedSlot(before);
				before = -1;
				return;
			}
			BlockState block = MC.level.getBlockState(((BlockHitResult) MC.hitResult).getBlockPos());
			int best = inv.getSelectedSlot();
			double top = score(inv.getItem(best), block);
			for (int i = 0; i < 9; i++) {
				double s = score(inv.getItem(i), block);
				if (s > top) {
					top = s;
					best = i;
				}
			}
			if (best == inv.getSelectedSlot()) return;
			if (before < 0) before = inv.getSelectedSlot();
			inv.setSelectedSlot(chosen = best);
		}
		private double score(ItemStack item, BlockState block) {
			if (spare.on() && item.isDamageableItem() && item.getMaxDamage() - item.getDamageValue() <= 5) return 0;
			double speed = item.getDestroySpeed(block);
			if (speed > 1) for (var e : item.getEnchantments().entrySet()) if (e.getKey().is(Enchantments.EFFICIENCY)) speed += e.getIntValue() * e.getIntValue() + 1;
			return speed + (block.requiresCorrectToolForDrops() && item.isCorrectToolForDrops(block) ? 1000 : 0);
		}
	}

	/** Sorts by clicking slots as you would, a few a tick. Bundles stay put, as clicking with one packs it. */
	public static final class InventorySort extends Module {
		private static final int SWAPS_PER_TICK = 2;
		private static final Comparator<ItemStack> ORDER = Comparator.comparing(ItemStack::isEmpty)
			.thenComparingInt(s -> BuiltInRegistries.ITEM.getId(s.getItem())).thenComparingInt(s -> -s.getCount()).thenComparingInt(ItemStack::getDamageValue);
		private final Setting.Key key = add(new Setting.Key("Sort key", "Press it with a chest or your inventory open", InputConstants.KEY_R));
		private final Setting.Toggle named = toggle("Named chests", "Also sorts chests with a name. Servers use those as menus, where a click can buy things", false);
		private AbstractContainerMenu menu;
		private List<Slot> slots;
		/** Gives up after this many moves, in case the server refuses them. */
		private int movesLeft;
		InventorySort() { super("InventorySort", Category.UTILITY, "Sorts the chest or inventory under the mouse"); }

		public boolean sorting() { return menu != null; }
		@Override protected void onStop() { menu = null; }

		/** True if the key was used. */
		public boolean press(AbstractContainerMenu open, Slot under, int pressed) {
			if (!isActive() || pressed != key.get() || !(open instanceof ChestMenu || open instanceof ShulkerBoxMenu || open instanceof InventoryMenu)) return false;
			if (!open.getCarried().isEmpty()) return true;
			Inventory mine = MC.player.getInventory();
			boolean own = open instanceof InventoryMenu || under != null && under.container == mine;
			if (!own && !named.on() && !plainTitle()) {
				MC.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.7f));
				Utility.tell("Not sorted: this may be a server menu, where clicks buy or choose things. For a chest you named yourself, turn on Named chests");
				return true;
			}
			menu = open;
			movesLeft = 200;
			slots = open.slots.stream().filter(s -> own ? s.container == mine && s.getContainerSlot() >= 9 && s.getContainerSlot() < 36 : s.container != mine)
				.filter(s -> !(s.getItem().getItem() instanceof BundleItem)).toList();
			return true;
		}

		/** Real containers use the game's own titles unless renamed. Server menus have titles of their own. */
		private static boolean plainTitle() {
			return MC.screen != null && MC.screen.getTitle().getContents() instanceof TranslatableContents t && t.getKey().startsWith("container.");
		}

		@Override protected void tick() {
			for (int i = 0; menu != null && i < SWAPS_PER_TICK; i++) {
				if (!(MC.screen instanceof AbstractContainerScreen<?> s) || s.getMenu() != menu || !menu.getCarried().isEmpty() || movesLeft-- <= 0 || !merge() && !swap()) menu = null;
			}
		}

		private void click(Slot s) { MC.gameMode.handleInventoryMouseClick(menu.containerId, s.index, 0, ClickType.PICKUP, MC.player); }

		/** Tops up one part stack from another. */
		private boolean merge() {
			for (int i = 0; i < slots.size(); i++) {
				ItemStack a = slots.get(i).getItem();
				if (a.isEmpty() || a.getCount() >= a.getMaxStackSize()) continue;
				for (int j = i + 1; j < slots.size(); j++) {
					ItemStack b = slots.get(j).getItem();
					if (b.getCount() >= b.getMaxStackSize() || !ItemStack.isSameItemSameComponents(a, b)) continue;
					click(slots.get(j));
					click(slots.get(i));
					if (!menu.getCarried().isEmpty()) click(slots.get(j));
					return true;
				}
			}
			return false;
		}

		/** Puts the next stack that is out of place where it belongs. */
		private boolean swap() {
			for (int i = 0; i < slots.size(); i++) {
				int first = i;
				for (int j = i + 1; j < slots.size(); j++) if (ORDER.compare(slots.get(j).getItem(), slots.get(first).getItem()) < 0) first = j;
				if (first == i) continue;
				click(slots.get(first));
				click(slots.get(i));
				if (!menu.getCarried().isEmpty()) click(slots.get(first));
				return true;
			}
			return false;
		}
	}
}
