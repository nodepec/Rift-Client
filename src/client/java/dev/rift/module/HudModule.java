package dev.rift.module;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/** A module that draws on the HUD. The HUD editor can move it. */
public abstract class HudModule extends Module {
	/** While the HUD editor draws. Parts with nothing to show then make something up, so you can see them. */
	public static boolean samples;

	/** Anchor column and row (0 start, 1 middle, 2 end) and the offset from there. Null: where it starts out. */
	public int[] place;
	/** Where it starts out, in the same form. Null: stacked in its corner. */
	public int[] home;
	/** Which top corner it stacks in. */
	public boolean right;
	public final NumberSetting scale = link(new NumberSetting("Scale", "Size of this part, in percent", 100, 50, 300, 10));
	private List<Setting> listed;

	protected HudModule(String name, Category category, String description) { super(name, category, description); }

	/** The size comes last, after the settings of the part itself. */
	@Override public List<Setting> settings() {
		if (listed == null) {
			listed = new ArrayList<>(super.settings());
			listed.add(scale);
		}
		return listed;
	}

	/** Zero when there is nothing to show. */
	public abstract int width();
	public abstract int height();
	public abstract void draw(GuiGraphics g, int x, int y, boolean alignRight);
}
