package dev.rift;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Restricted modules run only in single-player, on this computer, or on servers listed in the config. */
public final class ServerGuard {
	private static final Set<String> LOCAL = Set.of("localhost", "127.0.0.1", "::1", "[::1]");
	private static String lastAddress;
	private static List<String> lastList;
	private static boolean lastAnswer;

	private ServerGuard() {}

	public static boolean allowed() {
		Minecraft mc = Minecraft.getInstance();
		return mc.hasSingleplayerServer() || allows(mc.getCurrentServer());
	}

	/** Asked every tick, so the answer is kept until the server or the list changes. */
	public static boolean allows(ServerData server) {
		if (server == null) return false;
		List<String> list = Config.allowedServers;
		if (!server.ip.equals(lastAddress) || list != lastList) {
			String host = host(server.ip);
			lastAnswer = LOCAL.contains(host) || list.stream().anyMatch(s -> host(s).equals(host));
			lastAddress = server.ip;
			lastList = list;
		}
		return lastAnswer;
	}

	private static String host(String address) {
		return ServerAddress.parseString(address.trim()).getHost().toLowerCase(Locale.ROOT);
	}

	/** One spelling per server: lower case, and no port when it is the usual one. */
	public static String normalise(String address) {
		int port = ServerAddress.parseString(address.trim()).getPort();
		return host(address) + (port == 25565 ? "" : ":" + port);
	}
}
