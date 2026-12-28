package dev.rift;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.rift.gui.ClickGui;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Named sets of module settings and layout. They never hold waypoints, so sharing one does not give away
 * where you live.
 * Most methods return the message to show.
 */
public final class Profiles {
	private static final Path DIR = Config.FILE.resolveSibling("rift-profiles");
	private static final int MAX_LENGTH = 256 * 1024;
	private static List<String> names;
	/** The settings before the last profile was applied. */
	private static JsonObject previous;

	private Profiles() {}

	public static Path folder() { return DIR; }

	public static List<String> names() {
		if (names != null) return names;
		if (!Files.isDirectory(DIR)) return names = List.of();
		try (Stream<Path> files = Files.list(DIR)) {
			names = files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
				.map(n -> n.substring(0, n.length() - 5)).filter(Profiles::valid).sorted(String.CASE_INSENSITIVE_ORDER).toList();
		} catch (IOException e) {
			RiftClient.LOG.error("Could not list profiles", e);
			names = List.of();
		}
		return names;
	}

	private static boolean valid(String name) { return name.matches("[A-Za-z0-9][A-Za-z0-9 _-]{0,31}") && !name.endsWith(" "); }
	private static Path file(String name) { return DIR.resolve(name + ".json"); }

	private static JsonObject snapshot() {
		JsonObject o = new JsonObject();
		o.addProperty("riftProfile", 1);
		Config.settings().entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
		// The build guide's centre is a place in your world.
		o.getAsJsonObject("modules").getAsJsonObject("BuildGuide").getAsJsonObject("settings").remove("Centre");
		return o;
	}

	public static String save(String name) {
		if (!valid(name)) return "Profile names can use letters, numbers, spaces, - and _, up to 32 characters";
		try {
			Config.write(file(name), snapshot());
			return "Saved profile " + name;
		} catch (IOException e) {
			RiftClient.LOG.error("Could not save profile {}", name, e);
			return "Could not save profile " + name + ". The details are in the game log";
		} finally {
			names = null;
		}
	}

	/** Saves under the first free name. */
	public static String saveNew() {
		int n = 1;
		while (names().contains("Profile " + n)) n++;
		return save("Profile " + n);
	}

	public static String load(String name) {
		if (!valid(name) || !Files.exists(file(name))) return "No profile called " + name;
		try {
			String wrong = apply(Files.readString(file(name)));
			return wrong != null ? name + ": " + wrong : "Loaded profile " + name;
		} catch (IOException e) {
			RiftClient.LOG.error("Could not read profile {}", name, e);
			return "Could not read profile " + name + ". The details are in the game log";
		}
	}

	public static String delete(String name) {
		if (!valid(name) || !Files.exists(file(name))) return "No profile called " + name;
		try {
			Files.delete(file(name));
			return "Deleted profile " + name;
		} catch (IOException e) {
			RiftClient.LOG.error("Could not delete profile {}", name, e);
			return "Could not delete profile " + name;
		} finally {
			names = null;
		}
	}

	public static String export() { return Config.text(snapshot()); }

	public static String importText(String text) {
		String wrong = apply(text);
		return wrong != null ? wrong : "Imported settings from the clipboard";
	}

	public static String undo() {
		if (previous == null) return "There is nothing to undo";
		JsonObject back = previous;
		previous = snapshot();
		apply(back);
		return "Went back to the settings from before";
	}

	/** Null if it worked, or what was wrong. */
	private static String apply(String text) {
		if (text == null || text.length() > MAX_LENGTH) return "That is not a Rift profile";
		JsonObject o;
		try {
			o = JsonParser.parseString(text) instanceof JsonObject parsed ? parsed : null;
		} catch (JsonParseException e) {
			o = null;
		}
		if (o == null || !o.has("modules") || Config.integer(o, "riftProfile", 0) != 1) return "That is not a Rift profile";
		previous = snapshot();
		apply(o);
		return null;
	}

	private static void apply(JsonObject settings) {
		Config.applySettings(settings);
		Config.markDirty();
		// Profiles know where the windows go, and you may be looking at them.
		ClickGui.rearrange();
	}
}
