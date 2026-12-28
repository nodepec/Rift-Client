package dev.rift.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.gui.ClickGui;
import dev.rift.gui.Hud;
import dev.rift.gui.HudEditor;
import dev.rift.module.BlockFinder;
import dev.rift.module.Guides;
import dev.rift.module.HudExtras;
import dev.rift.module.HudModule;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.NumberSetting;
import dev.rift.module.Setting;
import dev.rift.module.Tweaks;
import dev.rift.module.Utility;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The second half: what 3.2 added. */
@SuppressWarnings("UnstableApiUsage")
public final class MoreTest extends TestKit {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (skips(2)) return;
		ctx = context;
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> Modules.ALL.forEach(m -> {
			m.enabled = m.favorite = false;
			m.settings().forEach(Setting::reset);
			if (m instanceof HudModule h) h.place = null;
		}));
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			server = world.getServer();
			server.runCommand("gamemode creative @p");
			server.runCommand("difficulty peaceful");
			server.runCommand("time set noon");
			server.runCommand("gamerule advance_time false");
			world.getClientWorld().waitForChunksRender();
			ambience(world);
			weather();
			finder(world);
			paths();
			mining();
			looking();
			overlays(world);
			items();
			chatAndNames();
			parts();
			menu();
			everything();
			ctx.runOnClient(mc -> Modules.ALL.forEach(m -> m.enabled = false));
			ctx.waitTicks(2);
			check("All modules stop again", Modules.ALL.stream().noneMatch(m -> m.isActive() && !m.alwaysOn), "none active");
		}
		reconnect();
		finish();
	}

	private void colour(String module, String setting, int rgb) {
		ctx.runOnClient(mc -> { for (int i = 0; i < 3; i++) ((Setting.Color) setting(module, setting)).setChannel(i, rgb >> 16 - 8 * i & 255); });
	}
	private void on(String module, String... settings) { ctx.runOnClient(mc -> { for (String s : settings) ((Setting.Toggle) setting(module, s)).set(true); }); }
	private void number(String module, String setting, double v) { ctx.runOnClient(mc -> ((NumberSetting) setting(module, setting)).set(v)); }
	private void type(String module, String setting, String v) { ctx.runOnClient(mc -> ((Setting.Text) setting(module, setting)).set(v)); }
	private void reset(String module) { ctx.runOnClient(mc -> module(module).settings().forEach(Setting::reset)); }
	private static String rgb(double[] c) { return String.format("%.0f %.0f %.0f", c[0], c[1], c[2]); }

	private void ambience(TestSingleplayerContext world) {
		server.runCommand("fill 3 -61 6 8 -61 12 minecraft:water");
		server.runCommand("fill -8 -60 14 -4 -57 14 minecraft:oak_leaves[persistent=true]");
		tp("0.5 -60 0.5 0 -8");
		ctx.waitTicks(20);
		int exact = sky();
		double[] before = color(0.45, 0.1, 0.55, 0.15);
		int real = grass();
		colour("Ambience", "Sky colour", 0xE02020);
		colour("Ambience", "Grass colour", 0x3060FF);
		on("Ambience", "Water", "Grass", "Leaves");
		set(true, "Ambience");
		world.getClientWorld().waitForChunksRender();
		ctx.waitTicks(30);
		double[] now = color(0.45, 0.1, 0.55, 0.15);
		check("Ambience sky", before[2] > before[0] && now[0] > now[2] * 1.5, rgb(before) + " to " + rgb(now));
		check("Ambience ground", grass() == 0x3060FF && real != grass(), Integer.toHexString(real) + " to " + Integer.toHexString(grass()));
		double[] ground = color(0.3, 0.75, 0.4, 0.8);
		check("Ambience redraws the ground", ground[2] > ground[1], rgb(ground));
		photo("m1-ambience");
		set(false, "Ambience");
		world.getClientWorld().waitForChunksRender();
		ctx.waitTicks(30);
		double[] after = color(0.45, 0.1, 0.55, 0.15), back = color(0.3, 0.75, 0.4, 0.8);
		check("Ambience leaves no trace", sky() == exact && Math.abs(after[2] - before[2]) < 40 && back[1] > back[2] && grass() == real, "sky " + Integer.toHexString(exact) + " to " + Integer.toHexString(sky()) + ", " + rgb(after) + ", ground " + rgb(back));
		reset("Ambience");
	}

	/** As the game reports it. On the screen the dark corners fade slowly after you join, so pixels differ a little. */
	private int sky() { return ctx.computeOnClient(mc -> mc.gameRenderer.getMainCamera().attributeProbe().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_COLOR, 1)); }
	private int grass() { return ctx.computeOnClient(mc -> mc.level.getBlockTint(new BlockPos(0, -61, 5), BiomeColors.GRASS_COLOR_RESOLVER) & 0xFFFFFF); }

	private void weather() {
		server.runCommand("weather clear");
		ctx.waitTicks(5);
		choose("WeatherChanger", "Weather", "Snow");
		set(true, "WeatherChanger");
		ctx.waitTicks(20);
		boolean[] c = ctx.computeOnClient(mc -> new boolean[] {mc.level.getRainLevel(1) == 1, mc.level.isRaining(), mc.level.isRainingAt(mc.player.blockPosition())});
		check("WeatherChanger only in the picture", c[0] && !c[1] && !c[2] && !server.computeOnServer(s -> s.overworld().isRaining()), "drawn, while the game's own rules still see clear weather");
		photo("m2-snow");
		server.runCommand("weather thunder");
		ctx.waitFor(mc -> mc.level.getLevelData().isRaining(), 200);
		choose("WeatherChanger", "Weather", "Clear");
		ctx.waitFor(mc -> mc.level.isRaining(), 400);
		check("WeatherChanger clears a storm", ctx.computeOnClient(mc -> mc.level.getRainLevel(1) == 0 && mc.level.getThunderLevel(1) == 0), "nothing drawn, and it still counts as rain");
		set(false, "WeatherChanger");
		check("WeatherChanger stops", ctx.computeOnClient(mc -> mc.level.getRainLevel(1)) > 0.2, "the storm is back");
		server.runCommand("weather clear");
		reset("WeatherChanger");
	}

	private void finder(TestSingleplayerContext world) {
		server.runCommand("fill -4 -60 20 4 -56 24 minecraft:stone");
		server.runCommand("setblock 0 -58 22 minecraft:diamond_ore");
		server.runCommand("setblock 2 -59 22 minecraft:spawner");
		server.runCommand("setblock 40 -60 40 minecraft:spawner");
		tp("0.5 -60 12.5 0 -5");
		type("BlockFinder", "Blocks", "diamond_ore, spawner, nonsense");
		on("BlockFinder", "Names");
		set(true, "BlockFinder");
		ctx.waitTicks(60);
		BlockFinder f = (BlockFinder) module("BlockFinder");
		List<BlockPos> found = ctx.computeOnClient(mc -> f.found());
		check("BlockFinder", found.size() == 3 && found.getFirst().equals(new BlockPos(2, -59, 22)) || found.size() == 3 && found.getFirst().equals(new BlockPos(0, -58, 22)), found);
		photo("m3-block-finder");
		server.runCommand("setblock 0 -58 22 minecraft:stone");
		ctx.waitTicks(10);
		check("BlockFinder drops what is gone", ctx.computeOnClient(mc -> f.found()).size() == 2, "two left");
		number("BlockFinder", "Range", 16);
		ctx.waitTicks(20);
		check("BlockFinder range", ctx.computeOnClient(mc -> f.found()).size() == 1, "one in range");
		set(false, "BlockFinder");
		reset("BlockFinder");
	}

	private void paths() {
		server.runCommand("gamemode survival @p");
		tp("20.5 -60 0.5 0 0");
		set(true, "Breadcrumbs");
		Guides.Breadcrumbs b = (Guides.Breadcrumbs) module("Breadcrumbs");
		ctx.getInput().holdKeyFor(o -> o.keyUp, 40);
		int walked = b.size();
		tp("14.5 -60 4.5 -60 20");
		ctx.getInput().holdKeyFor(o -> o.keyLeft, 20);
		check("Breadcrumbs", walked > 8 && b.size() > walked, walked + " points, then " + b.size());
		tp("10.5 -58 4.5 -70 20");
		photo("m4-breadcrumbs");
		set(false, "Breadcrumbs");
		check("Breadcrumbs forgets", b.size() == 0, "empty once off");

		server.runCommand("setblock 30 -60 5 minecraft:gold_block");
		server.runCommand("setblock 33 -59 8 minecraft:gold_block");
		set(true, "Measure");
		Guides.Measure m = (Guides.Measure) module("Measure");
		server.runCommand("execute anchored eyes run tp @p 30.5 -60 1.5 facing 30.5 -59.5 5.5");
		ctx.waitTicks(5);
		ctx.getInput().pressKey(InputConstants.KEY_N);
		server.runCommand("execute anchored eyes run tp @p 33.5 -60 1.5 facing 33.5 -58.5 8.5");
		ctx.waitTicks(5);
		ctx.getInput().pressKey(InputConstants.KEY_N);
		ctx.waitTicks(2);
		check("Measure", m.size().equals("4 x 2 x 4, 32 blocks, 4.4 apart"), m.size());
		tp("28.5 -58 0.5 -25 15");
		photo("m5-measure");
		set(false, "Measure");
		check("Measure forgets", m.size().isEmpty(), "empty once off");
	}

	private void mining() {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe[damage=100]");
		server.runCommand("setblock 0 -60 2 minecraft:obsidian");
		tp("0.5 -60 0 0 25");
		set(true, "BreakProgress");
		Guides.BreakProgress p = (Guides.BreakProgress) module("BreakProgress");
		ctx.getInput().holdKey(o -> o.keyAttack);
		ctx.waitTicks(30);
		String label = ctx.computeOnClient(mc -> p.label());
		photo("m6-break-progress");
		ctx.getInput().releaseKey(o -> o.keyAttack);
		ctx.waitTicks(3);
		check("BreakProgress", label.matches("\\d+%  [\\d.]+s") && ctx.computeOnClient(mc -> p.label()).isEmpty(), label);
		set(false, "BreakProgress");

		server.runCommand("setblock 0 -60 2 minecraft:netherrack");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe[damage=246]");
		set(true, "ToolSaver");
		ctx.getInput().holdKeyFor(o -> o.keyAttack, 20);
		boolean kept = !server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, -60, 2)).isAir());
		set(false, "ToolSaver");
		ctx.getInput().holdKeyFor(o -> o.keyAttack, 20);
		ctx.waitTicks(3);
		check("ToolSaver", kept && server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, -60, 2)).isAir()), "block kept with it, mined without it");
	}

	private void looking() {
		server.runCommand("gamemode creative @p");
		tp("0.5 -60 -4.5 0 10");
		ctx.runOnClient(mc -> module("FreeLook").key = InputConstants.KEY_F9);
		ctx.getInput().holdKey(InputConstants.KEY_F9);
		ctx.waitTicks(3);
		float[] was = view();
		// The game ignores the first move after a screen closes.
		ctx.getInput().moveCursor(1, 0);
		ctx.getInput().moveCursor(300, 0);
		ctx.waitTicks(3);
		float[] now = view();
		photo("m7-free-look");
		ctx.getInput().releaseKey(InputConstants.KEY_F9);
		ctx.waitTicks(3);
		float[] end = view();
		check("FreeLook", Math.abs(now[0] - was[0]) > 20 && now[1] == was[1] && Math.abs(end[0] - end[1]) < 0.1 && ctx.computeOnClient(mc -> mc.options.getCameraType()) == CameraType.FIRST_PERSON,
			String.format("camera %.0f to %.0f, player still %.0f, then first person again", was[0], now[0], now[1]));
		ctx.runOnClient(mc -> module("FreeLook").key = -1);

		choose("Crosshair", "Style", "Dot");
		colour("Crosshair", "Colour", 0x00FF00);
		number("Crosshair", "Thickness", 10);
		set(true, "Crosshair");
		double[] dot = color(0.4985, 0.4975, 0.5015, 0.5025);
		check("Crosshair", dot[1] > 240 && dot[0] < 20 && dot[2] < 20, rgb(dot));
		reset("Crosshair");
		photo("m8-crosshair");
		set(false, "Crosshair");

		server.runCommand("kill @e[type=item]");
		String[] drops = {"-1 iron_sword 1", "0 diamond 40", "1 oak_log 1", "2 bread 3", "-2 grass_block 20"};
		for (String d : drops) {
			String[] w = d.split(" ");
			server.runCommand("summon minecraft:item " + w[0] + ".5 -60 -2 {PickupDelay:32767,Item:{id:\"minecraft:" + w[1] + "\",count:" + w[2] + "}}");
		}
		tp("0.5 -60 -4.5 0 35");
		set(true, "ItemPhysics");
		ctx.waitTicks(20);
		photo("m9-item-physics");
		set(false, "ItemPhysics");
		photo("m9b-items-without");
		server.runCommand("kill @e[type=item]");
	}

	/** Where the camera looks, then where the player does. */
	private float[] view() { return ctx.computeOnClient(mc -> new float[] {mc.gameRenderer.getMainCamera().yRot(), mc.player.getYRot()}); }

	private void overlays(TestSingleplayerContext world) {
		tp("0.5 -60 0.5 0 30");
		server.runCommand("effect give @p minecraft:blindness 60 0 true");
		ctx.waitTicks(30);
		double blind = brightness();
		on("NoRender", "Blindness", "Nausea", "Distance fog", "Thick fog", "Enchant glint", "Titles", "Item names");
		set(true, "NoRender");
		ctx.waitTicks(5);
		double sees = brightness();
		check("NoRender blindness", sees > blind * 1.5, String.format("%.0f to %.0f", blind, sees));
		server.runCommand("effect clear @p");

		server.runCommand("effect give @p minecraft:nausea 60 0 true");
		ctx.waitTicks(80);
		double still = wobble();
		set(false, "NoRender");
		double moving = wobble();
		check("NoRender nausea", still < moving / 3, String.format("the picture moves %.2f with it hidden, %.2f without", still, moving));
		server.runCommand("effect clear @p");

		server.runCommand("fill -3 -60 -30 3 -55 -14 minecraft:glass");
		server.runCommand("fill -2 -60 -29 2 -56 -15 minecraft:lava");
		tp("0.5 -59 -28 0 0");
		server.runCommand("effect give @p minecraft:fire_resistance 60 0 true");
		ctx.waitTicks(10);
		double[] thick = color(0.3, 0.3, 0.7, 0.7);
		ctx.takeScreenshot("m10-lava-without");
		set(true, "NoRender");
		ctx.waitTicks(10);
		double[] thin = color(0.3, 0.3, 0.7, 0.7);
		ctx.takeScreenshot("m10b-lava-clear");
		check("NoRender thick fog", Math.abs(thick[0] - thin[0]) + Math.abs(thick[1] - thin[1]) + Math.abs(thick[2] - thin[2]) > 15, rgb(thick) + " to " + rgb(thin));
		set(false, "NoRender");
		reset("NoRender");
		tp("0.5 -60 0.5 0 0");
		server.runCommand("fill -3 -60 -30 3 -55 -14 minecraft:air");
		server.runCommand("effect clear @p");
	}

	/** How much the picture changes over a third of a second. */
	private double wobble() {
		ctx.waitTicks(4);
		double most = 0;
		List<double[]> before = grid();
		for (int i = 0; i < 3; i++) {
			ctx.waitTicks(3);
			List<double[]> now = grid();
			double sum = 0;
			for (int k = 0; k < now.size(); k++) for (int c = 0; c < 3; c++) sum += Math.abs(now.get(k)[c] - before.get(k)[c]);
			most = Math.max(most, sum / now.size() / 3);
			before = now;
		}
		return most;
	}

	private List<double[]> grid() {
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < 4; i++) out.add(color(0.2 + i * 0.16, 0.42, 0.21 + i * 0.16, 0.44));
		return out;
	}

	private void items() {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:map");
		tp("0.5 -60 0.5 0 -20");
		ctx.getInput().holdKeyFor(o -> o.keyUse, 2);
		ctx.waitTicks(20);
		int slot = ctx.computeOnClient(mc -> {
			for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.FILLED_MAP)) return i;
			return -1;
		});
		// A map only fills in while it is held.
		ctx.getInput().pressKey(o -> o.keyHotbarSlots[slot]);
		ctx.waitTicks(40);
		set(true, "BetterTooltips");
		on("BetterTooltips", "Fuel", "Repair cost");
		boolean picture = ctx.computeOnClient(mc -> mc.player.getInventory().contains(s -> s.is(net.minecraft.world.item.Items.FILLED_MAP) && s.getTooltipImage().isPresent()
			&& mc.level.getMapData(s.get(net.minecraft.core.component.DataComponents.MAP_ID)).colors[64 * 128 + 64] != 0));
		check("Map preview", picture, "a map in your hand has a picture");
		server.runCommand("item replace entity @p weapon.offhand with minecraft:coal[repair_cost=3]");
		ctx.waitTicks(3);
		List<String> tip = ctx.computeOnClient(mc -> mc.player.getOffhandItem().getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList());
		check("Tooltip fuel and repair cost", tip.contains("Fuel: smelts 8") && tip.contains("Repair cost: 3 levels more"), tip);
		server.runCommand("gamemode survival @p");
		ctx.waitTicks(3);
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitTicks(3);
		// The hotbar row of the inventory, at the game's own scale.
		double g = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(960 + (-88 + 8 + slot * 18 + 8) * g, 540 + (-83 + 142 + 8) * g);
		photo("m11-map-preview");
		ctx.setScreen(() -> null);
		ctx.getInput().pressKey(o -> o.keyHotbarSlots[0]);
		set(false, "BetterTooltips");
		reset("BetterTooltips");
		server.runCommand("clear @p");

		server.runCommand("setblock 0 -60 2 minecraft:chest");
		String[] stock = {"0 dirt 10", "4 diamond 3", "9 dirt 60", "12 iron_sword 1", "20 diamond 64", "26 apple 5"};
		for (String i : stock) {
			String[] p = i.split(" ");
			server.runCommand("item replace block 0 -60 2 container." + p[0] + " with minecraft:" + p[1] + " " + p[2]);
		}
		tp("0.5 -60 0 0 25");
		type("ItemHighlight", "Items", "diamond");
		set(true, "ItemHighlight");
		ctx.getInput().holdKeyFor(o -> o.keyUse, 2);
		ctx.waitForScreen(ContainerScreen.class);
		ctx.waitTicks(3);
		boolean[] marks = ctx.computeOnClient(mc -> {
			var c = mc.player.containerMenu;
			return new boolean[] {Modules.ITEM_HIGHLIGHT.marks(c.getSlot(4).getItem()), Modules.ITEM_HIGHLIGHT.marks(c.getSlot(12).getItem()), Modules.ITEM_HIGHLIGHT.marks(c.getSlot(1).getItem())};
		});
		check("ItemHighlight", marks[0] && !marks[1] && !marks[2], "diamonds, not a sword or an empty slot");
		photo("m12-item-highlight");
		choose("ItemHighlight", "Style", "Darken others");
		photo("m12b-item-darken");
		ctx.setScreen(() -> null);
		set(false, "ItemHighlight");
		reset("ItemHighlight");
		server.runCommand("setblock 0 -60 2 minecraft:air");

		type("SoundFilter", "Also mute", "entity.cow.ambient");
		on("SoundFilter", "Pistons");
		set(true, "SoundFilter");
		int[] muted = ctx.computeOnClient(mc -> {
			int start = Modules.SOUND_FILTER.muted();
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.COW_AMBIENT, 1));
			int one = Modules.SOUND_FILTER.muted();
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PISTON_EXTEND, 1));
			int two = Modules.SOUND_FILTER.muted();
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PIG_AMBIENT, 1));
			return new int[] {one - start, two - one, Modules.SOUND_FILTER.muted() - two};
		});
		check("SoundFilter", muted[0] == 1 && muted[1] == 1 && muted[2] == 0, "cow and piston muted, pig heard");
		set(false, "SoundFilter");
		reset("SoundFilter");
	}

	private void say(String text) { ctx.runOnClient(mc -> mc.gui.getChat().addMessage(Component.literal(text))); }

	private void chatAndNames() {
		String me = ctx.computeOnClient(mc -> mc.player.getGameProfile().name());
		set(true, "BetterChat");
		type("BetterChat", "Words", "creeper");
		type("BetterChat", "Phrases", "buy now, free gems");
		ctx.runOnClient(mc -> { for (int i = 0; i < 300; i++) mc.gui.getChat().addMessage(Component.literal("line " + i)); });
		check("BetterChat keeps more", chat().size() >= 300, chat().size() + " lines");
		say("Shop: BUY NOW and save");
		check("BetterChat hides", chat().getFirst().equals("line 299"), chat().getFirst());
		int[] tint = ctx.computeOnClient(mc -> new int[] {tinted("Bob: hi " + me + "!"), tinted("<" + me + "> hello"), tinted("Bob: a creeper"), tinted("Bob: creepers"), tinted("Bob: hi " + me + "x")});
		check("BetterChat highlights", tint[0] == 1 && tint[1] == 0 && tint[2] == 1 && tint[3] == 0 && tint[4] == 0, "your name and whole words, not your own messages");
		say("Bob: hi " + me + ", watch out");
		say("Bob: there is a creeper behind you");
		say("<" + me + "> thanks");

		int own = ctx.computeOnClient(mc -> mc.font.width(me));
		set(true, "NameProtect");
		int[] w = ctx.computeOnClient(mc -> new int[] {mc.font.width(me), mc.font.width(Component.literal(me)), mc.font.width(Component.literal(me).getVisualOrderText()), mc.font.width("Me"), mc.font.width("Hello")});
		check("NameProtect", w[0] == w[3] && w[1] == w[3] && w[2] == w[3] && own != w[3] && w[4] > 0, "your name is as wide as Me everywhere");
		StringBuilder seen = new StringBuilder();
		ctx.runOnClient(mc -> Modules.NAME_PROTECT.hide(Component.literal("a " + me + " b " + me).getVisualOrderText()).accept((i, s, c) -> { seen.appendCodePoint(c); return true; }));
		check("NameProtect in styled text", seen.toString().equals("a Me b Me"), seen);

		server.runCommand("scoreboard objectives add t dummy");
		server.runCommand("scoreboard objectives setdisplay list t");
		set(true, "BetterTab");
		ctx.waitTicks(3);
		ctx.getInput().holdKey(o -> o.keyPlayerList);
		photo("m13-chat-tab-name");
		ctx.getInput().releaseKey(o -> o.keyPlayerList);
		set(false, "NameProtect");
		boolean marked = ctx.computeOnClient(mc -> {
			var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			var color = mc.gui.getTabList().getNameForDisplay(info).getStyle().getColor();
			return color != null && color.getValue() == 0xFFD75E && Modules.BETTER_TAB.most(80) == 200 && Modules.BETTER_TAB.rows(20) == 20;
		});
		check("BetterTab", marked, "marks you, and lists up to 200");
		server.runCommand("scoreboard objectives remove t");
		set(false, "BetterTab", "BetterChat");
		reset("BetterChat");
	}

	private static int tinted(String text) {
		var c = Modules.BETTER_CHAT.highlight(Component.literal(text)).getStyle().getColor();
		return c == null ? 0 : 1;
	}

	private void parts() {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		String[] kit = {"weapon.mainhand torch 12", "inventory.3 torch 40", "inventory.4 bread 7", "inventory.13 diamond 64", "armor.chest elytra 1", "armor.head iron_helmet 1", "inventory.20 iron_pickaxe 1"};
		for (String k : kit) {
			String[] p = k.split(" ");
			server.runCommand("item replace entity @p " + p[0] + " with minecraft:" + p[1] + " " + p[2]);
		}
		server.runCommand("effect give @p minecraft:speed 90 1");
		server.runCommand("effect give @p minecraft:strength 8 0");
		server.runCommand("effect give @p minecraft:night_vision 90 0");
		type("ItemCounter", "Also count", "bread, diamond, bow");
		type("CustomText", "Text", "Hi {name} | y {y} {oops}");
		on("Session", "Deaths");
		on("ModuleList", "Side bar");
		choose("ModuleList", "Colour", "Rainbow");
		String[] names = {"FPS", "Coordinates", "Rotation", "Dimension", "Server", "Session", "Flight", "Effects", "Armor", "ItemCounter", "CustomText", "Watermark", "Compass", "Inventory", "Keystrokes", "PlayerModel", "ModuleList",
			"Zoom", "TimeChanger", "Waypoints", "WeatherChanger"};
		set(true, names);
		tp("0.5 -60 0.5 135 0");
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("wp add Tower"));
		tp("20.5 -60 20.5 135 0");
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.getInput().holdKey(o -> o.keyJump);
		ctx.waitTicks(20);
		photo("m14-hud-parts");
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.getInput().releaseKey(o -> o.keyJump);
		List<String> l = lines();
		String me = ctx.computeOnClient(mc -> mc.player.getGameProfile().name());
		for (String start : new String[] {"In the Overworld", "Single-player", "Played ", "Travelled ", "Deaths 0", "Rift 3.", "Yaw 135.0", "Hi " + me, "y -"})
			check("HUD part " + start.replace(me, "name"), l.stream().anyMatch(s -> s.startsWith(start)), "listed");
		check("CustomText keeps mistakes visible", l.stream().anyMatch(s -> s.endsWith("{oops}")), "{oops} stays");
		check("ModuleList details", l.contains("Zoom 4.0x") && l.contains("TimeChanger 12:00") && l.contains("WeatherChanger Clear"), l);
		List<String> counts = ctx.computeOnClient(mc -> ((HudExtras.ItemCounter) module("ItemCounter")).shown());
		check("ItemCounter", counts.equals(List.of("torch 52", "bow 0", "bread 7", "diamond 64")), counts);

		tp("0.5 40 0.5 0 20");
		ctx.waitTicks(4);
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		ctx.waitTicks(8);
		check("Flight", lines().stream().anyMatch(s -> s.startsWith("Gliding ")) && lines().stream().anyMatch(s -> s.startsWith("Elytra 7:")), lines().stream().filter(s -> s.matches("(Gliding|Height|Pitch|Elytra).*")).toList());
		photo("m15-flight");
		server.runCommand("gamemode creative @p");
		tp("0.5 -60 0.5 0 0");

		HudModule fps = (HudModule) module("FPS");
		ctx.setScreen(HudEditor::new);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("xaerominimap") ? 325 : 20, 12);
		ctx.waitTick();
		for (int i = 0; i < 10; i++) ctx.getInput().scroll(1);
		ctx.waitTicks(2);
		check("HUD part resizes", fps.scale.get() == 200, fps.scale.get());
		ctx.takeScreenshot("m16-hud-editor");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> fps.scale.reset());
		set(false, names);
		for (String n : names) reset(n);

		ctx.runOnClient(mc -> module("Clock").key = InputConstants.KEY_F10);
		ctx.getInput().pressKey(InputConstants.KEY_F10);
		check("Pop-up on a key", ctx.computeOnClient(mc -> Hud.notices()).equals(List.of("Clock on")), ctx.computeOnClient(mc -> Hud.notices()));
		ctx.waitTicks(8);
		photo("m17-pop-up");
		ctx.getInput().pressKey(InputConstants.KEY_F10);
		check("Pop-up replaces the last", ctx.computeOnClient(mc -> Hud.notices()).equals(List.of("Clock off")), ctx.computeOnClient(mc -> Hud.notices()));
		ctx.runOnClient(mc -> module("Clock").key = -1);

		set(true, "Waypoints");
		ctx.runOnClient(mc -> setting("Waypoints", "Save this spot"));
		ctx.runOnClient(mc -> ((Setting.Button) setting("Waypoints", "Save this spot")).press());
		boolean saved = ctx.computeOnClient(mc -> Utility.Waypoints.here().stream().anyMatch(w -> w.name().equals("Place 1")));
		ctx.runOnClient(mc -> ((Setting.Button) setting("Waypoints", "Remove Place 1")).press());
		check("Waypoints from the menu", saved && ctx.computeOnClient(mc -> Utility.Waypoints.here().stream().noneMatch(w -> w.name().equals("Place 1"))), "saved, then removed");
		on("Waypoints", "Beams");
		tp("10.5 -60 -20.5 20 0");
		photo("m18-waypoint-beam");
		set(false, "Waypoints");
		reset("Waypoints");
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("rift toggle clock"));
		ctx.waitTicks(3);
		check("Toggle command", module("Clock").enabled, "/rift toggle clock");
		set(false, "Clock");
	}

	private void menu() {
		ctx.runOnClient(mc -> {
			for (String n : new String[] {"ESP", "Fullbright", "BlockFinder", "FPS", "Coordinates", "Compass", "BetterChat", "ToolSaver"}) module(n).enabled = true;
		});
		ctx.setScreen(ClickGui::new);
		ctx.waitTicks(8);
		ctx.takeScreenshot("m19-menu");
		// BlockFinder is second in World: open it, then type into its list.
		int x = (116 + 122 + 40) * 2, y = 54 + 13;
		ctx.getInput().setCursorPos(x, (y + 12 + 6) * 2);
		ctx.waitTick();
		ctx.getInput().pressMouse(1);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(x, (y + 24 + 6) * 2);
		ctx.waitTick();
		ctx.getInput().pressMouse(1);
		ctx.getInput().pressMouse(0);
		ctx.waitTicks(2);
		for (int i = 0; i < 60; i++) ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		ctx.getInput().typeChars("beehive, bee nest");
		ctx.waitTicks(2);
		Setting.Names blocks = setting("BlockFinder", "Blocks");
		check("Menu types into a list", blocks.ids().size() == 2 && blocks.unknown().isEmpty(), blocks.text());
		ctx.runOnClient(mc -> { while (!Modules.INTERFACE.theme.is("Violet")) Modules.INTERFACE.theme.step(1); });
		ctx.waitTicks(3);
		ctx.takeScreenshot("m20-menu-violet");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		// Seven settings, a key and a key mode come before the reset button.
		ctx.getInput().setCursorPos(x, (y + 12 * 11 + 6) * 2);
		ctx.waitTick();
		ctx.getInput().pressMouse(0);
		ctx.waitTicks(2);
		check("Menu resets a module", blocks.text().startsWith("diamond_ore") && module("BlockFinder").enabled, blocks.text());
		ctx.runOnClient(mc -> { while (!Modules.INTERFACE.theme.is("Custom")) Modules.INTERFACE.theme.step(1); Modules.INTERFACE.behind.step(1); });
		ctx.waitTicks(3);
		ctx.takeScreenshot("m21-menu-custom-blur");
		ctx.runOnClient(mc -> {
			Modules.INTERFACE.settings().forEach(Setting::reset);
			while (!Modules.INTERFACE.size.is("Large")) Modules.INTERFACE.size.step(1);
		});
		ctx.setScreen(ClickGui::new);
		ctx.waitTicks(8);
		ctx.takeScreenshot("m22-menu-large");
		ctx.runOnClient(mc -> Modules.INTERFACE.settings().forEach(Setting::reset));
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	/** All at once, through the Nether and back. A module that fails switches itself off, so all must still be on. */
	private void everything() {
		List<String> all = Modules.ALL.stream().filter(m -> !m.alwaysOn && !m.name.matches("CleanScreenshot|Freecam|FreeLook")).map(m -> m.name).toList();
		on("Ambience", "Water", "Grass", "Leaves");
		set(true, all.toArray(String[]::new));
		ctx.waitTicks(40);
		photo("m23-everything");
		server.runCommand("execute in minecraft:the_nether run tp @p 0 100 0");
		ctx.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.NETHER && mc.screen == null, 400);
		ctx.waitTicks(20);
		server.runCommand("execute in minecraft:overworld run tp @p 0 -60 0");
		ctx.waitFor(mc -> mc.level != null && mc.level.dimension() == Level.OVERWORLD && mc.screen == null, 400);
		ctx.waitTicks(20);
		List<String> off = all.stream().filter(n -> !module(n).isActive()).toList();
		check("All together, through a change of world", off.isEmpty(), all.size() + " on" + (off.isEmpty() ? "" : ", stopped: " + off));
		reset("Ambience");
	}

	/** Port 1 on this computer refuses at once, so this really tries to join and really fails. */
	private void reconnect() {
		ctx.runOnClient(mc -> {
			module("Reconnect").enabled = true;
			Tweaks.Reconnect.remember(new ServerData("Test", "127.0.0.1:1", ServerData.Type.OTHER));
		});
		ctx.setScreen(() -> new DisconnectedScreen(new TitleScreen(), Component.literal("Connection lost"), Component.literal("Made up for the test")));
		ctx.waitTicks(3);
		ctx.takeScreenshot("m24-reconnect");
		boolean there = ctx.computeOnClient(mc -> button(mc.screen) != null);
		var first = ctx.computeOnClient(mc -> mc.screen);
		ctx.clickScreenButton("Reconnect");
		ctx.waitFor(mc -> mc.screen instanceof DisconnectedScreen && mc.screen != first, 400);
		check("Reconnect", there && ctx.computeOnClient(mc -> button(mc.screen) != null), "tried again, and offered it again when that failed");
		ctx.runOnClient(mc -> module("Reconnect").enabled = false);
		ctx.setScreen(() -> new DisconnectedScreen(new TitleScreen(), Component.literal("Connection lost"), Component.literal("Made up for the test")));
		ctx.waitTicks(2);
		check("Reconnect off", ctx.computeOnClient(mc -> button(mc.screen) == null), "no button");
		ctx.setScreen(TitleScreen::new);
		ctx.runOnClient(mc -> module("Reconnect").enabled = true);
	}

	private static AbstractWidget button(net.minecraft.client.gui.screens.Screen s) {
		return net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(s).stream().filter(b -> b.getMessage().getString().equals("Reconnect")).findFirst().orElse(null);
	}
}
