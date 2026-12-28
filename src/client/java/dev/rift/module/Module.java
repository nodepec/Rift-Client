package dev.rift.module;

import dev.rift.Config;
import dev.rift.RiftClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public abstract class Module {
	public enum Category { RENDER("Render"), WORLD("World"), HUD("HUD"), UTILITY("Utility"), CHAT("Chat"), CLIENT("Client");
		public final String title;
		Category(String title) { this.title = title; }
	}

	protected static final Minecraft MC = Minecraft.getInstance();

	public final String name, description;
	public final Category category;
	private final List<Setting> settings = new ArrayList<>();
	/** What the user asked for. */
	public boolean enabled;
	/** Holds settings only, so there is nothing to switch. */
	public boolean alwaysOn;
	/** Shown first in its window. */
	public boolean favorite;
	/** Left out of the menu. It still works. */
	public boolean hidden;
	/** GLFW key code, or -1. */
	public int key = -1;
	/** On only while the key is held, rather than toggled by it. */
	public boolean hold;
	/** On because the key is down now, so not a choice to save. */
	private boolean held;
	/** An always-on module that failed. Others are simply switched off. */
	private boolean broken;
	/** What is really running: enabled, and in a world. Read from render threads. */
	private volatile boolean active;

	protected Module(String name, Category category, String description) {
		this.name = name;
		this.category = category;
		this.description = description;
	}

	/** What the GUI lists. */
	public List<Setting> settings() { return settings; }

	protected final <S extends Setting> S add(S s) {
		settings.add(link(s));
		return s;
	}

	/** Watches a setting without listing it. */
	protected final <S extends Setting> S link(S s) {
		s.listen(() -> {
			onSettingChanged();
			Config.markDirty();
		});
		return s;
	}

	protected final NumberSetting number(String name, String description, double value, double min, double max, double step) {
		return add(new NumberSetting(name, description, value, min, max, step));
	}

	protected final Setting.Toggle toggle(String name, String description, boolean on) { return add(new Setting.Toggle(name, description, on)); }
	protected final Setting.Choice choice(String name, String description, String... options) { return add(new Setting.Choice(name, description, options)); }
	protected final Setting.Color color(String name, String description, int rgb) { return add(new Setting.Color(name, description, rgb)); }
	protected final Setting.Names names(String name, String description, net.minecraft.core.Registry<?> known) { return names(name, description, known, ""); }
	protected final Setting.Names names(String name, String description, net.minecraft.core.Registry<?> known, String initial) { return add(new Setting.Names(name, description, known, initial)); }
	protected final Setting.Text text(String name, String description, String initial) { return add(new Setting.Text(name, description, initial)); }
	protected final void group(String name, String description) { add(new Setting.Group(name, description)); }
	protected final Setting.Button button(String name, String description, Runnable action) { return add(new Setting.Button(name, description, action)); }

	public final boolean isActive() { return active; }

	public final void toggle() {
		enabled = !enabled;
		held = false;
		Config.markDirty();
	}

	/** Enabled by choice, not by a held key. */
	public final boolean savedEnabled() { return enabled && !held; }

	final void keyDown() {
		if (!hold) toggle();
		else if (!enabled) enabled = held = true;
	}

	final void keyUp() {
		if (held) enabled = held = false;
	}

	final boolean isHeld() { return held; }

	final void update() {
		boolean want = (enabled || alwaysOn && !broken) && MC.player != null && MC.level != null;
		guarded(() -> {
			if (want != active) {
				active = want;
				if (want) onStart(); else onStop();
				if (Modules.INTERFACE.debug.on()) RiftClient.LOG.info("{} {}", name, want ? "started" : "stopped");
			}
			if (active) tick();
		});
	}

	final void worldChanged() { if (active) guarded(this::onWorldChange); }

	final void renderFrame(Vec3 camera, float partial) { if (active) guarded(() -> frame(camera, partial)); }

	/** One faulty module is switched off, rather than taking the game down with it. */
	public final void guarded(Runnable work) {
		try {
			work.run();
		} catch (Exception | LinkageError e) {
			RiftClient.LOG.error("{} failed and was switched off", name, e);
			enabled = held = active = false;
			broken = true;
			try {
				onStop();
			} catch (Exception | LinkageError again) {
				RiftClient.LOG.error("{} could not clean up", name, again);
			}
			Config.markDirty();
			Utility.tell(name + " hit a problem and was switched off. The details are in the game log.");
		}
	}

	protected void onStart() {}

	/** The player and world may already be gone here. */
	protected void onStop() {}

	/** A new dimension, a respawn into another world, or a server switch, while running. */
	protected void onWorldChange() {}

	protected void onSettingChanged() {}

	protected void tick() {}

	/** Any key pressed in the world while running, for a Setting.Key of its own. */
	protected void onKey(int key) {}

	/** A word on how it is set, for the module list. Empty for none. */
	public String info() { return ""; }

	/** Every frame, for shapes in the world that must follow the camera. */
	protected void frame(Vec3 camera, float partial) {}
}
