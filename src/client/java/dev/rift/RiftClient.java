package dev.rift;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.gui.ClickGui;
import dev.rift.gui.Hud;
import dev.rift.module.Modules;
import dev.rift.module.Utility;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RiftClient implements ClientModInitializer {
	public static final String ID = "rift";
	public static final Logger LOG = LoggerFactory.getLogger("Rift");
	public static final String VERSION = FabricLoader.getInstance().getModContainer(ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
	public static KeyMapping open;
	/** Set by /rift, as the chat screen closes after the command runs. */
	public static boolean openNext;

	@Override
	public void onInitializeClient() {
		Config.load();
		open = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.rift.open",
			InputConstants.KEY_RSHIFT, KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"))));
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			boolean show = false;
			while (open.consumeClick()) show = true;
			if ((show || openNext) && mc.player != null && mc.screen == null) {
				mc.setScreen(new ClickGui());
				openNext = false;
			}
			Modules.tick(mc);
			Config.tick();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(Config::flush));
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.flush());
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "modules"), Hud::render);
		Utility.register();
		LOG.info("Rift ready: {} modules", Modules.ALL.size());
	}
}
