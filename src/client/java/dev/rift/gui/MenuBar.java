package dev.rift.gui;

import dev.rift.Config;
import dev.rift.Profiles;
import dev.rift.RiftClient;
import dev.rift.gui.Menu.Item;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.Setting;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.util.Util;

/** The bar at the top of the menu, with its lists and the search. */
final class MenuBar {
	static final int Y = 4, HIGH = 16, BOTTOM = Y + HIGH;
	private static final int PAD = 7, GAP = 4;
	private static final String HOME = "https://github.com/nodepec/Rift-Client";

	private record Entry(String label, Supplier<List<Item>> items) {}

	private final ClickGui gui;
	private final List<Entry> entries = List.of(new Entry("Rift", this::rift), new Entry("Modules", this::modules), new Entry("Minecraft", this::minecraft), new Entry("Help", this::help), new Entry("HUD Editor", null));
	private Menu menu;
	private int open = -1;

	MenuBar(ClickGui gui) { this.gui = gui; }

	private int width(Ui ui, int i) { return ui.font.width(entries.get(i).label) + 2 * PAD + (i == 0 ? 8 : 0); }

	/** With a list open, the bar is drawn along with it instead, so that it can still be used. */
	void draw(Ui ui) {
		if (menu != null && gui.isOpen(menu)) return;
		menu = null;
		open = -1;
		ui.layer();
		bar(ui);
	}

	private void bar(Ui ui) {
		int wide = HIGH + GAP;
		for (int i = 0; i < entries.size(); i++) wide += width(ui, i);
		int left = Math.max(0, (Theme.unitsWide() - wide) / 2), x = left, w = wide - HIGH - GAP;
		ui.round(left, Y, w, HIGH, Ui.WINDOW, ui.t.panel());
		ui.area(left, Y, w, HIGH);
		for (int i = 0; i < entries.size(); i++) {
			int at = x, n = i, iw = width(ui, i);
			boolean over = ui.over(x, Y, iw, HIGH);
			if (over || open == i) ui.round(x, Y, iw, HIGH, i == 0 || i == entries.size() - 1 ? Ui.WINDOW : 0, Theme.chosen());
			if (i == 0) ui.glyph(Ui.RIFT, x + PAD - 1, Y + 4, ui.t.hud());
			ui.text(entries.get(i).label, x + PAD + (i == 0 ? 8 : 0), Y + 4, ui.t.text());
			// Once one list is open, pointing at another name opens that.
			if (over && open >= 0 && open != i && entries.get(i).items != null) open(n, at);
			ui.area(x, Y, iw, HIGH).press((b, px, py) -> {
				boolean was = open == n;
				if (menu != null) gui.close(menu);
				if (entries.get(n).items == null) Minecraft.getInstance().setScreen(new HudEditor());
				else if (!was) open(n, at);
			});
			x += iw;
		}
		ui.outline(left, Y, w, HIGH, Ui.WINDOW, ui.t.border());
		int sx = x + GAP;
		boolean over = ui.over(sx, Y, HIGH, HIGH);
		ui.round(sx, Y, HIGH, HIGH, Ui.WINDOW, over ? Theme.chosen() : ui.t.panel());
		ui.glyph(Ui.LENS, sx + 4, Y + 4, ui.t.text());
		ui.outline(sx, Y, HIGH, HIGH, Ui.WINDOW, ui.t.border());
		ui.area(sx, Y, HIGH, HIGH).press((b, px, py) -> {
			if (menu != null) gui.close(menu);
			gui.open(new Search(gui, sx, ""));
		}).tip("Search", "Or just start typing");
		searchX = sx;
	}

	private int searchX;

	void search(int character) { gui.open(new Search(gui, searchX, Character.toString(character))); }

	private void open(int i, int x) {
		if (menu != null && gui.isOpen(menu)) gui.close(menu);
		gui.closeSide();
		menu = new Menu(gui, entries.get(i).items.get(), x, BOTTOM + 1, BOTTOM + 1, 90, -1).over(this::bar);
		open = i;
		gui.open(menu);
	}

	private static Item say(String label, Supplier<String> action) { return Item.of(label, () -> UiScreen.say(action.get())); }

	private List<Item> rift() {
		String keys = "Esc / " + RiftClient.open.getTranslatedKeyMessage().getString();
		return List.of(
			Item.more("Save Config", () -> {
				List<Item> out = new ArrayList<>(List.of(say("As a new profile", Profiles::saveNew)));
				if (!Profiles.names().isEmpty()) out.add(Item.line());
				for (String n : Profiles.names()) out.add(say("Over " + n, () -> Profiles.save(n)));
				return out;
			}),
			Item.more("Load Config", () -> {
				List<Item> out = new ArrayList<>();
				for (String n : Profiles.names()) out.add(say(n, () -> Profiles.load(n)));
				if (out.isEmpty()) out.add(Item.note("No profiles saved yet"));
				out.add(Item.line());
				out.add(say("Undo last load", Profiles::undo));
				return out;
			}),
			Item.more("Share Config", () -> List.of(
				Item.of("Copy to clipboard", () -> {
					Minecraft.getInstance().keyboardHandler.setClipboard(Profiles.export());
					UiScreen.say("Copied your settings to the clipboard. Waypoints are left out");
				}),
				say("Paste from clipboard", () -> Profiles.importText(Minecraft.getInstance().keyboardHandler.getClipboard())))),
			Item.line(),
			Item.of("GUI Settings...", () -> gui.settings(Modules.INTERFACE, "GUI Settings")),
			Item.of("Profiles...", () -> gui.settings(module("Profiles"), "Profiles")),
			Item.of("Reset Windows", ClickGui::resetWindows),
			Item.line(),
			Item.of("About...", this::about),
			Item.line(),
			Item.of("Close GUI", gui::onClose).hint(keys));
	}

	private static Module module(String name) { return Modules.ALL.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow(); }

	private List<Item> modules() {
		List<Item> out = new ArrayList<>();
		out.add(Item.more("Shown Categories", () -> {
			List<Item> all = new ArrayList<>();
			for (Module.Category c : Module.Category.values()) all.add(Item.tick(c.title, () -> !Config.hiddenWindows.contains(c.title), () -> {
				if (!Config.hiddenWindows.remove(c.title)) Config.hiddenWindows.add(c.title);
				Config.markDirty();
				gui.arrange();
			}));
			return all;
		}));
		out.add(Item.line());
		for (Module.Category c : Module.Category.values()) out.add(Item.more(c.title, () -> {
			List<Item> all = new ArrayList<>();
			for (Module m : Modules.ALL) if (m.category == c) all.add(Item.tick(m.name, () -> !m.hidden, () -> {
				m.hidden = !m.hidden;
				Config.markDirty();
				gui.arrange();
			}).lit(() -> m.enabled));
			return all;
		}));
		out.add(Item.line());
		out.add(Item.note("Ticks choose what the menu lists. A module you hide keeps working"));
		return out;
	}

	private List<Item> minecraft() {
		Path game = Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath();
		var options = Minecraft.getInstance().options;
		return List.of(
			Item.more("Open Folder", () -> List.of(folder("Game", game), folder("Config", FabricLoader.getInstance().getConfigDir()), folder("Rift profiles", Profiles.folder()), folder("Mods", game.resolve("mods")),
				folder("Screenshots", game.resolve("screenshots")), folder("Resource packs", game.resolve("resourcepacks")), folder("Saves", game.resolve("saves")), folder("Logs", game.resolve("logs")))),
			Item.line(),
			Item.tick("Advanced item tooltips", () -> options.advancedItemTooltips, () -> {
				options.advancedItemTooltips = !options.advancedItemTooltips;
				options.save();
			}).hint("F3 + H"),
			Item.tick("Pause when you switch away", () -> options.pauseOnLostFocus, () -> {
				options.pauseOnLostFocus = !options.pauseOnLostFocus;
				options.save();
			}).hint("F3 + P"));
	}

	private static Item folder(String label, Path at) {
		return Item.of(label, () -> {
			if (Files.isDirectory(at)) Util.getPlatform().openPath(at);
			else UiScreen.say("There is no " + label.toLowerCase(java.util.Locale.ROOT) + " folder yet");
		});
	}

	private List<Item> help() {
		return List.of(
			Item.of("Controls...", this::controls),
			Item.of("All Features", () -> link("/blob/main/FEATURES.md")),
			Item.line(),
			Item.of("GitHub Repository", () -> link("")),
			Item.of("Report Issue", () -> link("/issues")));
	}

	/** Asks first, like any link in the game. */
	private void link(String path) { ConfirmLinkScreen.confirmLinkNow(gui, HOME + path); }

	private void about() {
		long settings = Modules.ALL.stream().flatMap(m -> m.settings().stream()).filter(s -> s.toJson() != null).count();
		gui.open(new Dialog.Facts(gui, "About Rift", List.of(
			new String[] {"Version", RiftClient.VERSION},
			new String[] {"Minecraft", FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("")},
			new String[] {"Modules", Modules.ALL.stream().filter(m -> !m.alwaysOn).count() + ", " + Modules.ALL.stream().filter(m -> m.enabled).count() + " on"},
			new String[] {"Settings", "" + settings},
			new String[] {""},
			new String[] {"Visuals and quality of life. Nothing that fights, moves or plays for you."},
			new String[] {"The menu is styled after Lambda's. All code here is Rift's own."}), "GitHub page", () -> link("")));
	}

	private void controls() {
		gui.open(new Dialog.Facts(gui, "Controls", List.of(
			new String[] {"Left click", "Switch a module on or off"},
			new String[] {"Right click", "Open its settings, or reset one setting"},
			new String[] {"Middle click", "Star a module, to list it first"},
			new String[] {"Drag a title", "Move a window. It lines up with others"},
			new String[] {"Right click a title", "Fold a window"},
			new String[] {"Mouse wheel", "Scroll a long list"},
			new String[] {"Type", "Search modules and settings"},
			new String[] {"Up, Down, Enter", "Pick a search result"},
			new String[] {"Shift + Enter", "Switch the module found"},
			new String[] {"Escape", "Close a list or dialog, or else the menu"}), "All features", () -> link("/blob/main/FEATURES.md")));
	}
}
