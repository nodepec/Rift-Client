package dev.rift.gui;

import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;

/** Picks things from everything in the game: a click moves one between the two lists. */
final class ListPicker extends Dialog {
	/** A null id is a name in the list that means nothing here, perhaps from a mod that is gone. */
	private record Entry(Identifier id, String name, String path, ItemStack icon) {
		boolean matches(String q) { return name.toLowerCase(Locale.ROOT).contains(q) || path.contains(q.replace(' ', '_')); }
	}

	private static final int GAP = 4, HEAD = 11;
	private final Setting.Names names;
	private final List<Entry> all = new ArrayList<>();
	private final Field search;
	private final Ui.Scroll left = new Ui.Scroll(), right = new Ui.Scroll();
	private List<Entry> available = List.of(), chosen = List.of();
	private String listed;

	ListPicker(UiScreen screen, String title, Setting.Names names) {
		super(screen, title);
		this.names = names;
		for (Identifier id : names.known().keySet()) {
			Entry e = entry(id, names.known().getValue(id));
			if (e != null) all.add(e);
		}
		// A sign on a wall is another block than one on the ground, with the same name. Its own name tells them apart.
		Map<String, Long> times = all.stream().collect(Collectors.groupingBy(Entry::name, Collectors.counting()));
		all.replaceAll(e -> {
			String own = e.path.replace('_', ' ');
			return times.get(e.name) == 1 || own.equalsIgnoreCase(e.name) ? e : new Entry(e.id, e.name + " (" + own + ")", e.path, e.icon);
		});
		all.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
		search = new Field("", 300, c -> c >= ' ', s -> left.to = right.to = 0);
		search.between = ",";
		search.keys = e -> {
			if (e.isConfirmation()) enter();
			else if (e.isEscape()) screen.close(this);
			else return false;
			return true;
		};
		screen.type(search);
	}

	private static Entry entry(Identifier id, Object thing) {
		return switch (thing) {
			case Block b -> b.defaultBlockState().isAir() ? null : new Entry(id, b.getName().getString(), id.getPath(), new ItemStack(b.asItem()));
			case Item i -> i.getDefaultInstance().isEmpty() ? null : new Entry(id, i.getName().getString(), id.getPath(), i.getDefaultInstance());
			case EntityType<?> e -> {
				Item egg = SpawnEggItem.byId(e);
				yield new Entry(id, e.getDescription().getString(), id.getPath(), egg != null ? egg.getDefaultInstance() : BuiltInRegistries.ITEM.getOptional(id).map(Item::getDefaultInstance).orElse(ItemStack.EMPTY));
			}
			case null, default -> new Entry(id, id.getPath(), id.getPath(), ItemStack.EMPTY);
		};
	}

	/** Adds what was typed: each name of a list with commas, or the first match. */
	private void enter() {
		String typed = search.text().strip().toLowerCase(Locale.ROOT);
		if (typed.isEmpty()) {
			screen.close(this);
			return;
		}
		int added = 0;
		for (String part : typed.split(",")) {
			Identifier id = Identifier.tryParse(part.strip().replace(' ', '_'));
			if (id != null && names.known().containsKey(id) && add(id)) added++;
		}
		if (added == 0 && !available.isEmpty() && add(available.getFirst().id)) added++;
		if (added > 0) search.set("");
	}

	private boolean add(Identifier id) {
		if (names.add(id)) return true;
		UiScreen.say("This list is full");
		return false;
	}

	/** Sorting out a thousand names is for when something changed, not for every frame. */
	private void list() {
		String now = search.text() + "\n" + names.text();
		if (now.equals(listed)) return;
		listed = now;
		String q = search.text().strip().toLowerCase(Locale.ROOT);
		// While a list with commas is typed, show matches for its last name.
		String last = q.substring(q.lastIndexOf(',') + 1).strip();
		available = all.stream().filter(e -> !names.has(e.id) && e.matches(last)).toList();
		List<Entry> in = new ArrayList<>(all.stream().filter(e -> names.has(e.id) && e.matches(last)).toList());
		for (String s : names.unknown()) in.add(new Entry(null, s, s, ItemStack.EMPTY));
		chosen = in;
	}

	@Override int width(Ui ui) { return 340; }
	@Override int height(Ui ui) { return 250; }

	@Override void body(Ui ui, int x, int y, int w, int h) {
		list();
		int rw = ui.chipWidth("Reset", null) + 4, cw = ui.chipWidth("Clear", null) + 4;
		search.draw(ui, screen, x, y, w - rw - cw - 6, "Search, or type names and press Enter");
		ui.button("Clear", x + w - rw - cw - 3, y, cw).press((b, px, py) -> names.set("")).tip("Empties the list");
		ui.button("Reset", x + w - rw, y, rw).press((b, px, py) -> names.reset()).tip("Puts back what it starts with");
		int half = (w - GAP) / 2, top = y + Ui.ROW + 4;
		pane(ui, "Available (" + available.size() + ")", available, left, x, top, half, y + h - top);
		pane(ui, "Selected (" + chosen.size() + ")", chosen, right, x + half + GAP, top, w - half - GAP, y + h - top);
	}

	private void pane(Ui ui, String title, List<Entry> entries, Ui.Scroll scroll, int x, int y, int w, int h) {
		ui.text(title, x, y, ui.t.muted());
		y += HEAD;
		h -= HEAD;
		ui.round(x, y, w, h, Ui.CONTROL, ui.t.track());
		if (Theme.highContrast()) ui.outline(x, y, w, h, Ui.CONTROL, ui.t.border());
		int content = entries.size() * Ui.ROW, room = h - 2, offset = scroll.update(ui, content, room);
		ui.area(x, y, w, h).wheel(scroll::by);
		ui.clip(x, y + 1, w, room);
		for (int i = offset / Ui.ROW; i < entries.size() && i * Ui.ROW < offset + room; i++) {
			Entry e = entries.get(i);
			int at = y + 1 + i * Ui.ROW - offset;
			boolean over = ui.over(x, at, w, Ui.ROW);
			if (over) ui.fill(x, at, w, Ui.ROW, Theme.chosen());
			if (!e.icon.isEmpty()) ui.item(e.icon, x + 4, at + 2, 8);
			ui.label(e.id == null ? e.name + " (not known)" : e.name, x + 16, at, w - 22, e.id == null ? 0xFFFF7777 : ui.t.text(), over);
			ui.area(x, at, w, Ui.ROW).press((b, px, py) -> {
				if (b != 0) return;
				if (e.id == null) names.remove(e.name);
				else if (names.has(e.id)) names.remove(e.id);
				else add(e.id);
				screen.type(search);
				ui.forget();
			}).tip(e.id == null ? "Nothing here has this name. Click to take it off the list" : e.id.toString());
		}
		ui.endClip();
		ui.bar(scroll, x + w - 1, y + 1, room, content);
	}
}
