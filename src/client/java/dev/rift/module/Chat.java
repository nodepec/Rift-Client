package dev.rift.module;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/** Changes to the chat and to names, on this screen only. */
public final class Chat {
	private Chat() {}

	public static final class BetterChat extends Module {
		private final NumberSetting lines = number("Lines to keep", "How far back you can scroll. The game keeps 100", 1000, 100, 5000, 100);
		private final Setting.Toggle keep = toggle("Keep when leaving", "Leaves the chat as it was when you change server or world", false);
		{ group("Highlight", "Colours messages worth noticing"); }
		private final Setting.Toggle mine = toggle("Your name", "Colours messages from others that say your name", true);
		private final Setting.Text words = text("Words", "Also colours messages with these, with commas between", "");
		private final Setting.Color color = color("Colour", "Colour of those messages", 0xFFD75E);
		private final Setting.Toggle sound = toggle("Sound", "Plays a note for them", true);
		{ group("Hide", "Leaves out messages you do not want"); }
		private final Setting.Text hide = text("Phrases", "Hides messages with any of these, with commas between", "");
		BetterChat() { super("BetterChat", Category.CHAT, "Longer chat, highlights and hidden phrases"); }

		public int lines(int vanilla) { return isActive() ? Math.max(vanilla, (int) lines.get()) : vanilla; }
		public boolean keeps() { return isActive() && keep.on(); }

		public boolean hides(Component message) {
			if (!isActive()) return false;
			String text = message.getString().toLowerCase(Locale.ROOT);
			for (String p : hide.parts()) if (text.contains(p.toLowerCase(Locale.ROOT))) return true;
			return false;
		}

		private static boolean says(String text, String word) {
			return !word.isBlank() && Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find();
		}

		/** What was said, without who said it. Null if you said it yourself. */
		private static String said(Component message, String me) {
			if (message.getContents() instanceof TranslatableContents t && t.getKey().startsWith("chat.type.") && t.getArgs().length >= 2) {
				Object who = t.getArgs()[0], what = t.getArgs()[t.getArgs().length - 1];
				if ((who instanceof Component c ? c.getString() : who.toString()).equals(me)) return null;
				return what instanceof Component c ? c.getString() : what.toString();
			}
			// Many servers send chat as plain lines with a format of their own, such as "[VIP] Name: hello".
			String text = message.getString();
			for (int i = 0; i < Math.min(text.length(), 60); i++) {
				if (":>\u00BB".indexOf(text.charAt(i)) < 0) continue;
				return says(text.substring(0, i), me) ? null : text.substring(i + 1);
			}
			return text;
		}

		public Component highlight(Component message) {
			if (!isActive() || MC.player == null) return message;
			String said = said(message, MC.player.getGameProfile().name());
			if (said == null) return message;
			boolean hit = mine.on() && says(said, MC.player.getGameProfile().name());
			for (String w : words.parts()) hit |= says(said, w);
			if (!hit) return message;
			if (sound.on()) MC.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1.2f));
			// Parts with a colour of their own keep it.
			return Component.empty().withStyle(Style.EMPTY.withColor(color.argb() & 0xFFFFFF)).append(message);
		}
	}

	/** Swaps your name as text is drawn, so it covers chat, the tab list, name tags and signs alike. */
	public static final class NameProtect extends Module {
		private final Setting.Text shown = text("Shown as", "What to show in place of your name", "Me");
		private final Setting.Toggle skin = toggle("Hide skin", "Shows a plain skin on you too", false);
		private volatile String name = "", instead = "Me";
		NameProtect() { super("NameProtect", Category.CHAT, "Hides your name on your screen, for pictures and streams"); }
		@Override protected void onStart() {
			name = MC.player.getGameProfile().name();
			onSettingChanged();
		}
		@Override protected void onSettingChanged() { instead = shown.text().isBlank() ? "Me" : shown.text(); }

		public boolean hidesSkin(PlayerInfo who) { return isActive() && skin.on() && who.getProfile().name().equals(name); }

		public String hide(String text) { return !isActive() || name.isEmpty() || text == null || !text.contains(name) ? text : text.replace(name, instead); }

		/** Letters arrive one at a time with their style, so gather them, look for the name, and hand on the changed line. */
		public FormattedCharSequence hide(FormattedCharSequence text) {
			if (!isActive() || name.isEmpty() || text == null) return text;
			StringBuilder all = new StringBuilder();
			List<Style> styles = new ArrayList<>();
			text.accept((i, style, c) -> {
				all.appendCodePoint(c);
				for (int k = Character.charCount(c); k > 0; k--) styles.add(style);
				return true;
			});
			if (all.indexOf(name) < 0) return text;
			List<FormattedCharSequence> out = new ArrayList<>();
			int at = 0;
			for (int hit = all.indexOf(name); hit >= 0; hit = all.indexOf(name, at)) {
				copy(all, styles, at, hit, out);
				out.add(FormattedCharSequence.forward(instead, styles.get(hit)));
				at = hit + name.length();
			}
			copy(all, styles, at, all.length(), out);
			return FormattedCharSequence.composite(out);
		}

		private static void copy(StringBuilder all, List<Style> styles, int from, int to, List<FormattedCharSequence> out) {
			for (int i = from; i < to; ) {
				int c = all.codePointAt(i);
				out.add(FormattedCharSequence.codepoint(c, styles.get(i)));
				i += Character.charCount(c);
			}
		}
	}
}
