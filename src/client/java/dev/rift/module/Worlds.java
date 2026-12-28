package dev.rift.module;

import dev.rift.ServerGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;

/** Names the current world and dimension, for things saved per place. */
public final class Worlds {
	private Worlds() {}

	/** By save folder, as two worlds can share a display name. */
	public static String key() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return "";
		var server = mc.getSingleplayerServer();
		String place = server != null ? "world:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
			: mc.getCurrentServer() != null ? ServerGuard.normalise(mc.getCurrentServer().ip) : "unknown";
		return place + "|" + mc.level.dimension().identifier();
	}

	/** The key DetectLab 2 used in single-player, or null elsewhere. */
	static String oldKey() {
		Minecraft mc = Minecraft.getInstance();
		var server = mc.getSingleplayerServer();
		return server == null || mc.level == null ? null : "world:" + server.getWorldData().getLevelName() + "|" + mc.level.dimension().identifier();
	}
}
