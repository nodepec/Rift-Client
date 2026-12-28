package dev.rift.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.Config;
import dev.rift.Profiles;
import dev.rift.gui.ClickGui;
import dev.rift.gui.HudEditor;
import dev.rift.module.HudModule;
import dev.rift.module.Modules;
import dev.rift.module.NumberSetting;
import dev.rift.module.Setting;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.KeyEvent;

/** The third part: the menu and the HUD editor, used with the mouse and keyboard by what they say on screen. */
@SuppressWarnings("UnstableApiUsage")
public final class MenuTest extends TestKit {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (skips(3)) return;
		ctx = context;
		fresh();
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			for (String n : new String[] {"ESP", "Fullbright", "BlockFinder", "FPS", "Coordinates", "ModuleList", "BetterChat", "ToolSaver"}) module(n).enabled = true;
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			server = world.getServer();
			server.runCommand("gamemode creative @p");
			server.runCommand("time set noon");
			world.getClientWorld().waitForChunksRender();
			section("windows", this::windows);
			section("settings", this::settings);
			section("lists", this::lists);
			section("bar", this::bar);
			section("search", this::search);
			section("looks", this::looks);
			section("parts", this::parts);
			section("cards", this::cards);
			ctx.setScreen(() -> null);
		}
		finish();
	}

	/** Each starts with the menu freshly open, so one that breaks does not hide what the others find. */
	private void section(String name, Runnable checks) {
		if (!name.equals("windows")) open();
		try {
			checks.run();
		} catch (AssertionError e) {
			ctx.takeScreenshot("g99-" + name);
			check("Section " + name, false, e.getMessage());
		}
	}

	// Finding things.

	private Seen find(Predicate<Seen> which, String what, boolean top) {
		ctx.waitTick();
		return ctx.computeOnClient(mc -> {
			List<Seen> found = Seen.all().stream().filter(which).toList();
			if (found.isEmpty()) throw new AssertionError("Nothing on screen says " + what + ". There is: " + Seen.all().stream().map(Seen::text).toList());
			return top ? found.getLast() : found.getFirst();
		});
	}

	private boolean sees(String text) {
		ctx.waitTick();
		return ctx.computeOnClient(mc -> Seen.all().stream().anyMatch(s -> s.text().equals(text)));
	}

	private void to(double x, double y) {
		double scale = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(x * scale, y * scale);
		ctx.waitTicks(2);
	}

	private void point(Seen s) { to((s.left() + s.right()) / 2, (s.top() + s.bottom()) / 2); }

	/** The topmost of these words. */
	private void click(String text, int button) {
		point(find(s -> s.text().equals(text), text, true));
		ctx.getInput().pressMouse(button);
		settle();
	}

	/** Long enough for what opens to unfold. That goes by the clock, and test ticks run faster than it. */
	private void settle() {
		long until = System.currentTimeMillis() + 280;
		do ctx.waitTick(); while (System.currentTimeMillis() < until);
	}

	private void open() {
		ctx.setScreen(ClickGui::new);
		settle();
	}

	private void press(int key) {
		ctx.getInput().pressKey(key);
		settle();
	}

	// The menu.

	private void windows() {
		ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
		ctx.waitForScreen(ClickGui.class);
		settle();
		ctx.takeScreenshot("g01-menu");
		click("Zoom", 0);
		check("Click switches", module("Zoom").enabled, "Zoom on");
		click("Zoom", 0);
		check("Click switches back", !module("Zoom").enabled, "Zoom off");
		click("Zoom", 2);
		Seen first = find(s -> s.text().equals("Zoom"), "Zoom", true), second = find(s -> s.text().equals("BlockOutline"), "BlockOutline", true);
		check("Middle click stars", module("Zoom").favorite && first.top() < second.top(), "Zoom is first");
		click("Zoom", 2);
		click("Chat", 1);
		check("Window folds", !sees("NameProtect"), "Chat folded");
		click("Chat", 1);
		check("Window unfolds", sees("NameProtect"), "Chat unfolded");

		Seen title = find(s -> s.text().equals("Client"), "Client", true);
		point(title);
		ctx.getInput().holdMouse(0);
		ctx.waitTick();
		to(title.left() + 40 * title.unit(), title.top() + 150 * title.unit());
		ctx.getInput().releaseMouse(0);
		ctx.waitTicks(2);
		Seen moved = find(s -> s.text().equals("Client"), "Client", true);
		check("Window drags", moved.top() > title.top() + 100 * title.unit() && Config.windows.containsKey("Client") && Config.windows.size() == 1, "saved at " + Arrays.toString(Config.windows.get("Client")));
		ctx.setScreen(() -> null);
		open();
		check("Window stays put", Math.abs(find(s -> s.text().equals("Client"), "Client", true).top() - moved.top()) < 2, "after opening again");
		click("Rift", 0);
		click("Reset Windows", 0);
		check("Windows go back", Config.windows.isEmpty() && Math.abs(find(s -> s.text().equals("Client"), "Client", true).top() - title.top()) < 2, "one row again");
	}

	private void settings() {
		click("Zoom", 1);
		check("Settings open beside", sees("Settings") && sees("Module") && sees("Factor"), "with two pages");
		NumberSetting factor = setting("Zoom", "Factor");
		Seen name = find(s -> s.text().equals("Factor"), "Factor", true);
		point(name);
		ctx.getInput().holdMouse(0);
		ctx.waitTick();
		to(name.right() + 60 * name.unit(), name.top() + 3);
		ctx.takeScreenshot("g02-settings");
		ctx.getInput().releaseMouse(0);
		double slid = factor.get();
		check("Slider drags", slid > 4.5 && slid < 9.5, slid);
		click("Factor", 1);
		check("Right click resets", factor.get() == 4, factor.get());
		click("Smooth", 0);
		check("Tick box", !((Setting.Toggle) setting("Zoom", "Smooth")).on(), "off");
		click("Module", 0);
		click("Unbound", 0);
		ctx.getInput().pressKey(InputConstants.KEY_E);
		ctx.waitTicks(3);
		List<String> clashes = ctx.computeOnClient(mc -> Modules.usersOf(InputConstants.KEY_E, module("Zoom")));
		check("Key set", module("Zoom").key == InputConstants.KEY_E && !clashes.isEmpty() && ctx.computeOnClient(mc -> mc.screen instanceof ClickGui), "E, which clashes with " + clashes);
		click("Only while held", 0);
		check("Key mode", !module("Zoom").hold, "toggles now");
		ctx.takeScreenshot("g03-module-page");
		click("Reset", 0);
		check("Reset keeps the key", ((Setting.Toggle) setting("Zoom", "Smooth")).on() && module("Zoom").key == InputConstants.KEY_E, "settings back, key kept");
		click("E !", 1);
		check("Right click clears a key", module("Zoom").key == -1, "unbound");
		click("Zoom", 1);
		check("Settings close", !sees("Module"), "same row again");

		click("Interface", 0);
		click("Rose", 0);
		ctx.takeScreenshot("g04-dropdown");
		click("Ocean", 0);
		check("Dropdown", Modules.INTERFACE.theme.is("Ocean") && !sees("Forest"), Modules.INTERFACE.theme.get());
		ctx.runOnClient(mc -> Modules.INTERFACE.theme.set("Custom"));
		click("Custom colour", 0);
		settle();
		Seen code = find(s -> s.text().equals("Reset"), "Reset", true);
		to(code.left() - 60 * code.unit(), code.top() - 45 * code.unit());
		ctx.getInput().pressMouse(0);
		ctx.waitTicks(3);
		int picked = Modules.INTERFACE.custom.argb();
		check("Colour picker", picked != 0xFF2AA7A0, Integer.toHexString(picked));
		ctx.takeScreenshot("g05-colour");
		to(code.left() - 30 * code.unit(), code.top() + 3);
		ctx.getInput().pressMouse(0);
		for (int i = 0; i < 7; i++) ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		ctx.getInput().typeChars("#8844CC");
		ctx.waitTicks(3);
		check("Colour typed", Modules.INTERFACE.custom.argb() == 0xFF8844CC, Integer.toHexString(Modules.INTERFACE.custom.argb()));
		press(InputConstants.KEY_RETURN);
		press(InputConstants.KEY_ESCAPE);
		check("Escape closes one thing at a time", ctx.computeOnClient(mc -> mc.screen instanceof ClickGui) && sees("Custom colour"), "the picker, not the menu");
		ctx.runOnClient(mc -> Modules.INTERFACE.settings().forEach(Setting::reset));
		click("Interface", 0);

		click("CustomText", 1);
		Seen field = find(s -> s.text().equals("Hello {name}"), "Hello {name}", true);
		point(field);
		ctx.getInput().pressMouse(0);
		press(InputConstants.KEY_END);
		ctx.getInput().typeChars("! {fps}");
		ctx.waitTicks(3);
		check("Text types", ((Setting.Text) setting("CustomText", "Text")).text().equals("Hello {name}! {fps}"), ((Setting.Text) setting("CustomText", "Text")).text());
		ctx.takeScreenshot("g06-text");
		press(InputConstants.KEY_RETURN);
		ctx.runOnClient(mc -> setting("CustomText", "Text").reset());
		click("CustomText", 1);
	}

	private void lists() {
		Setting.Names mobs = setting("ESP", "Mobs"), blocks = setting("BlockFinder", "Blocks");
		click("ESP", 1);
		ctx.takeScreenshot("g07-esp");
		click("Mob filter", 0);
		click("0 selected", 0);
		ctx.getInput().typeChars("zombie, bat");
		press(InputConstants.KEY_RETURN);
		check("List takes typed names", mobs.text().equals("zombie, bat") && mobs.ids().size() == 2, mobs.text());
		ctx.getInput().typeChars("creep");
		settle();
		click("Creeper", 0);
		check("List takes a click", mobs.ids().size() == 3 && mobs.unknown().isEmpty(), mobs.text());
		click("Creeper", 0);
		check("Click takes it off", mobs.text().equals("zombie, bat"), mobs.text());
		press(InputConstants.KEY_ESCAPE);
		check("Escape closes the list", ctx.computeOnClient(mc -> mc.screen instanceof ClickGui) && sees("2 selected"), "back at the settings");
		click("Mob filter", 0);
		click("ESP", 1);
		ctx.runOnClient(mc -> mobs.reset());

		click("BlockFinder", 1);
		click("3 selected", 0);
		settle();
		ctx.takeScreenshot("g08-blocks");
		ctx.getInput().typeChars("bee");
		settle();
		click("Beehive", 0);
		check("Block picked", blocks.has(net.minecraft.resources.Identifier.withDefaultNamespace("beehive")) && blocks.ids().size() == 4, blocks.text());
		ctx.takeScreenshot("g09-blocks-search");
		click("Clear", 0);
		check("List clears", blocks.ids().isEmpty(), "empty");
		click("Reset", 0);
		check("List resets", blocks.ids().size() == 3, blocks.text());
		ctx.runOnClient(mc -> blocks.set("diamond_ore, no_such_block"));
		press(InputConstants.KEY_ESCAPE);
		click("1 selected !", 0);
		check("Unknown names show", sees("no_such_block (not known)"), "listed as not known");
		click("no_such_block (not known)", 0);
		check("Unknown names go", blocks.text().equals("diamond_ore"), blocks.text());
		press(InputConstants.KEY_ESCAPE);
		// Far more than fits is refused whole, not cut short halfway through a name.
		boolean whole = ctx.computeOnClient(mc -> {
			for (var id : net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet()) blocks.add(id);
			return blocks.unknown().isEmpty() && blocks.text().length() <= blocks.most() && blocks.ids().size() > 200;
		});
		check("Full list stays whole", whole, blocks.ids().size() + " blocks");
		ctx.runOnClient(mc -> blocks.reset());
		click("BlockFinder", 1);
	}

	private void bar() {
		click("Modules", 0);
		point(find(s -> s.text().equals("Render"), "Render", true));
		settle();
		ctx.takeScreenshot("g10-modules-menu");
		click("Zoom", 0);
		check("Menu hides a module", module("Zoom").hidden, "Zoom");
		press(InputConstants.KEY_ESCAPE);
		check("Hidden module is gone", !sees("Zoom"), "not in its window");
		click("Modules", 0);
		point(find(s -> s.text().equals("Shown Categories"), "Shown Categories", true));
		settle();
		click("Chat", 0);
		check("Menu hides a window", Config.hiddenWindows.contains("Chat"), Config.hiddenWindows);
		var saved = ctx.computeOnClient(mc -> Config.settings());
		press(InputConstants.KEY_ESCAPE);
		check("Hidden window is gone", !sees("NameProtect") && saved.toString().contains("\"hidden\":[\"Zoom\"],\"hiddenWindows\":[\"Chat\"]"), "and saved");
		ctx.takeScreenshot("g11-hidden");
		ctx.runOnClient(mc -> {
			module("Zoom").hidden = false;
			Config.hiddenWindows.clear();
			Config.applySettings(saved);
		});
		check("Hidden comes back from a file", module("Zoom").hidden && Config.hiddenWindows.contains("Chat"), "both");
		ctx.runOnClient(mc -> {
			module("Zoom").hidden = false;
			Config.hiddenWindows.clear();
		});
		open();

		click("Rift", 0);
		point(find(s -> s.text().equals("Save Config"), "Save Config", true));
		settle();
		ctx.takeScreenshot("g12-rift-menu");
		click("As a new profile", 0);
		check("Menu saves a profile", ctx.computeOnClient(mc -> Profiles.names()).contains("Profile 1"), "Profile 1");
		NumberSetting factor = setting("Zoom", "Factor");
		ctx.runOnClient(mc -> factor.set(9));
		click("Rift", 0);
		point(find(s -> s.text().equals("Load Config"), "Load Config", true));
		settle();
		click("Profile 1", 0);
		check("Menu loads a profile", factor.get() == 4, factor.get());
		ctx.takeScreenshot("g13-message");
		ctx.runOnClient(mc -> Profiles.delete("Profile 1"));
		click("Rift", 0);
		// Pointing at another name with a list open goes to that list.
		point(find(s -> s.text().equals("Help"), "Help", true));
		settle();
		check("Bar follows the pointer", sees("Report Issue") && !sees("Save Config"), "Help open");
		click("Controls...", 0);
		ctx.takeScreenshot("g14-controls");
		click("Close", 0);
		click("Rift", 0);
		click("GUI Settings...", 0);
		ctx.waitTicks(3);
		ctx.takeScreenshot("g15-gui-settings");
		click("Done", 0);
		click("Rift", 0);
		click("About...", 0);
		ctx.takeScreenshot("g16-about");
		click("Close", 0);
		check("Dialogs close", !sees("Close"), "all gone");
		click("Minecraft", 0);
		boolean was = ctx.computeOnClient(mc -> mc.options.advancedItemTooltips);
		click("Advanced item tooltips", 0);
		check("Game option", ctx.computeOnClient(mc -> mc.options.advancedItemTooltips) != was, "switched");
		click("Advanced item tooltips", 0);
		press(InputConstants.KEY_ESCAPE);
	}

	private void search() {
		ctx.getInput().typeChars("full");
		settle();
		ctx.takeScreenshot("g17-search");
		press(InputConstants.KEY_RETURN);
		check("Search opens a module", sees("Strength") && sees("Module"), "Fullbright's settings");
		ctx.getInput().typeChars("storage range");
		ctx.waitTicks(3);
		press(InputConstants.KEY_RETURN);
		ctx.waitTicks(3);
		check("Search opens a setting", sees("Storage range") && sees("Module"), "in ESP, under its heading");
		ctx.takeScreenshot("g18-search-setting");
		ctx.getInput().typeChars("zoom");
		ctx.waitTicks(3);
		// The test tool leaves out that Shift is down.
		ctx.runOnClient(mc -> mc.screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, InputConstants.MOD_SHIFT)));
		check("Search switches a module", module("Zoom").enabled, "Shift and Enter");
		ctx.runOnClient(mc -> module("Zoom").enabled = false);
		press(InputConstants.KEY_ESCAPE);
		check("Escape leaves the search", ctx.computeOnClient(mc -> mc.screen instanceof ClickGui), "menu still open");
		ctx.getInput().typeChars("qqqq");
		ctx.waitTicks(3);
		check("Search finds nothing", sees("Nothing found"), "and says so");
		press(InputConstants.KEY_ESCAPE);
		ctx.runOnClient(mc -> module("Zoom").hidden = true);
		ctx.getInput().typeChars("zoom");
		ctx.waitTicks(3);
		press(InputConstants.KEY_RETURN);
		check("Search reaches a hidden module", sees("Factor") && sees("Done"), "in a dialog");
		press(InputConstants.KEY_ESCAPE);
		ctx.runOnClient(mc -> module("Zoom").hidden = false);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.takeScreenshot("g23-closing");
		check("Escape closes the menu", ctx.computeOnClient(mc -> mc.screen == null), "back in the game");
	}

	private void looks() {
		for (String size : new String[] {"Large", "Small"}) {
			ctx.runOnClient(mc -> Modules.INTERFACE.size.set(size));
			open();
			click("ModuleList", 1);
			boolean fits = ctx.computeOnClient(mc -> Seen.all().stream().allMatch(s -> s.left() >= -1 && s.right() <= mc.getWindow().getGuiScaledWidth() + 1 && s.bottom() <= mc.getWindow().getGuiScaledHeight() + 1));
			check(size + " menu fits", fits && Seen.all().size() > 70, Seen.all().size() + " words, all on screen");
			ctx.takeScreenshot("g19-" + size.toLowerCase(java.util.Locale.ROOT));
		}
		ctx.runOnClient(mc -> {
			Modules.INTERFACE.size.reset();
			Modules.INTERFACE.theme.set("High contrast");
		});
		open();
		click("ToolSaver", 1);
		ctx.takeScreenshot("g20-high-contrast");
		ctx.runOnClient(mc -> {
			Modules.INTERFACE.theme.set("Violet");
			Modules.INTERFACE.behind.set("Blur");
		});
		open();
		// The menu has blurred the world already, so this is where a second blur would crash the game.
		click("BlockFinder", 1);
		click("3 selected", 0);
		settle();
		check("Dialog over a blurred menu", sees("Available (" + ctx.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream().filter(b -> !b.defaultBlockState().isAir()).count() - 3) + ")"), "one blur a frame");
		press(InputConstants.KEY_ESCAPE);
		ctx.takeScreenshot("g21-violet-blur");
		ctx.runOnClient(mc -> {
			Modules.INTERFACE.settings().forEach(Setting::reset);
			Modules.INTERFACE.motion.set(false);
		});
		open();
		click("Fullbright", 1);
		check("Works without motion", sees("Strength"), "settings open");
		ctx.runOnClient(mc -> Modules.INTERFACE.motion.reset());
		ctx.getInput().resizeWindow(900, 700);
		settle();
		open();
		ctx.takeScreenshot("g22-small-window");
		ctx.getInput().resizeWindow(1920, 1080);
		settle();
	}

	// The HUD editor.

	private static HudModule part(String name) { return (HudModule) module(name); }

	private void drag(Seen from, double x, double y) {
		point(from);
		ctx.getInput().holdMouse(0);
		ctx.waitTick();
		to((from.left() + from.right()) / 2 + 8, (from.top() + from.bottom()) / 2 + 8);
		to(x, y);
	}

	private void parts() {
		open();
		click("HUD Editor", 0);
		check("Bar opens the HUD editor", ctx.computeOnClient(mc -> mc.screen instanceof HudEditor), "HudEditor");
		settle();
		ctx.takeScreenshot("g30-editor");
		double wide = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScaledWidth()), high = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScaledHeight());
		HudModule coords = part("Coordinates"), fps = part("FPS");
		drag(find(s -> s.text().startsWith("XYZ "), "XYZ", false), wide - 10, high - 5);
		ctx.takeScreenshot("g31-dragging");
		ctx.getInput().releaseMouse(0);
		ctx.waitTicks(2);
		check("Part drags", coords.place != null && coords.place[0] == 2 && coords.place[1] == 2, Arrays.toString(coords.place));
		point(find(s -> s.text().startsWith("XYZ "), "XYZ", false));
		ctx.getInput().pressMouse(1);
		settle();
		ctx.takeScreenshot("g32-part-menu");
		click("Put back in its place", 0);
		check("Part goes back", coords.place == null, "right click, then put back");

		Seen text = find(s -> s.text().startsWith("FPS "), "FPS", false);
		point(text);
		for (int i = 0; i < 5; i++) ctx.getInput().scroll(1);
		ctx.waitTicks(2);
		check("Part resizes", fps.scale.get() == 150, fps.scale.get());
		press(InputConstants.KEY_R);
		check("R puts all back", fps.scale.get() == 100 && coords.place == null, "normal size");
		// The name beside a part, then its two buttons.
		point(find(s -> s.text().startsWith("FPS "), "FPS", false));
		settle();
		Seen tag = find(s -> s.text().equals("FPS"), "FPS", false);
		double unit = tag.unit();
		// First on the name, which holds the buttons still.
		point(tag);
		to(tag.right() + 8 * unit, tag.top() + 3 * unit);
		ctx.takeScreenshot("g33-tag");
		ctx.getInput().pressMouse(0);
		settle();
		check("Gear opens settings", sees("Scale") && sees("Module"), "beside the part");
		ctx.takeScreenshot("g34-part-settings");
		press(InputConstants.KEY_ESCAPE);
		point(find(s -> s.text().startsWith("FPS "), "FPS", false));
		settle();
		tag = find(s -> s.text().equals("FPS"), "FPS", false);
		point(tag);
		to(tag.right() + 19 * unit, tag.top() + 3 * unit);
		ctx.getInput().pressMouse(0);
		ctx.waitTicks(3);
		check("Minus removes", !fps.enabled && ctx.computeOnClient(mc -> mc.screen instanceof HudEditor), "FPS off");
	}

	private void cards() {
		click("HUD Editor", 0);
		click("Search HUD parts...", 0);
		ctx.getInput().typeChars("keystr");
		ctx.waitTicks(3);
		press(InputConstants.KEY_RETURN);
		click("Keystrokes", 0);
		check("Card adds a part", part("Keystrokes").enabled && part("Keystrokes").place == null, "in its usual place");
		// Pointing at the card, not at the part.
		point(find(s -> s.text().equals("Keystrokes"), "Keystrokes", true));
		ctx.getInput().pressMouse(0);
		ctx.waitTicks(3);
		check("Card removes a part", !part("Keystrokes").enabled, "off again");
		double wide = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScaledWidth()), high = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScaledHeight());
		drag(find(s -> s.text().equals("Keystrokes"), "Keystrokes", true), wide * 0.3, high * 0.6);
		ctx.takeScreenshot("g35-card-dragging");
		check("Not added until dropped", !part("Keystrokes").enabled, "still off");
		ctx.getInput().releaseMouse(0);
		settle();
		int[] at = part("Keystrokes").place;
		check("Card drops a part", part("Keystrokes").enabled && at != null, Arrays.toString(at));
		ctx.takeScreenshot("g36-dropped");
		drag(find(s -> s.text().equals("Keystrokes"), "Keystrokes", true), wide * 0.5, high * 0.3);
		press(InputConstants.KEY_ESCAPE);
		ctx.getInput().releaseMouse(0);
		ctx.waitTicks(2);
		check("Escape lets go", Arrays.equals(at, part("Keystrokes").place) && ctx.computeOnClient(mc -> mc.screen instanceof HudEditor), "left where it was");
		click("keystr", 0);
		press(InputConstants.KEY_END);
		for (int i = 0; i < 6; i++) ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		press(InputConstants.KEY_RETURN);

		// Every part has a picture, with nothing worn, carried or active.
		String[] pages = {"g37-cards-top", "g38-cards-middle", "g39-cards-bottom"};
		point(find(s -> s.text().equals("Click to add, or drag to place"), "the cards", true));
		Seen hint = find(s -> s.text().equals("Click to add, or drag to place"), "the cards", true);
		to(hint.left() + 40 * hint.unit(), hint.top() + 60 * hint.unit());
		for (String page : pages) {
			ctx.takeScreenshot(page);
			for (int i = 0; i < 11; i++) ctx.getInput().scroll(-1);
			settle();
		}
		List<String> empty = ctx.computeOnClient(mc -> {
			HudModule.samples = true;
			try {
				return Modules.ALL.stream().filter(m -> m instanceof HudModule h && (h.width() <= 0 || h.height() <= 0)).map(m -> m.name).toList();
			} finally {
				HudModule.samples = false;
			}
		});
		check("Every card has a picture", empty.isEmpty(), empty.isEmpty() ? "all of them" : empty);
		check("No card failed", chat().stream().noneMatch(s -> s.contains("hit a problem")), "no messages");
		ctx.runOnClient(mc -> Modules.ALL.stream().filter(m -> m instanceof HudModule).forEach(m -> m.enabled = true));
		settle();
		ctx.takeScreenshot("g40-all-parts");
		click("Close", 0);
		check("Cards close", !sees("HUD parts") && sees("+ Add HUD parts"), "a button brings them back");
		ctx.takeScreenshot("g41-no-cards");
		click("+ Add HUD parts", 0);
		check("Cards open", sees("HUD parts"), "back");
		press(InputConstants.KEY_ESCAPE);
		check("Escape goes back to the menu", ctx.computeOnClient(mc -> mc.screen instanceof ClickGui), "ClickGui");
		boolean samples = ctx.computeOnClient(mc -> HudModule.samples);
		check("Examples stay in the editor", !samples, "off");
		ctx.runOnClient(mc -> Modules.ALL.forEach(m -> m.enabled = false));
	}
}
