package dev.rift.module;

import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;

/** How the world around you looks. Only the picture changes: the game still goes by the real weather and biome. */
public final class Scene {
	private Scene() {}

	public static final class Ambience extends Module {
		private record Tint(Setting.Toggle on, Setting.Color color) {}
		{ group("Sky", "Colours of the sky and the air"); }
		private final Tint sky = tint("Sky", "Colours the sky", true, 0x6A5ACD), clouds = tint("Clouds", "Colours the clouds", true, 0xFFC4DD),
			fog = tint("Fog", "Colours the haze in the distance", true, 0xB59AE8), sunrise = tint("Sunrise", "Colours the glow at dawn and dusk", false, 0xFF7AB6);
		private final Setting.Toggle night = toggle("Darker at night", "Dims these colours after dark, as the game does", true);
		{ group("Ground", "Colours of water and plants. Changing these redraws the world"); }
		private final Tint water = tint("Water", "Colours water", false, 0x2BC4B6), grass = tint("Grass", "Colours grass", false, 0x7FCB5A), leaves = tint("Leaves", "Colours leaves that change with the biome", false, 0x5FA84A);
		private static final int SETTLE = 5;
		/** The ground colours in the world as drawn now. */
		private String drawn = "";
		private int settled;

		Ambience() { super("Ambience", Category.WORLD, "Recolours the sky, clouds, fog, water and plants"); }

		private Tint tint(String name, String what, boolean on, int rgb) { return new Tint(toggle(name, what, on), color(name + " colour", "Colour for " + name.toLowerCase(java.util.Locale.ROOT), rgb)); }

		private Tint tintOf(EnvironmentAttribute<?> what) {
			if (what == EnvironmentAttributes.SKY_COLOR) return sky;
			if (what == EnvironmentAttributes.CLOUD_COLOR) return clouds;
			if (what == EnvironmentAttributes.FOG_COLOR) return fog;
			return what == EnvironmentAttributes.SUNRISE_SUNSET_COLOR ? sunrise : null;
		}

		/** The colour to show in place of the game's own. */
		public Object color(EnvironmentAttribute<?> what, Object real) {
			if (!isActive() || !(real instanceof Integer old)) return real;
			Tint tint = tintOf(what);
			if (tint == null || !tint.on.on()) return real;
			int c = tint.color.argb();
			if (night.on() && tint != sunrise) c = ARGB.scaleRGB(c, Math.max(ARGB.red(old), Math.max(ARGB.green(old), ARGB.blue(old))) / 255f);
			// See-through parts, such as clouds, stay so.
			return old & 0xFF000000 | c & 0xFFFFFF;
		}

		/** Called from chunk building threads. */
		public int water(int real) { return ground(water, real); }
		public int grass(int real) { return ground(grass, real); }
		public int leaves(int real) { return ground(leaves, real); }
		private int ground(Tint t, int real) { return isActive() && t.on.on() ? t.color.argb() : real; }

		private String ground() {
			StringBuilder out = new StringBuilder();
			for (Tint t : new Tint[] {water, grass, leaves}) out.append(t.on.on() ? t.color.argb() : "-").append(' ');
			return out.toString().equals("- - - ") ? "" : out.toString();
		}

		private void redraw(String now) {
			if (now.equals(drawn)) return;
			drawn = now;
			if (MC.level == null) return;
			MC.level.clearTintCaches();
			MC.levelRenderer.allChanged();
		}

		@Override protected void onStart() { redraw(ground()); }
		@Override protected void onStop() { redraw(""); }
		@Override protected void onSettingChanged() { settled = 0; }
		/** Once a dragged slider rests, not at every step of it. */
		@Override protected void tick() { if (++settled == SETTLE) redraw(ground()); }
	}

	public static final class WeatherChanger extends Module {
		private final Setting.Choice weather = choice("Weather", "What to show. Thunder is dark, without lightning", "Clear", "Rain", "Thunder", "Snow");
		WeatherChanger() { super("WeatherChanger", Category.WORLD, "Shows other weather, on your screen only"); }
		@Override public String info() { return weather.get(); }
		public float rain() { return weather.is("Clear") ? 0 : 1; }
		public float thunder() { return weather.is("Thunder") ? 1 : 0; }
		/** What falls, also where the biome is too dry or too warm for it. */
		public Biome.Precipitation falling() { return weather.is("Snow") ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN; }
	}
}
