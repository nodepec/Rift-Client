# Rift

A Fabric client for Minecraft 1.21.11 with visual and quality-of-life features. It has no combat or movement features, and nothing that gets around an anti-cheat, a ban or a server's rules. [FEATURES.md](FEATURES.md) lists every module.

## Install

1. Install Fabric Loader 0.20.1 or newer for 1.21.11.
2. Put `rift-3.1.0.jar` and Fabric API for 1.21.11 in your `mods` folder.
3. If you used DetectLab, Rift's old name, delete its jar. The game will not start with both.

Rift copies your DetectLab settings, keys and waypoints the first time it runs. It leaves the old `detectlab.json` as it was.

## Use

**Right Shift** opens the menu. You can change that key in Controls, or type `/rift`.

| In the menu | What it does |
|---|---|
| Left click | Switches a module on or off |
| Right click | Opens a module's settings. On a setting, resets it |
| Middle click | Stars a module, so it comes first |
| Mouse wheel | Scrolls a long window |
| Drag a header | Moves a window. Right click a header to fold it |
| Type | Searches names, descriptions and settings |

- **Keys:** open a module's settings and click **Key**. **Key mode** chooses between a press that switches it and a key you hold. A `!` means something else uses that key too.
- **Lists:** click a list such as ESP's **Mobs**, type names with commas between, then press Enter.
- **HUD:** Client > Interface > **Edit HUD** lets you drag each part. Themes, including a high-contrast one, are in the same place.
- **Profiles:** Client > Profiles saves, loads and shares all settings. Shared settings never include your waypoints.

| Command | What it does |
|---|---|
| `/wp add <name>` | Saves where you stand |
| `/wp addat <x> <y> <z> <name>` | Saves another place |
| `/wp remove <name>`, `/wp list` | Removes or lists waypoints |
| `/rift profile save`, `load` or `delete`, then a name | Manages profiles |
| `/rift profile list`, `/rift profile undo` | Lists profiles, or undoes the last load |

These commands are handled on your computer and are not sent to the server.

## ESP

ESP marks players, mobs, dropped items and storage. Its settings are in five groups. Click a group to open it.

| Group | What it sets |
|---|---|
| Entities | Players, hostile, neutral and other mobs, and items, each with its own colour |
| Storage | Chests, ender chests, shulker boxes, machines and spawners. All start off |
| Mob filter | Marks only the mobs you type, or all except them |
| Look | Outline, box, corners or flat, coloured by kind, distance, health or team. Also range, and whether marks show through walls |
| Labels | Name, distance and mob health, with their size and range |

ESP never shows other players' health or anything invisible to you.

## Server rules

Every module works everywhere. Many servers ban ESP, XRay, Freecam, AutoTool, AutoRespawn or InventorySort, and can ban you for using them. Rift does not hide itself or get around a server's checks. Read the rules before you join.

## Build and test

Gradle needs Java 25 to run. The mod itself targets Java 21.

- `gradlew build` makes the jar in `build/libs`.
- `gradlew runClientGameTest` opens the game, checks the modules in a temporary world and takes screenshots.
- `gradlew runModsGameTest -PwithMods=C:/some/folder` does the same with the mods in that folder.

If the test stops with "Network synchronizer in invalid state", run it again. That is a timing gap in Fabric's test tool.

Two mods clash with that tool. Xaero's World Map can freeze it as the world closes, and Litematica can crash it when other mods are there too.

The menu's look is modelled on [Lambda](https://github.com/lambda-client/lambda). The code is original.
