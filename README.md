# Rift

A Fabric client for Minecraft 1.21.11 with visual and quality-of-life features. It has no combat or movement features, and nothing that gets around an anti-cheat, a ban or a server's rules. [FEATURES.md](FEATURES.md) lists every module.

## Install

1. Install Fabric Loader 0.20.1 or newer for 1.21.11.
2. Put `rift-3.0.0.jar` and Fabric API for 1.21.11 in your `mods` folder.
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
- **HUD:** Client > Interface > **Edit HUD** lets you drag each part. Themes, including a high-contrast one, are in the same place.
- **Profiles:** Client > Profiles saves, loads and shares all settings. Shared settings never include your waypoints or server list, and loading someone else's cannot unlock a server.

| Command | What it does |
|---|---|
| `/wp add <name>` | Saves where you stand |
| `/wp addat <x> <y> <z> <name>` | Saves another place |
| `/wp remove <name>`, `/wp list` | Removes or lists waypoints |
| `/rift profile save`, `load` or `delete`, then a name | Manages profiles |
| `/rift profile list`, `/rift profile undo` | Lists profiles, or undoes the last load |

These commands are handled on your computer and are not sent to the server.

## Locked modules

ESP, Freecam, XRay, AutoRespawn, AutoTool and InventorySort are banned on many servers. They run only:

- in single-player,
- on a server on this computer (`localhost`), or
- on a server listed in `config/rift.json`:

```json
"allowedServers": ["test.example.com"]
```

The list is read again each time you join. Add only servers you run, or whose rules allow these modules. Rules differ, so check them for the other modules too.

## Build and test

Gradle needs Java 25 to run. The mod itself targets Java 21.

- `gradlew build` makes the jar in `build/libs`.
- `gradlew runClientGameTest` opens the game, checks the modules in a temporary world and takes screenshots.

If the test stops with "Network synchronizer in invalid state", run it again. That is a timing gap in Fabric's test tool.

The menu's look is modelled on [Lambda](https://github.com/lambda-client/lambda). The code is original.
