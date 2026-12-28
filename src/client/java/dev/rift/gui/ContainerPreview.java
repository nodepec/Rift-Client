package dev.rift.gui;

import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/** A grid of what is inside a shulker box, from data the item already carries. */
public record ContainerPreview(NonNullList<ItemStack> items) implements TooltipComponent, ClientTooltipComponent {
	private static final int COLUMNS = 9, SLOT = 18;

	public static Optional<TooltipComponent> of(ItemStack item) {
		var contents = item.get(DataComponents.CONTAINER);
		if (contents == null || contents.nonEmptyStream().findAny().isEmpty()) return Optional.empty();
		NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		contents.copyInto(items);
		return Optional.of(new ContainerPreview(items));
	}

	@Override public int getWidth(Font font) { return COLUMNS * SLOT; }
	@Override public int getHeight(Font font) { return items.size() / COLUMNS * SLOT + 3; }

	@Override public void renderImage(Font font, int x, int y, int w, int h, GuiGraphics g) {
		for (int i = 0; i < items.size(); i++) {
			int sx = x + i % COLUMNS * SLOT, sy = y + i / COLUMNS * SLOT;
			g.fill(sx, sy, sx + SLOT - 1, sy + SLOT - 1, 0x30FFFFFF);
			g.renderItem(items.get(i), sx, sy);
			g.renderItemDecorations(font, items.get(i), sx, sy);
		}
	}
}
