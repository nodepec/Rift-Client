package dev.rift.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Locale;

public final class NumberSetting extends Setting {
	public final double min, max, step;
	private final double initial;
	private volatile double value;

	NumberSetting(String name, String description, double value, double min, double max, double step) {
		super(name, description);
		this.min = min;
		this.max = max;
		this.step = step;
		this.initial = this.value = value;
	}

	public double get() { return value; }

	public void set(double v) {
		if (!Double.isFinite(v)) return;
		// The second rounding drops noise such as 0.6000000000000001.
		double next = Math.clamp(Math.round(Math.round(v / step) * step * 1e6) / 1e6, min, max);
		if (next == value) return;
		value = next;
		changed();
	}

	public String text() { return String.format(Locale.ROOT, step >= 1 ? "%.0f" : step >= 0.1 && step != 0.25 ? "%.1f" : "%.2f", value); }

	@Override public JsonElement toJson() { return new JsonPrimitive(value); }
	@Override public void fromJson(JsonElement e) { if (e instanceof JsonPrimitive p && p.isNumber()) set(p.getAsDouble()); }
	@Override public void reset() { set(initial); }
}
