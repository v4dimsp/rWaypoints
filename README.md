# rWaypoints

Waypoints for OneClient (Ornithe / Fabric, Minecraft 1.8.9), with support for servers that use
Lunar Client's Apollo.

> This mod was made with AI (Claude, by Anthropic).

## Features

- Lunar-style waypoints (name, distance, beam), drawn only when you look towards them.
- 16 icons, custom colours, last death waypoint, waypoint manager (`K`), quick create (`N`).
- Apollo: server waypoints (editable locally), team arrow, claim borders, beams.
  Apollo nametags are ignored by default (Server → Apollo nametags).
- Real player names on servers that rename players for Apollo clients (Server → Real player names).
- Customisable team arrow: size, height, shape, colour (team / custom / per class), name, distance,
  and which HCF classes (Diamond, Bard, Archer, Rogue, Miner) are shown.
- Every option and keybind lives in the OneConfig menu (Right Shift).

## Project layout

```
src/main/java/dev/ruski/claudeworks/rWaypoints
  RWaypoints          entrypoint: wires the tick / disconnect events
  config/             OneConfig options, keybinds and the "New waypoint" page
  waypoint/           waypoint model, storage (waypoints.json) and the visible-waypoint list
  render/             world pass (beams, borders), HUD labels, team markers, icons
  gui/                waypoint list / editor screen
  apollo/             Lunar Apollo API: connection, waypoints, team / borders / beams, nametags
  nametag/            real player names on servers that rename players
  util/               files, ids and text helpers
  mixin/              hooks into Minecraft; they only call into the packages above
src/main/resources    fabric.mod.json, mixins, textures
libs/oneconfig        OneConfig / PolyCompose / Kotlin jars, compile only (OneClient provides them)
mappings              Feather names keyed onto Calamus gen2 intermediary (made by compose_mappings.py)
```

## Building

Java 17 or newer:

```
./gradlew build
```

Install `build/libs/rWaypoints-<version>+1.8.9.jar` in OneClient (Mods → Add from file).

## Credits

[AxolotlClient-waypoints](https://github.com/AxolotlClient/AxolotlClient-waypoints) by moehreag & contributors was
used as the base for this mod. rWaypoints is a separate project and is not affiliated with it.

## License

LGPL-3.0-or-later (see `LICENSE`).
