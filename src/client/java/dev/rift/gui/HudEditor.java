package dev.rift.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.Config;
import dev.rift.gui.Hud.Box;
import dev.rift.gui.Menu.Item;
import dev.rift.module.HudModule;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;

/** Moves, sizes and removes HUD parts, and adds new ones from cards that show what each looks like. */
public final class HudEditor extends UiScreen {
	private static final int SNAP = 4, EDGE = 3, ICON = 11, TAG = 11, RED = 0xFFE0505A;
	private static final int CARD_W = 96, CARD_H = 70, CARD_GAP = 5, SIDE = 7, WIDE = 2 * CARD_W + CARD_GAP + 2 * SIDE + 5, HEAD = 48;
	/** The cards stay open or closed, and where you put them, for as long as the game runs. */
	private static boolean cards = true;
	private static int cardsX = -1, cardsY = -1;

	private final List<HudModule> all = new ArrayList<>();
	private final Field search = new Field("", 24, c -> c >= ' ', s -> {});
	private final Ui.Scroll scroll = new Ui.Scroll();
	/** The part the pointer is on, or on the buttons of. */
	private HudModule near;
	private int tagX, tagY, tagW;
	/** The part being dragged, and how far from its corner it was taken. */
	private HudModule moving;
	private double grabX, grabY, fromX, fromY;
	/** Whether it is being dragged off its card, and has really left it. */
	private boolean adding, left;
	private HudModule fresh;
	private long freshAt;

	public HudEditor() {
		super("Rift HUD editor");
		for (Module m : Modules.ALL) if (m instanceof HudModule h) all.add(h);
		all.sort(Comparator.comparing(h -> h.name));
	}

	/** Nothing in the way, so you see the HUD as it will be. */
	@Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {}

	@Override
	void base(Ui ui) {
		HudModule.samples = true;
		try {
			parts(ui);
			if (moving != null && adding && left) ghost(ui);
			else if (cards) cards(ui);
			else if (moving == null) plus(ui);
			if (moving == null) help(ui);
		} finally {
			HudModule.samples = false;
		}
	}

	private static List<Box> boxes() {
		HudModule.samples = true;
		try {
			return Hud.layout(true);
		} finally {
			HudModule.samples = false;
		}
	}

	private static Box box(HudModule h) { return boxes().stream().filter(b -> b.module() == h).findFirst().orElse(null); }

	// The parts that are on.

	private void parts(Ui ui) {
		int wide = Theme.unitsWide(), high = Theme.unitsHigh();
		ui.area(0, 0, wide, high).press((b, x, y) -> { if (b == 1) open(Menu.at(this, everything(), x, y)); });
		if (moving != null) {
			ui.fill(wide / 2, 0, 1, high, 0x50FFFFFF);
			ui.fill(0, high / 2, wide, 1, 0x50FFFFFF);
		}
		Box on = null, kept = null;
		for (Box b : Hud.layout(true)) {
			HudModule h = b.module();
			// Its card shows it on the way to its new place.
			if (h == moving && adding && left) continue;
			boolean over = ui.over(b.x() - 2, b.y() - 1, b.w() + 4, b.h() + 1);
			if (over) on = b;
			if (h == near) kept = b;
			boolean hot = moving == h || moving == null && near == h;
			ui.round(b.x() - 2, b.y() - 1, b.w() + 4, b.h() + 1, Ui.BOX, hot ? 0x48FFFFFF : 0x28000000);
			Hud.draw(ui.g, b);
			ui.outline(b.x() - 2, b.y() - 1, b.w() + 4, b.h() + 1, Ui.BOX, hot ? ui.t.text() : 0x38FFFFFF);
			long age = System.currentTimeMillis() - freshAt;
			if (h == fresh && age < 1500) ui.outline(b.x() - 3, b.y() - 2, b.w() + 6, b.h() + 3, Ui.CONTROL, Theme.fade(Theme.second(), 1 - age / 1500.0));
			ui.area(b.x() - 2, b.y() - 1, b.w() + 4, b.h() + 1).press((button, x, y) -> {
				if (button == 1) open(Menu.at(this, part(h), x, y));
				else if (button == 0) take(h, x - b.x(), y - b.y(), false, x, y);
			}).drag(this::move).drop(this::put).wheel(steps -> h.scale.set(h.scale.get() + Math.signum(steps) * h.scale.step));
		}
		if (moving != null) return;
		boolean tagged = near != null && kept != null && ui.mx >= tagX - 2 && ui.mx < tagX + tagW + 2 && ui.my >= tagY - 1 && ui.my < tagY + TAG + 1;
		if (on != null && !tagged) near = on.module();
		else if (!tagged && !anyOpen()) near = null;
		Box b = tagged || on == null ? kept : on;
		if (near != null && b != null) tag(ui, b, tagged);
	}

	/** Name and buttons beside a part, so parts stacked under it stay in reach. */
	private void tag(Ui ui, Box b, boolean stay) {
		HudModule h = b.module();
		int name = ui.font.width(h.name);
		tagW = name + 2 * ICON + 9;
		// Numbers change width all the time. The buttons should not slip away from under the pointer when they do.
		if (!stay) {
			tagX = b.x() + b.w() + 2;
			if (tagX + tagW > Theme.unitsWide()) tagX = b.x() - 2 - tagW;
			if (tagX < 0) tagX = Math.max(0, b.x() + b.w() - tagW);
			tagY = Math.clamp(b.y() - 1, 0, Theme.unitsHigh() - TAG);
		}
		ui.layer();
		ui.round(tagX, tagY, tagW, TAG, Ui.CONTROL, Theme.over());
		ui.outline(tagX, tagY, tagW, TAG, Ui.CONTROL, ui.t.border());
		ui.area(tagX, tagY, tagW, TAG);
		ui.text(h.name, tagX + 4, tagY + 1, ui.t.text());
		int x = tagX + name + 7;
		if (ui.over(x, tagY, ICON, TAG)) ui.round(x, tagY, ICON, TAG, Ui.CONTROL, Theme.chosen());
		ui.glyph(Ui.GEAR, x + 2, tagY + 2, 0xFF7FD6FF);
		ui.area(x, tagY, ICON, TAG).press((button, px, py) -> settings(h)).tip("Settings");
		x += ICON;
		boolean over = ui.over(x, tagY, ICON, TAG);
		ui.round(x + 1, tagY + 1, 9, 9, 4, over ? Theme.mix(RED, 0xFFFFFFFF, 0.25) : RED);
		ui.fill(x + 3, tagY + 5, 5, 1, 0xFFFFFFFF);
		ui.area(x, tagY, ICON, TAG).press((button, px, py) -> remove(h)).tip("Remove");
	}

	private void remove(HudModule h) {
		if (h.enabled) h.toggle();
		near = null;
	}

	private void putBack(HudModule h) {
		h.place = null;
		Config.markDirty();
	}

	private void settings(HudModule h) { open(new Beside(new SettingsView(this, h), h)); }

	/** The settings of a part, next to it, so you can watch it change. */
	private final class Beside implements Layer {
		private final SettingsView view;
		private final HudModule module;
		private double shown = 1;
		private int x = -1, y;
		Beside(SettingsView view, HudModule module) {
			this.view = view;
			this.module = module;
		}
		@Override public void draw(Ui ui) {
			int w = view.width(ui) + 2 * Ui.PAD, most = Theme.unitsHigh() * 7 / 10, h = Math.min(view.height() + 2 * Ui.PAD + 11, most);
			if (x < 0) {
				Box b = box(module);
				x = b == null ? (Theme.unitsWide() - w) / 2 : b.x() + b.w() + 6;
				if (b != null && x + w > Theme.unitsWide() - 2) x = b.x() - w - 6;
				y = b == null ? Theme.unitsHigh() / 5 : b.y();
				x = Math.clamp(x, 2, Math.max(2, Theme.unitsWide() - w - 2));
			}
			int top = Math.clamp(y, 2, Math.max(2, Theme.unitsHigh() - h - 2));
			shown = ui.ease(shown, h);
			int now = Math.max(6, (int) Math.round(Math.min(shown, h)));
			ui.raised(x, top, w, now, Ui.PANEL);
			ui.area(x, top, w, now);
			ui.clip(x, top, w, now);
			ui.text(module.name, x + Ui.PAD + 2, top + Ui.PAD, ui.t.hud());
			view.draw(ui, x + Ui.PAD, top + Ui.PAD + 11, w - 2 * Ui.PAD, h - 2 * Ui.PAD - 11);
			ui.endClip();
		}
	}

	private List<Item> part(HudModule h) {
		return List.of(Item.note(h.name), Item.of("Settings...", () -> settings(h)), Item.of("Put back in its place", () -> putBack(h)), Item.of("Normal size", h.scale::reset), Item.line(), Item.of("Remove", () -> remove(h)));
	}

	private List<Item> everything() {
		List<Item> out = new ArrayList<>();
		out.add(Item.tick("Cards to add from", () -> cards, () -> cards = !cards));
		out.add(Item.more("Parts", () -> all.stream().map(h -> Item.tick(h.name, () -> h.enabled, () -> flip(h))).toList()));
		out.add(Item.line());
		out.add(Item.of("Put everything back", this::resetAll).hint("R"));
		out.add(Item.of("Back to the menu", this::onClose).hint("Esc"));
		return out;
	}

	private void flip(HudModule h) {
		h.toggle();
		if (h.enabled) mark(h);
	}

	private void mark(HudModule h) {
		fresh = h;
		freshAt = System.currentTimeMillis();
	}

	private void resetAll() {
		for (HudModule h : all) {
			h.place = null;
			h.scale.reset();
		}
		Config.markDirty();
		say("Every part is back in its place");
	}

	// Dragging.

	private void take(HudModule h, double grabX, double grabY, boolean adding, double x, double y) {
		moving = h;
		this.grabX = grabX;
		this.grabY = grabY;
		this.adding = adding;
		left = false;
		fromX = x;
		fromY = y;
	}

	private void move(double x, double y) {
		if (moving == null) return;
		if (Math.abs(x - fromX) + Math.abs(y - fromY) > 3) left = true;
		// A click is not a move, and a card only gives up its part once it is dropped.
		if (!left || adding) return;
		Box b = box(moving);
		if (b != null) moving.place = place(b.w(), b.h(), x, y);
	}

	private int[] place(int w, int h, double x, double y) {
		int px = snap((int) Math.round(x - grabX), w, Theme.unitsWide()), py = snap((int) Math.round(y - grabY), h, Theme.unitsHigh());
		return Hud.placeAt(px, py, w, h);
	}

	private void put() {
		HudModule h = moving;
		moving = null;
		if (h == null) return;
		if (adding && !left) {
			flip(h);
		} else if (adding) {
			int[] size = size(h);
			h.place = place(size[0], size[1], ui.mx, ui.my);
			if (!h.enabled) h.toggle();
			mark(h);
		}
		near = null;
		Config.markDirty();
	}

	private static int[] size(HudModule h) {
		HudModule.samples = true;
		try {
			double scale = h.scale.get() / 100;
			return new int[] {(int) Math.ceil(Math.max(1, h.width()) * scale), (int) Math.ceil(Math.max(1, h.height()) * scale)};
		} finally {
			HudModule.samples = false;
		}
	}

	/** To an edge or the middle, if close. */
	private static int snap(int at, int size, int whole) {
		int far = whole - size - EDGE, middle = (whole - size) / 2;
		if (Math.abs(at - middle) <= SNAP) return middle;
		if (at <= EDGE + SNAP) return EDGE;
		return at >= far - SNAP ? far : at;
	}

	/** A part on its way from its card. */
	private void ghost(Ui ui) {
		double scale = moving.scale.get() / 100;
		int w = (int) Math.ceil(moving.width() * scale), h = (int) Math.ceil(moving.height() * scale);
		grabX = w / 2.0;
		grabY = h / 2.0;
		int x = snap((int) Math.round(ui.mx - grabX), w, Theme.unitsWide()), y = snap((int) Math.round(ui.my - grabY), h, Theme.unitsHigh());
		x = Math.clamp(x, 0, Math.max(0, Theme.unitsWide() - w));
		y = Math.clamp(y, 0, Math.max(0, Theme.unitsHigh() - h));
		ui.layer();
		ui.round(x - 2, y - 1, w + 4, h + 1, Ui.BOX, 0x48FFFFFF);
		Hud.draw(ui.g, new Box(moving, x, y, w, h, x + w / 2 > Theme.unitsWide() * 2 / 3));
		ui.outline(x - 2, y - 1, w + 4, h + 1, Ui.BOX, ui.t.text());
	}

	// The cards.

	private void plus(Ui ui) {
		String s = "+ Add HUD parts";
		int w = ui.chipWidth(s, null) + 8, x = (Theme.unitsWide() - w) / 2, y = 42;
		ui.layer();
		ui.raised(x - 3, y - 3, w + 6, Ui.ROW + 6, Ui.WINDOW);
		ui.button(s, x, y, w).press((b, px, py) -> {
			cards = true;
			ui.forget();
		});
	}

	private void cards(Ui ui) {
		int wide = Theme.unitsWide(), high = Theme.unitsHigh();
		if (cardsX < 0) {
			cardsX = wide - WIDE - 10;
			cardsY = high / 9;
		}
		int x = Math.clamp(cardsX, 0, Math.max(0, wide - WIDE)), y = Math.clamp(cardsY, 0, Math.max(0, high - 120)), h = Math.min(HEAD + 5 * (CARD_H + CARD_GAP) + SIDE, high - y - 8);
		ui.layer();
		ui.raised(x, y, WIDE, h, Ui.PANEL);
		ui.area(x, y, WIDE, h);
		ui.area(x, y, WIDE, 20).press((b, px, py) -> {
			fromX = px - x;
			fromY = py - y;
		}).drag((px, py) -> {
			cardsX = (int) Math.clamp(px - fromX, 0, Math.max(0, wide - WIDE));
			cardsY = (int) Math.clamp(py - fromY, 0, Math.max(0, high - 120));
		});
		int in = x + SIDE, iw = WIDE - 2 * SIDE;
		ui.text("HUD parts", in, y + 7, ui.t.text());
		int cw = ui.chipWidth("Close", null) + 6;
		ui.chip("Close", null, in + iw - cw, y + 5, cw, ui.t.track()).press((b, px, py) -> {
			cards = false;
			ui.forget();
		});
		search.draw(ui, this, in, y + 21, iw, "Search HUD parts...");
		ui.text("Click to add, or drag to place", in, y + 36, ui.t.muted());
		String q = search.text().strip().toLowerCase(Locale.ROOT);
		List<HudModule> found = all.stream().filter(m -> (m.name + " " + m.description).toLowerCase(Locale.ROOT).contains(q)).toList();
		int top = y + HEAD, room = h - HEAD - SIDE, content = (found.size() + 1) / 2 * (CARD_H + CARD_GAP) - CARD_GAP;
		int offset = scroll.update(ui, content, room);
		ui.area(x, top, WIDE, room).wheel(scroll::by);
		if (found.isEmpty()) ui.text("Nothing found", in, top + 4, ui.t.muted());
		ui.clip(in, top, iw, room);
		for (int i = 0; i < found.size(); i++) {
			int cx = in + i % 2 * (CARD_W + CARD_GAP), cy = top + i / 2 * (CARD_H + CARD_GAP) - offset;
			if (cy + CARD_H > top && cy < top + room) card(ui, found.get(i), cx, cy);
		}
		ui.endClip();
		ui.bar(scroll, x + WIDE - SIDE + 1, top, room, content);
	}

	private void card(Ui ui, HudModule m, int x, int y) {
		boolean over = ui.over(x, y, CARD_W, CARD_H);
		ui.round(x, y, CARD_W, CARD_H, Ui.WINDOW, ui.t.track());
		if (over) ui.round(x, y, CARD_W, CARD_H, Ui.WINDOW, ui.t.hover());
		picture(ui, m, x + 4, y + 4, CARD_W - 8, CARD_H - 20);
		String name = ui.fit(m.name, CARD_W - 8);
		ui.text(name, x + (CARD_W - ui.font.width(name) + 1) / 2, y + CARD_H - 12, m.enabled || over ? ui.t.text() : ui.t.muted());
		ui.outline(x, y, CARD_W, CARD_H, Ui.WINDOW, m.enabled ? ui.t.accent() : Theme.fade(ui.t.border(), 0.6));
		if (m.enabled) ui.check(x + CARD_W - 11, y + 3, true);
		ui.area(x, y, CARD_W, CARD_H).press((b, px, py) -> { if (b == 0) take(m, 0, 0, true, px, py); }).drag(this::move).drop(this::put)
			.tip(m.description, m.enabled ? "Click to remove it, or drag it somewhere else" : "Click to add it, or drag it where you want it");
	}

	/** The part itself, made to fit. */
	private static void picture(Ui ui, HudModule m, int x, int y, int w, int h) {
		int mw = m.width(), mh = m.height();
		if (mw <= 0 || mh <= 0) return;
		float scale = Math.min(1, Math.min((w - 6) / (float) mw, (h - 4) / (float) mh));
		int pw = (int) Math.ceil(mw * scale), ph = (int) Math.ceil(mh * scale), px = x + (w - pw) / 2, py = y + (h - ph) / 2;
		ui.round(px - 3, py - 2, pw + 6, ph + 3, Ui.CONTROL, 0x70000000);
		ui.g.pose().pushMatrix();
		ui.g.pose().translate(px, py);
		ui.g.pose().scale(scale, scale);
		m.guarded(() -> m.draw(ui.g, 0, 0, false));
		ui.g.pose().popMatrix();
	}

	private void help(Ui ui) {
		String s = near == null ? "Drag parts to move them. Right click for more" : "Drag to move, wheel to resize, right click for more";
		int w = ui.font.width(s) + 12, x = (Theme.unitsWide() - w) / 2, y = Theme.unitsHigh() * 3 / 4;
		ui.round(x, y, w, 14, Ui.WINDOW, 0xA0000000);
		ui.text(s, x + 6, y + 3, ui.t.muted());
	}

	// Keys.

	@Override
	boolean unusedKey(KeyEvent e) {
		if (e.isEscape() && moving != null) {
			// Lets go of it where it was.
			moving = null;
			letGo();
			return true;
		}
		if (e.key() != InputConstants.KEY_R) return false;
		resetAll();
		return true;
	}

	@Override public void onClose() { minecraft.setScreen(new ClickGui()); }
}
