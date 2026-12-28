# Features

Rift has 71 modules in six windows. Every module works everywhere. Many servers ban some of them. See the [README](README.md#server-rules).

## Render

| Module | What it does |
|---|---|
| BlockOutline | Colours the outline of the block you look at. Sets its width, with an optional fill |
| CameraDistance | Moves the third-person camera. Walls still stop it |
| Crosshair | Draws a crosshair of your own: shape, colour, length, gap and outline |
| ESP | Marks players, mobs, items and storage. See the [README](README.md#esp) |
| Freecam | Moves the camera while your body stands still. The wheel changes its speed. Stops when you are hurt, die, teleport or change dimension |
| FreeLook | Looks around you while you hold its key, without turning you |
| Fullbright | Lights dark places, at the strength you choose |
| HandView | Moves and resizes your hands |
| ItemPhysics | Dropped items tumble as they fall and lie on the ground |
| NoFireOverlay | Hides the flames on screen |
| NoHurtCam | Stops the camera shaking when hurt |
| NoRender | Hides what you choose: overlays, titles, boss bars, the scoreboard, pop-ups, particles, enchantment shimmer, fog, nausea, blindness and more |
| XRay | Draws only the ores you choose, with lava, water and any other blocks you list. Works with Sodium |
| Zoom | Zooms smoothly while you hold its key. The wheel adjusts it |

## World

| Module | What it does |
|---|---|
| Ambience | Recolours the sky, clouds, fog and sunrise, and water, grass and leaves |
| BlockFinder | Marks the blocks you name, through walls, within the range you set |
| Breadcrumbs | Draws a line where you have been |
| BreakProgress | Shows how far through a block you are and how long is left |
| BuildGuide | Shows where blocks go for circles, cylinders, spheres and squares. It places nothing |
| LightLevels | Marks floors where monsters can spawn, now or only at night |
| Measure | Measures between two blocks: size, number of blocks and distance |
| NoWeather | Hides rain and snow |
| TimeChanger | Shows a fixed time of day on your screen |
| WeatherChanger | Shows clear sky, rain, thunder clouds or snow on your screen |

## HUD

Every part can be moved and resized.

- **Lines of text:** FPS, Performance, Ping, TPS, Clock, GameTime, Coordinates, Direction, Biome, Light, Speed, LookingAt, Rotation, Dimension, Server, Session, Flight, Effects, CustomText, Watermark, ModuleList.
- **Drawn parts:** Armor, ItemCounter, Compass, Inventory, Keystrokes, PlayerModel.

## Utility

| Module | What it does |
|---|---|
| AutoRespawn | Presses Respawn for you, except in hardcore |
| AutoTool | Picks the best hotbar tool as you mine, then switches back |
| BetterTab | Shows ping as numbers, marks your own name and lists more players |
| BetterTooltips | Shows durability, food values, fuel, repair cost, map pictures and what is inside shulker boxes |
| CleanScreenshot | Takes a screenshot without the HUD or hand |
| DeathPoint | Tells you where you died and saves a waypoint |
| DurabilityWarning | Warns when gear is about to break |
| InventorySort | Sorts a chest or your inventory when you press its key. Leaves named chests alone unless you allow them, as servers use those as menus |
| ItemHighlight | Marks chosen items in chests and your inventory, or darkens the rest |
| Reconnect | Adds a button to join the same server again after you are disconnected |
| SoundFilter | Mutes the sounds you choose, such as rain, pistons or villagers |
| ToolSaver | Stops you mining with a tool that is about to break |
| Waypoints | Shows saved places on the HUD and in the world. Save and remove them in the menu, with a key or with `/wp` |

## Chat

| Module | What it does |
|---|---|
| BetterChat | Keeps up to 5000 lines, highlights your name and chosen words, and hides chosen phrases |
| ChatStacking | Joins repeated chat messages into one line with a count |
| ChatTimestamps | Adds the time to chat messages, in 24 or 12-hour style |
| JoinNotifier | Says when players join or leave |
| NameProtect | Shows another name, and a plain skin if you like, in place of yours on your screen |

## Client

Interface sets the look of the menu and HUD. Profiles saves and shares sets of settings.

The bar at the top of the menu holds the same things and more, such as hiding modules you never use. The HUD editor shows a picture of every HUD part before you add it. See the [README](README.md#use).

## The 200-feature list

In Rift: 81-85, 88, 89, 97, 98, 101-105, 107, 109-115, 118-120, 128, 131, 139, 178, 181-184, 187, 188, 192 and 194. Some cover only part of the idea:

- 88 and 89 never show players' health.
- 97 and 98 are BlockFinder, given `nether_portal` or `barrier`.
- 109 and 112 are switches in NoRender, and start off.
- 118 hides effects but not entities.
- 182 has keys but no macros.
- 188 covers joins and durability.

Already in Minecraft: 43 (toggle sprint), 116 (view bobbing), 117 (FOV effects) and 157 (blocks that vanish when the server disagrees, which the game has corrected itself since 1.19).

Not in Rift:

| Numbers | Why |
|---|---|
| 1-40, 185, 186 | Combat |
| 41, 42, 44-80, 135 | Movement |
| 86, 87, 90-96, 99, 100, 108 | Tracks players, finds bases, helps aim, or shows more than ESP does |
| 106 | Lets the third-person camera pass through walls. Freecam already looks from anywhere |
| 121-127, 129, 130, 140 | Uses, moves or drops items for you |
| 132-134, 136-138, 142-146, 156, 158 | Tries to go past the game's limits, or ignores what the server says |
| 141, 147-155, 159-177 | Builds, mines, farms or trades for you |
| 179, 180, 189, 190 | Plays or reconnects while you are away |
| 191 | Would send your chat to an outside service |
| 193 | Spam |
| 195 | A developer tool, not a play feature |
| 196-200 | Manipulates packets, timing or anti-cheat |
