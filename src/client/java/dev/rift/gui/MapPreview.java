package dev.rift.gui;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;

/** A map as it looks in the hand. The game only has the picture of maps it has shown you. */
public record MapPreview(MapId id) implements TooltipComponent, ClientTooltipComponent {
	private static final int SIZE = 96, MAP = 128;

	public static Optional<TooltipComponent> of(ItemStack item) {
		MapId id = item.get(DataComponents.MAP_ID);
		var level = Minecraft.getInstance().level;
		return id == null || level == null || level.getMapData(id) == null ? Optional.empty() : Optional.of(new MapPreview(id));
	}

	@Override public int getWidth(Font font) { return SIZE; }
	@Override public int getHeight(Font font) { return SIZE + 3; }

	@Override public void renderImage(Font font, int x, int y, int w, int h, GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		var data = mc.level == null ? null : mc.level.getMapData(id);
		if (data == null) return;
		MapRenderState state = new MapRenderState();
		mc.getMapRenderer().extractRenderState(id, data, state);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale((float) SIZE / MAP, (float) SIZE / MAP);
		g.fill(0, 0, MAP, MAP, 0xFFD6BE96);
		g.submitMapRenderState(state);
		g.pose().popMatrix();
	}
}
