package dev.rift.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/** One option of a module. Values read from a file are checked, and bad ones ignored. */
public abstract class Setting {
	public final String name, description;
	private Runnable listener = () -> {};

	protected Setting(String name, String description) {
		this.name = name;
		this.description = description;
	}

	/** Null for settings with nothing to save. */
	public abstract JsonElement toJson();

	public abstract void fromJson(JsonElement e);

	public abstract void reset();

	final void listen(Runnable r) { listener = r; }

	protected final void changed() { listener.run(); }

	public static final class Toggle extends Setting {
		private final boolean initial;
		private volatile boolean on;

		Toggle(String name, String description, boolean initial) {
			super(name, description);
			this.initial = on = initial;
		}

		public boolean on() { return on; }
		public void set(boolean v) { if (v != on) { on = v; changed(); } }
		@Override public JsonElement toJson() { return new JsonPrimitive(on); }
		@Override public void fromJson(JsonElement e) { if (e instanceof JsonPrimitive p && p.isBoolean()) set(p.getAsBoolean()); }
		@Override public void reset() { set(initial); }
	}

	public static final class Choice extends Setting {
		public final List<String> options;
		private volatile int index;

		/** The first option is the default. */
		Choice(String name, String description, String... options) {
			super(name, description);
			this.options = List.of(options);
		}

		public String get() { return options.get(index); }
		public boolean is(String option) { return get().equals(option); }
		public void step(int by) { index = Math.floorMod(index + by, options.size()); changed(); }
		/** One of the options. Anything else is ignored. */
		public void set(String option) {
			int i = options.indexOf(option);
			if (i >= 0 && i != index) { index = i; changed(); }
		}
		@Override public JsonElement toJson() { return new JsonPrimitive(get()); }
		@Override public void fromJson(JsonElement e) {
			if (e instanceof JsonPrimitive p && p.isString()) set(p.getAsString());
		}
		@Override public void reset() { index = 0; changed(); }
	}

	/** An opaque colour, saved as #RRGGBB. */
	public static final class Color extends Setting {
		private final int initial;
		private volatile int rgb;

		Color(String name, String description, int rgb) {
			super(name, description);
			this.initial = this.rgb = rgb & 0xFFFFFF;
		}

		public int argb() { return 0xFF000000 | rgb; }
		public int argb(double opacity) { return (int) Math.round(Math.clamp(opacity, 0, 1) * 255) << 24 | rgb; }
		public void set(int c) {
			if ((c & 0xFFFFFF) == rgb) return;
			rgb = c & 0xFFFFFF;
			changed();
		}
		@Override public JsonElement toJson() { return new JsonPrimitive(String.format(Locale.ROOT, "#%06X", rgb)); }
		@Override public void fromJson(JsonElement e) {
			if (!(e instanceof JsonPrimitive p) || !p.isString() || !p.getAsString().matches("#[0-9a-fA-F]{6}")) return;
			set(Integer.parseInt(p.getAsString().substring(1), 16));
		}
		@Override public void reset() { set(initial); }
	}

	/** A GLFW key code, or -1 for none. */
	public static final class Key extends Setting {
		private final int initial;
		private int key;

		Key(String name, String description, int key) {
			super(name, description);
			this.initial = this.key = key;
		}

		public int get() { return key; }
		public void set(int k) { key = k; changed(); }
		@Override public JsonElement toJson() { return new JsonPrimitive(key); }
		@Override public void fromJson(JsonElement e) { if (e instanceof JsonPrimitive p && p.isNumber()) set(p.getAsInt()); }
		@Override public void reset() { set(initial); }
	}

	/** A block position in one world and dimension, taken from where you stand. */
	public static final class Place extends Setting {
		private String world = "";
		private int x, y, z;

		Place(String name, String description) { super(name, description); }

		public boolean here() { return !world.isEmpty() && world.equals(Worlds.key()); }
		public int x() { return x; }
		public int y() { return y; }
		public int z() { return z; }
		public void setHere() {
			if (Module.MC.player == null) return;
			var at = Module.MC.player.blockPosition();
			world = Worlds.key();
			x = at.getX(); y = at.getY(); z = at.getZ();
			changed();
		}
		@Override public JsonElement toJson() {
			JsonObject o = new JsonObject();
			o.addProperty("world", world);
			o.addProperty("x", x);
			o.addProperty("y", y);
			o.addProperty("z", z);
			return o;
		}
		@Override public void fromJson(JsonElement e) {
			if (!(e instanceof JsonObject o)) return;
			try {
				int nx = o.get("x").getAsInt(), ny = o.get("y").getAsInt(), nz = o.get("z").getAsInt();
				world = o.get("world").getAsString();
				x = nx; y = ny; z = nz;
				changed();
			} catch (RuntimeException bad) {
				// Incomplete or the wrong type: keep what we have.
			}
		}
		@Override public void reset() { world = ""; changed(); }
	}

	/** Something you type. */
	public static class Text extends Setting {
		private final String initial;
		private volatile String text;

		Text(String name, String description, String initial) {
			super(name, description);
			this.initial = text = initial;
		}

		public final String text() { return text; }
		/** The most characters it holds. */
		public int most() { return 300; }
		/** The parts between commas, without blanks. */
		public final List<String> parts() { return java.util.Arrays.stream(text.split(",")).map(String::trim).filter(p -> !p.isEmpty()).toList(); }
		public final void set(String typed) {
			String next = typed.length() > most() ? typed.substring(0, most()) : typed;
			if (next.equals(text)) return;
			text = next;
			read();
			changed();
		}
		/** After the text changes, before anyone is told. */
		void read() {}
		/** Whether this can be typed here. */
		public boolean accepts(int character) { return character >= ' ' && character != 127 && character != 167; }
		@Override public JsonElement toJson() { return new JsonPrimitive(text); }
		@Override public void fromJson(JsonElement e) { if (e instanceof JsonPrimitive p && p.isString()) set(p.getAsString()); }
		@Override public void reset() { set(initial); }
	}

	/** Names of things in the game, kept as text with commas between them. */
	public static final class Names extends Text {
		private final Registry<?> known;
		private volatile Set<Identifier> ids = Set.of();
		private volatile List<String> unknown = List.of();

		Names(String name, String description, Registry<?> known, String initial) {
			super(name, description, initial);
			this.known = known;
			read();
		}

		@Override public int most() { return 6000; }
		public Registry<?> known() { return known; }
		public Set<Identifier> ids() { return ids; }
		public boolean has(Identifier id) { return ids.contains(id); }
		/** Parts that name nothing in the game. */
		public List<String> unknown() { return unknown; }
		private static Identifier read(String part) { return Identifier.tryParse(part.toLowerCase(Locale.ROOT).replace(' ', '_')); }
		/** False if there is no room for it. */
		public boolean add(Identifier id) {
			if (has(id)) return true;
			String name = id.getNamespace().equals("minecraft") ? id.getPath() : id.toString(), next = parts().isEmpty() ? name : String.join(", ", parts()) + ", " + name;
			if (next.length() > most()) return false;
			set(next);
			return true;
		}
		public void remove(Identifier id) { set(String.join(", ", parts().stream().filter(p -> !id.equals(read(p))).toList())); }
		/** Takes off a part that names nothing. */
		public void remove(String part) { set(String.join(", ", parts().stream().filter(p -> !p.equals(part)).toList())); }
		@Override void read() {
			Set<Identifier> good = new HashSet<>();
			List<String> bad = new ArrayList<>();
			for (String part : parts()) {
				Identifier id = read(part);
				if (id != null && known.containsKey(id)) good.add(id);
				else bad.add(part);
			}
			ids = Set.copyOf(good);
			unknown = List.copyOf(bad);
		}
		@Override public boolean accepts(int character) { return Character.isLetterOrDigit(character) || " ,_:-/.".indexOf(character) >= 0; }
	}

	/** A heading the menu can fold. The settings after it, up to the next heading, belong to it. */
	public static final class Group extends Setting {
		Group(String name, String description) { super(name, description); }
		@Override public JsonElement toJson() { return null; }
		@Override public void fromJson(JsonElement e) {}
		@Override public void reset() {}
	}

	public static final class Button extends Setting {
		private final Runnable action;

		public Button(String name, String description, Runnable action) {
			super(name, description);
			this.action = action;
		}

		public void press() { action.run(); }
		@Override public JsonElement toJson() { return null; }
		@Override public void fromJson(JsonElement e) {}
		@Override public void reset() {}
	}
}
