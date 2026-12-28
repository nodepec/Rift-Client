package dev.rift.module;

import dev.rift.Config;
import dev.rift.Profiles;
import dev.rift.gui.ClickGui;
import dev.rift.gui.HudEditor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Settings of the client itself. */
public final class ClientModules {
	private ClientModules() {}

	public static final class Interface extends Module {
		public final Setting.Choice theme = choice("Theme", "Colours of the menu and HUD", "Rose", "Ocean", "Forest", "Amber", "Violet", "Slate", "Custom", "High contrast"),
			size = choice("Size", "Size of the menu and HUD", "Normal", "Large", "Small");
		public final Setting.Color custom = color("Custom colour", "Used by the Custom theme", 0x2AA7A0);
		public final Setting.Choice behind = choice("Menu background", "What happens to the world behind the menu", "Dim", "Blur", "Clear");
		public final Setting.Toggle motion = toggle("Menu motion", "Slides the menu in and fades switches", true),
			notices = toggle("Pop-ups", "Says at the bottom right when a key switches a module", true);
		public final Setting.Toggle hudBackground = toggle("HUD background", "Puts a dark panel behind HUD text", false),
			debug = toggle("Debug log", "Notes in the game log when modules start and stop", false);
		Interface() {
			super("Interface", Category.CLIENT, "Looks of the menu and HUD");
			alwaysOn = true;
			button("Edit HUD", "Drag HUD parts where you want them", () -> MC.setScreen(new HudEditor()));
			button("Reset windows", "Puts the menu windows back", () -> {
				Config.windows.clear();
				Config.markDirty();
				MC.setScreen(new ClickGui());
			});
		}
	}

	/** The list changes as profiles come and go, so its rows are made each time. */
	public static final class ProfileList extends Module {
		private final Setting.Choice click = new Setting.Choice("On click", "What clicking a profile below does", "Load", "Overwrite", "Delete");
		private final List<Setting> fixed = List.of(
			run("Save as new", "Saves all settings as a new profile", Profiles::saveNew),
			run("Copy settings", "Copies settings as text to share. Leaves out waypoints", () -> {
				MC.keyboardHandler.setClipboard(Profiles.export());
				return "Copied settings to the clipboard";
			}),
			run("Paste settings", "Uses settings someone shared, from the clipboard", () -> Profiles.importText(MC.keyboardHandler.getClipboard())),
			run("Undo load", "Goes back to the settings before the last load or paste", Profiles::undo));

		ProfileList() {
			super("Profiles", Category.CLIENT, "Saves and shares sets of settings");
			alwaysOn = true;
		}

		/** Back to Load after every use, so a delete is always chosen on purpose. */
		private Setting run(String name, String description, Supplier<String> action) {
			return new Setting.Button(name, description, () -> {
				ClickGui.say(action.get());
				click.reset();
			});
		}

		private String use(String name) {
			return switch (click.get()) {
				case "Overwrite" -> Profiles.save(name);
				case "Delete" -> Profiles.delete(name);
				default -> Profiles.load(name);
			};
		}

		@Override public List<Setting> settings() {
			List<Setting> out = new ArrayList<>(fixed);
			if (Profiles.names().isEmpty()) return out;
			out.add(click);
			for (String n : Profiles.names()) out.add(run(n, click.get() + "s this profile", () -> use(n)));
			return out;
		}
	}
}
