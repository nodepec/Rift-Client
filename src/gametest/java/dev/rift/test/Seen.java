package dev.rift.test;

import java.util.ArrayList;
import java.util.List;

/** The words of the last frame and where they are, in the game's own units. */
public record Seen(String text, float left, float top, float right, float bottom) {
	private static Object frame;
	private static List<Seen> now = new ArrayList<>(), last = List.of();

	public static void add(Object of, String text, float left, float top, float right, float bottom) {
		if (of != frame) {
			frame = of;
			last = now;
			now = new ArrayList<>();
		}
		now.add(new Seen(text, left, top, right, bottom));
	}

	/** How big one of Rift's units is here, going by letters 8 of them high. */
	double unit() { return (bottom - top) / 8; }

	/** In the order they were drawn, so what lies on top comes last. */
	static List<Seen> all() { return now.isEmpty() ? last : now; }
}
