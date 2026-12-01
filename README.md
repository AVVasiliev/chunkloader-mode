# DreamWorld chunk loaders

Forge 1.7.10 mod that adds owner-bound chunk loaders for the DreamWorld GTNH 2.9.2 server.
It is the only player-facing chunk-loading mechanism in the modpack policy: GregTech machines,
the BuildCraft quarry and dragon arenas keep their own loaders.

The authoritative specification is in [docs/CHUNKLOADER_MOD.md](docs/CHUNKLOADER_MOD.md).

## Features

* Block `dreamworld:chunk_loader` with 1x1, 3x3, 5x5 and 7x7 variants (no recipes).
* Players can place, break and hand the block over freely; the placer becomes the owner and the
  unique `serial` survives the round trip.
* Per-loader GUI with owner, serial, area and active/inactive status; the owner (or an operator)
  can toggle the loader.
* Forge mod tickets only, restored through `ForgeChunkManager.LoadingCallback`.
* Persistent registry in `WorldSavedData` plus an atomic `dreamworld/loaders.json` export for the
  server panel (at most once every 10 seconds).
* Admin commands under `/loaders`.

## Commands

| Command | Permission | Description |
| --- | --- | --- |
| `/loaders` | player | list your own loaders |
| `/loaders list [player]` | OP | list one player's loaders or all loaders |
| `/loaders info` | OP | show the loader you are looking at |
| `/loaders give <player> <1x1\|3x3\|5x5\|7x7> [count]` | OP | give loaders |
| `/loaders disable <player\|serial>` / `/loaders enable <player\|serial>` | OP | force off/on |
| `/loaders remove <serial>` | OP | permanently deactivate a loader |
| `/loaders transfer <serial> <player>` | OP | change the owner without moving the block |
| `/loaders tp <serial>` | OP | teleport to a loader |

## Configuration

`config/dreamworld.cfg`:

| Key | Default | Meaning |
| --- | --- | --- |
| `offlineHours` | `72` | keep running this long after the owner goes offline; `0` = online only, `-1` = forever |
| `inactiveDays` | `30` | deactivate a player's loaders after this many days without a login; `0` = disabled |
| `maxChunksPerPlayer` | `0` | safety ceiling per player; `0` = unlimited |
| `maxChunksTotal` | `0` | safety ceiling for the whole server; `0` = unlimited |
| `dimensionBlacklist` | empty | dimensions where loaders do not work |
| `chunkloaders.variants.chunks1x1` ... `chunks7x7` | `1`, `9`, `25`, `49` | forced chunks per variant (rounded to an odd square) |

Forge limits every mod to 25 forced chunks per ticket by default, so the 7x7 variant needs an
override in `config/forgeChunkLoading.cfg`:

```
dreamworld {
    maximumTicketCount=10000
    maximumChunksPerTicket=49
}
```

The mod logs a warning at server start when the configured variant exceeds that default.

## Building

The project uses the GTNH ExampleMod build script.

```powershell
$env:GRADLE_USER_HOME='G:\gradle-home'
$env:JAVA_HOME='C:\Program Files\Java\jdk-25'
.\gradlew build
```

The resulting jar is in `build/libs/`.
