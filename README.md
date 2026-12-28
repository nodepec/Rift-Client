# Rift

A Fabric client for Minecraft 1.21.11 with visual and quality-of-life features. It has no combat or movement features, and nothing that gets around an anti-cheat, a ban or a server's rules. [FEATURES.md](FEATURES.md) lists every module.

## Install

1. Install Fabric Loader 0.20.1 or newer for 1.21.11.
2. Put `rift-3.3.0.jar` and Fabric API for 1.21.11 in your `mods` folder.
3. Updating? Delete the older Rift jar. Your settings, keys and waypoints stay. Windows you moved before 3.3 go back to their row once, as they are narrower now.
4. If you used DetectLab, Rift's old name, delete its jar. The game will not start with both.

Rift copies your DetectLab settings, keys and waypoints the first time it runs. It leaves the old `detectlab.json` as it was.

## Use

**Right Shift** opens the menu. You can change that key in Controls, or type `/rift`.

| In the menu | What it does |
|---|---|
| Left click | Switches a module on or off |
| Right click | Opens a module's settings beside it. On a setting, resets it |
| Middle click | Stars a module, so it comes first |
| Mouse wheel | Scrolls a long list |
| Drag a title | Moves a window, which lines up with others. Right click a title to fold it |
| Type | Searches modules and settings. Enter opens the one you pick, Shift + Enter switches it |
| Escape | Closes a list or dialog if one is open, or else the menu |

The bar at the top:

| Name | What is in it |
|---|---|
| **Rift** | Save, load and share your settings, the look of the menu, and **Reset Windows** |
| **Modules** | Chooses which modules and windows the menu lists. A module you hide keeps working |
| **Minecraft** | Opens the game's folders, and switches two options that otherwise need F3 |
| **Help** | The controls, the feature list and the project page |
| **HUD Editor** | See below |

- **Keys:** right click a module, open its **Module** page and click **Keybind**. **Only while held** makes it a key you hold. A `!` means something else uses that key too. **Reset** on the same page puts the module back to how it came.
- **Lists:** click a setting such as BlockFinder's **Blocks** to pick from pictures. You can also type names with commas between, then press Enter.
- **Looks:** Rift > **GUI Settings** has seven ready themes. For your own, set **Theme** to Custom and pick a **Custom colour**. The menu's size and background, and the pop-ups shown when a key switches a module, are there too.
- **Profiles:** Rift > **Profiles** saves, loads and shares all settings. Shared settings never include your waypoints.

### HUD editor

Cards at the right show what each part of the HUD looks like. Click a card to add or remove that part, or drag it to where you want it. Parts with nothing to show, such as Armor when you wear none, show an example while you are in the editor.

- **Move:** drag a part. It lines up with the edges and the middle.
- **Resize:** scroll over it.
- **Settings and remove:** point at a part and click the gear or the red minus beside its name.
- **Put back:** right click a part, or press R for all of them.

| Command | What it does |
|---|---|
| `/wp add <name>` | Saves where you stand |
| `/wp addat <x> <y> <z> <name>` | Saves another place |
| `/wp remove <name>`, `/wp list` | Removes or lists waypoints |
| `/rift toggle <module>` | Switches a module on or off |
| `/rift profile save`, `load` or `delete`, then a name | Manages profiles |
| `/rift profile list`, `/rift profile undo` | Lists profiles, or undoes the last load |

These commands are handled on your computer and are not sent to the server.

## ESP

ESP marks players, mobs, dropped items and storage. Its settings are in five groups. Click a group to open it.

| Group | What it sets |
|---|---|
| Entities | Players, hostile, neutral and other mobs, and items, each with its own colour |
| Storage | Chests, ender chests, shulker boxes, machines and spawners. All start off |
| Mob filter | Marks only the mobs you pick, or all except them |
| Look | Outline, box, corners or flat, coloured by kind, distance, health or team. Also range, and whether marks show through walls |
| Labels | Name, distance and mob health, with their size and range |

ESP never shows other players' health or anything invisible to you.

## Worth knowing

- **Weather, time and sky** change on your screen only. The game's own rules still follow the real weather.
- **BlockFinder** marks any block by its game name, such as `spawner`, `nether_portal` or `barrier`. It sees only the chunks your game has loaded.
- **Measure** marks the block you look at when you press N: first one corner, then the other.
- **NameProtect** changes your name as text is drawn. Others still see your real name.
- **Reconnect** adds a button to the disconnected screen. It never rejoins by itself.
- **CustomText** can hold `{name}`, `{fps}`, `{ping}`, `{tps}`, `{x}`, `{y}`, `{z}`, `{biome}`, `{day}`, `{time}` and `{held}`. Use `|` for a new line.

## Server rules

Every module works everywhere. Many servers ban some of them and can ban you for using them. ESP, XRay, BlockFinder, Freecam, FreeLook, AutoTool, AutoRespawn and InventorySort are the likeliest. So are the Blindness and fog switches in NoRender, which start off. Rift does not hide itself or get around a server's checks. Read the rules before you join.

## Build and test

Gradle needs Java 25 to run. The mod itself targets Java 21.

- `gradlew build` makes the jar in `build/libs`.
- `gradlew runClientGameTest` opens the game, checks the modules in a temporary world and takes screenshots.
- `gradlew runModsGameTest -PwithMods=C:/some/folder` does the same with the mods in that folder.
- The test has three parts: modules, newer modules, and the menu with the HUD editor. `-PwithMods=plain#1,plain#2` with `runModsGameTest runModsGameTest2` runs two of them side by side, which is quicker.

If the test stops with "Network synchronizer in invalid state", or hangs on the title screen before the first check, run it again. That is a timing gap in Fabric's test tool.

Two mods clash with that tool. Xaero's World Map can freeze it as the world closes, and Litematica can crash it when other mods are there too.

The menu is modelled on [Lambda](https://github.com/lambda-client/lambda)'s, and the HUD cards on Dawn Client's. The code is original.
