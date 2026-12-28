package dev.rift;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.rift.module.HudModule;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.Setting;
import dev.rift.module.Worlds;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
	private static final int VERSION = 3, SAVE_DELAY = 20;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	public static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rift.json");
	/** From when Rift was called DetectLab. Read once if there is no rift.json, and never changed. */
	private static final Path OLD_FILE = FILE.resolveSibling("detectlab.json");

	/** Category window positions, by title. */
	public static final Map<String, int[]> windows = new LinkedHashMap<>();
	/** Titles of the category windows that are not shown. */
	public static final Set<String> hiddenWindows = new HashSet<>();
	/** By world and dimension. */
	public static final Map<String, List<Waypoint>> waypoints = new LinkedHashMap<>();
	/** Single-player keys from DetectLab, which used the world's display name. Each is claimed once. */
	public static final Set<String> oldWaypointKeys = new HashSet<>();
	/** Why settings are not being saved, for the GUI to show. Null when all is well. */
	public static String problem;
	private static int saveIn = -1;

	/** A colour of 0 means the default. */
	public record Waypoint(String name, int x, int y, int z, int color) {}

	private Config() {}

	/** Saves shortly, so dragging a slider does not write the file on every step. */
	public static void markDirty() { saveIn = SAVE_DELAY; }

	public static void tick() { if (saveIn >= 0 && saveIn-- == 0) save(); }

	/** Saves now if anything is waiting. */
	public static void flush() { if (saveIn >= 0) save(); }

	/** Null if there is no file, or if it cannot be used; then problem says why. */
	private static JsonObject read(Path file) {
		problem = null;
		if (!Files.exists(file)) return null;
		String what = file.getFileName().toString();
		try {
			if (JsonParser.parseString(Files.readString(file)) instanceof JsonObject o) {
				if (integer(o, "version", 2) <= VERSION) return o;
				problem = what + " is from a newer version, so changes are not being saved";
			} else {
				problem = what + " is not valid, so changes are not being saved";
			}
		} catch (IOException | JsonParseException e) {
			// Leave the file alone so a typo does not cost the user their settings.
			problem = what + " has a mistake in it, so changes are not being saved";
			RiftClient.LOG.error("Could not read {}", file, e);
		}
		return null;
	}

	public static void load() {
		boolean first = !Files.exists(FILE);
		JsonObject root = read(first ? OLD_FILE : FILE);
		if (root == null) {
			if (first) {
				if (problem != null) RiftClient.LOG.warn("Starting with default settings, as detectlab.json could not be read");
				problem = null;
				save();
			}
			return;
		}
		if (integer(root, "version", 2) < VERSION) migrate(root);
		applySettings(root);
		waypoints.clear();
		for (var e : object(root, "waypoints").entrySet()) {
			List<Waypoint> list = new ArrayList<>();
			if (e.getValue() instanceof JsonArray a) for (JsonElement w : a) {
				if (w instanceof JsonObject o && o.get("name") instanceof JsonPrimitive name)
					list.add(new Waypoint(name.getAsString(), integer(o, "x", 0), integer(o, "y", 64), integer(o, "z", 0), integer(o, "color", 0)));
			}
			waypoints.put(e.getKey(), list);
		}
		oldWaypointKeys.clear();
		oldWaypointKeys.addAll(strings(root, "oldWaypointKeys"));
		if (first) {
			save();
			RiftClient.LOG.info("Brought settings over from detectlab.json");
		}
	}

	private static void migrate(JsonObject root) {
		JsonObject modules = object(root, "modules");
		// Block outline had three numbers for its colour.
		JsonObject outline = object(object(modules, "BlockOutline"), "settings");
		if (outline.has("Red"))
			outline.addProperty("Colour", String.format("#%02X%02X%02X", channel(outline, "Red"), channel(outline, "Green"), channel(outline, "Blue")));
		// Keys always toggled. Keep that for keys already in use, whatever the new default.
		for (var e : modules.entrySet()) if (e.getValue() instanceof JsonObject o && integer(o, "key", -1) >= 0) o.addProperty("hold", false);
		// Server addresses were saved as typed.
		JsonObject places = new JsonObject();
		JsonArray old = new JsonArray();
		for (var e : object(root, "waypoints").entrySet()) {
			String key = e.getKey();
			int bar = key.lastIndexOf('|');
			if (key.startsWith("world:")) old.add(key);
			else if (bar > 0) key = Worlds.server(key.substring(0, bar)) + key.substring(bar);
			if (places.get(key) instanceof JsonArray a && e.getValue() instanceof JsonArray b) a.addAll(b);
			else places.add(key, e.getValue());
		}
		root.add("waypoints", places);
		root.add("oldWaypointKeys", old);
	}

	private static int channel(JsonObject o, String name) { return Math.clamp(integer(o, name, 0), 0, 255); }

	/** Modules and layout: the parts a profile holds. Anything missing is left as it is. */
	public static void applySettings(JsonObject from) {
		JsonObject modules = object(from, "modules");
		for (Module m : Modules.ALL) {
			if (!(modules.get(m.name) instanceof JsonObject e)) continue;
			m.enabled = bool(e, "enabled", m.enabled);
			m.key = integer(e, "key", m.key);
			m.hold = bool(e, "hold", m.hold);
			JsonObject values = object(e, "settings");
			for (Setting s : m.settings()) if (values.has(s.name)) s.fromJson(values.get(s.name));
		}
		if (from.has("favorites")) {
			List<String> stars = strings(from, "favorites");
			for (Module m : Modules.ALL) m.favorite = stars.contains(m.name);
		}
		if (from.has("hidden")) {
			List<String> names = strings(from, "hidden");
			for (Module m : Modules.ALL) m.hidden = names.contains(m.name);
		}
		if (from.has("hiddenWindows")) {
			hiddenWindows.clear();
			hiddenWindows.addAll(strings(from, "hiddenWindows"));
		}
		// Before 3.3 windows were wider, so places from then would leave them out of line. Files from then say nothing of hidden modules.
		if (from.has("windows") && from.has("hidden")) {
			windows.clear();
			for (var e : object(from, "windows").entrySet()) {
				int[] v = integers(e.getValue(), 2);
				if (v != null) windows.put(e.getKey(), v);
			}
		}
		if (from.has("hud")) for (Module m : Modules.ALL)
			if (m instanceof HudModule h) h.place = integers(object(from, "hud").get(m.name), 4);
	}

	public static JsonObject settings() {
		JsonObject out = new JsonObject(), modules = new JsonObject(), places = new JsonObject(), hud = new JsonObject();
		JsonArray stars = new JsonArray(), hidden = new JsonArray(), hiddenTitles = new JsonArray();
		for (Module m : Modules.ALL) {
			JsonObject e = new JsonObject(), values = new JsonObject();
			e.addProperty("enabled", m.savedEnabled());
			e.addProperty("key", m.key);
			e.addProperty("hold", m.hold);
			for (Setting s : m.settings()) {
				JsonElement v = s.toJson();
				if (v != null) values.add(s.name, v);
			}
			e.add("settings", values);
			modules.add(m.name, e);
			if (m.favorite) stars.add(m.name);
			if (m.hidden) hidden.add(m.name);
			if (m instanceof HudModule h && h.place != null) hud.add(m.name, GSON.toJsonTree(h.place));
		}
		hiddenWindows.stream().sorted().forEach(hiddenTitles::add);
		windows.forEach((k, v) -> places.add(k, GSON.toJsonTree(v)));
		out.add("modules", modules);
		out.add("favorites", stars);
		out.add("hidden", hidden);
		out.add("hiddenWindows", hiddenTitles);
		out.add("windows", places);
		out.add("hud", hud);
		return out;
	}

	public static void save() {
		saveIn = -1;
		// Finds out whether a file that could not be used has been put right.
		read(FILE);
		if (problem != null) return;
		JsonObject out = new JsonObject();
		out.addProperty("version", VERSION);
		settings().entrySet().forEach(e -> out.add(e.getKey(), e.getValue()));
		out.add("waypoints", GSON.toJsonTree(waypoints));
		out.add("oldWaypointKeys", GSON.toJsonTree(oldWaypointKeys));
		try {
			write(FILE, out);
		} catch (IOException e) {
			problem = "rift.json could not be written, so changes are not being saved";
			RiftClient.LOG.error("Could not save {}", FILE, e);
		}
	}

	/** Writes a copy and swaps it in, so a crash halfway cannot leave a broken file. */
	static void write(Path file, JsonObject what) throws IOException {
		Files.createDirectories(file.getParent());
		Path part = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(part, GSON.toJson(what));
		try {
			Files.move(part, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	static String text(JsonObject what) { return GSON.toJson(what); }

	private static JsonObject object(JsonObject o, String name) { return o.get(name) instanceof JsonObject v ? v : new JsonObject(); }
	static int integer(JsonObject o, String name, int otherwise) {
		return o.get(name) instanceof JsonPrimitive p && p.isNumber() ? p.getAsInt() : otherwise;
	}
	private static boolean bool(JsonObject o, String name, boolean otherwise) {
		return o.get(name) instanceof JsonPrimitive p && p.isBoolean() ? p.getAsBoolean() : otherwise;
	}
	private static List<String> strings(JsonObject o, String name) {
		List<String> out = new ArrayList<>();
		if (o.get(name) instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonPrimitive p && p.isString()) out.add(p.getAsString());
		return out;
	}
	private static int[] integers(JsonElement e, int count) {
		if (!(e instanceof JsonArray a) || a.size() != count) return null;
		int[] out = new int[count];
		for (int i = 0; i < count; i++) {
			if (!(a.get(i) instanceof JsonPrimitive p) || !p.isNumber()) return null;
			out[i] = p.getAsInt();
		}
		return out;
	}
}
