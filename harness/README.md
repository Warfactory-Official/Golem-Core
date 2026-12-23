# Golem harness — in-game test harness for Golem Core mods

The harness starts real development clients of a Golem Core mod and drives them like a player would: it
presses keys, clicks slots, places blocks, runs commands, reads blocks and block entities, and takes
screenshots. Tests are single-file Java **scenarios**. Each run writes a report with a result per node and
every screenshot.

It works with any mod built on Golem Core. Nothing in this folder knows about a specific mod: each mod
supplies one `harness.json` plus its own scenarios.

- **Two clients** run at the same time by default, each with a 2 GB heap. `up --all` runs every declared
  node at once (all six for HBM, about 12 GB of working set) — see "Running all nodes at once".
- Client windows go **straight to the taskbar, never take focus, and ignore your keyboard and mouse**, so you can keep
  working. Restoring one only lets you look; `up --interactive` starts a client you can also control.
- Clients start from `java` directly (a launch captured once from Gradle). No Gradle daemon stays alive.
- All six nodes are supported: 26.1 NeoForge/Fabric, 1.21.1 NeoForge/Fabric, 1.20.1 Forge/Fabric.
- Dev builds only. The uploaded Golem Core jars (`releaseJar`, `gradle/release-jar.gradle.kts`) leave the listener,
  its mixins and its registrations out; `HarnessQueryRegistry` stays, so a mod's query registrations still compile and run.
  Each GitHub release also carries the unstripped jars (`<name>-dev.jar`) and the CLI (`golem-harness.jar`) for mods
  built from released jars (see "Mods without a Golem Core checkout").

## What is where

| Location | What | Owner |
|---|---|---|
| `Golem-Core/harness/` (this folder) | The CLI (`cli`), the scenario API (`api`), wrappers, default client options | Golem Core |
| `Golem-Core/src/main/java/dev/golem/core/harness/` | The in-game listener: commands, input, queries, screenshots, worlds, log buffer; `HarnessSetup` (NeoForge/Forge) and `HarnessFabricClient` start it | Golem Core |
| `Golem-Core/src/main/java/dev/golem/core/harness/mixin/` + `golemcore.harness.mixins.json` | `MixinHarnessWindow`, `MixinHarnessMouseGrab` and the accessor mixins, in their own config | Golem Core |
| `Golem-Core/gradle/release-jar.gradle.kts` | `releaseJar`: the uploaded jar, with everything above except `HarnessQueryRegistry` and `HarnessHooks` removed | Golem Core |
| `Golem-Core/gradle/mod/harness-spec.gradle.kts` | Captures a node's real `runClient` launch as a JSON spec | Golem Core |
| `<mod>/harness.json` | The mod's configuration: nodes, ports, paths | the mod |
| `<mod>/harness/scenarios/*.java` | The mod's scenarios | the mod |
| `<mod>/harness/lib/*.java` | Helper classes that any scenario of the mod may use by name | the mod |
| `<mod>/harness/fixtures/*.nbt` | Structure templates, published into the world as `harness:<name>` | the mod |
| `<mod>/harness/out/` | Screenshots, client logs, Gradle logs, reports (git-ignored) | the mod |
| `<mod>/.harness/state.json` | Which clients are running (git-ignored) | the mod |

The listener is only active on a **development client** started with `-Dgolem.harness.port=<port>`. Release
jars do not contain it (see `releaseJar` above).

## First-time setup (new developers)

1. **Check out the repositories side by side.** The mod's composite build expects Golem Core next to it:

   ```
   <workspace>/
     Golem-Core/       https://github.com/Bruv-Network/Golem-Core
     <mod>/            e.g. NTM-Continuum (HBM)
   ```

2. **Install the tools.**
   - A JDK 21 or newer on the `PATH` or in `JAVA_HOME`. The first build also lets Gradle provision the JDKs
     each node needs (26.1 → 25, 1.21.1 → 21, 1.20.1 → 17).
   - On Windows, **Git Bash**. Use the POSIX wrapper `./harness`; the `.cmd` wrapper mangles JSON arguments.
   - About 5 GB of free RAM for two clients.

3. **Build the mod once** so every node has its dependencies (this takes a while the first time):

   ```bash
   cd <workspace>/<mod>
   ./gradlew chiseledBuild
   ```

4. **Check the configuration** from the mod folder:

   ```bash
   cd <workspace>/<mod>
   ../Golem-Core/harness/harness config        # builds the harness jar on first use, prints harness.json
   ```

5. **Start two clients and run a scenario:**

   ```bash
   ../Golem-Core/harness/harness up --nodes 26.1-neoforge,26.1-fabric
   ../Golem-Core/harness/harness run BarrelVsChest.java      # bare name = the mod's scenarios folder
   ../Golem-Core/harness/harness down
   ```

   The first `up` of a node builds it, captures its launch, creates a superflat creative world named
   `harness`, snapshots it, and joins it. That takes a few minutes. Later starts take about a minute.
   The report is in `<mod>/harness/out/runs/<stamp>-BarrelVsChest/report.md`.

Tip: add an alias, e.g. `alias harness=../Golem-Core/harness/harness`, or put the folder on your `PATH`.
The CLI finds `harness.json` by walking up from the working directory, so run it anywhere inside the mod.

## Adding the harness to a mod

1. In each loader buildscript (`build.neoforge.gradle.kts`, `build.fabric.gradle.kts`, `build.forge.gradle.kts`):

   ```kotlin
   apply(from = rootProject.file("../Golem-Core/gradle/mod/harness-spec.gradle.kts"))
   ```

   It needs the `java_version` extra property that the Stonecutter nodes already set.

2. Put a `harness.json` at the mod root. All paths are relative to that file:

   ```json
   {
     "name": "mymod",
     "mod": ".",
     "golemCore": "../Golem-Core",
     "scenarios": "harness/scenarios",
     "lib": "harness/lib",
     "fixtures": "harness/fixtures",
     "out": "harness/out",
     "world": "harness",
     "defaultNodes": ["1.21.1-neoforge", "1.21.1-fabric"],
     "maxClients": 2,
     "allNodesMaxClients": 6,
     "retentionHours": 10,
     "nodes": [
       {"name": "26.1-neoforge", "minecraft": "26.1", "loader": "neoforge", "port": 47601, "packFormat": 84, "java": 25}
     ]
   }
   ```

   Give every node a distinct `port`; when it is taken (another worktree is running that node) the client gets the
   next free one, 100 higher, so worktrees need no edited configuration. `maxClients` caps an ordinary `up` (keep it 2); `allNodesMaxClients`
   (default: the number of nodes) caps `up --all`. `optionsTemplate` (optional) replaces the bundled `options.txt`.
   `retentionHours` (default 10, `0` keeps everything) is how long run folders, ad-hoc screenshots and logs
   under `out` are kept (see Disk use). `"failedCommands": "warn"` only reports failed slash commands instead of
   failing the scenario; `lib` defaults to `harness/lib`.

3. Ignore `harness/out/` and `.harness/` in the mod's `.gitignore`.

4. Optional: register mod-specific queries on the client, callable as `query --node N <kind> key=value` or
   `c.query("<kind>", params)` from a scenario:

   ```java
   dev.golem.core.harness.HarnessQueryRegistry.register("mymod_machine", (mc, params) -> { ... return json; });
   ```

   A query runs on the client thread. If it needs server data, read only chunks that are already fully loaded
   and answer `pending` otherwise — a query that waits on chunk generation can freeze the client.

## Mods without a Golem Core checkout

An addon built from released jars (the wiki's template generator takes Golem Core and NTM - Continuum from their GitHub
releases) has no checkout to build the listener from. It gets it from the same Golem Core release; the template sets
this up:

- `harness.json` has `"golemCore": null`, so the CLI builds and watches only the mod.
- Each loader buildscript reads Golem Core from an Ivy repository over
  `https://github.com/Warfactory-Official/Golem-Core/releases/download` (pattern
  `v[revision]/[module]-[revision]+[classifier].[ext]`, coordinates `github.golem-core:golemcore-<loader>:<version>`
  with classifier `<mc>`; a second pattern reads the `<module>-<mc>-<version>+<mc>.jar` names of releases up to 1.0.1) and applies `gradle/mod/harness-spec.gradle.kts` (copied into the project). Only when
  `-Pharness.spec` is set, the run classpath takes classifier `<mc>-dev` instead, the release's `<name>-dev.jar`. Every
  node is configured in that run, so the release must carry all six dev jars.
- `harness/harness` (and `harness.cmd`) download `golem-harness.jar` from the release named by `deps.golemcore` in
  `gradle.properties` into `.harness/` and run it.

## Multiplayer (dedicated server)

A client can join a dedicated server on localhost instead of a singleplayer world, so interaction, menus and
block-entity sync are tested over the real network.

1. In the node's `runs/server` folder (the mod's EULA is already accepted there) write a `server.properties` with
   `online-mode=false`, a free `server-port`, `enable-rcon=true`, `rcon.port`, `rcon.password=rc` and
   `pause-when-empty-seconds=-1` (an empty paused server ignores rcon).
2. Start the server from the mod folder: `./gradlew.bat :<node>:runServer`. Stop it by sending `stop` over rcon, and check
   that its java process is gone (stopping Gradle does not stop the forked server).
3. Join it: `harness up --nodes <node> --server 127.0.0.1:<server-port> --username RcServer`. Op the player after its
   first join (`op RcServer` over rcon); opping a never-seen name resolves a different offline profile.
4. In a scenario, `c.joinServer("127.0.0.1", port, timeoutMs)` rejoins after `c.leaveWorld(...)`, and
   `new Rcon("127.0.0.1", rconPort, "rc").command("data get block x y z")` reads what the server holds. The `block` and
   `block_entity` queries only see the client's copy on a dedicated server, which is what a sync test wants.

`RcServerMenus` and `RcServerSync` in HBM's scenarios are working examples; they read the ports from the node's
`server.properties`.

## Commands

```bash
harness up [--nodes a,b | --all] [--with shaders,sable] [--without gemrender] [--rebuild | --no-build] [--no-sodium] [--show | --interactive] [--heap 2G] [--world harness] [--world-type seeded] [--username Name] [--server host:port] [--size 1920x1080]
harness down [--nodes a,b] [--force]     # your own clients; another owner's only with --force
harness restart [--nodes a,b | --all]    # down + up, same options as up
harness status                           # live clients: owner, launch options, in world, screen, fps, heap
harness logs --node N                    # tail of the client log
harness run <Scenario> [--nodes a,b] [--label name] [--echo] [--fresh | --no-reset] [--against <run>]
harness matrix <Scenario...> | --tag <tag> | --all-scenarios [--nodes all] [up options]
harness list [--tag <tag>] [name with *] # scenarios and what they need
harness diff <run> <run> [--tolerance 2] [--max-pixels 0]
harness world snapshot|reset|create --node N [--world name] [--world-type seeded]
harness clean [--older-than <hours>]     # delete old runs/screenshots/logs now (0 = everything)
harness config                           # print the resolved harness.json
harness help                             # everything
```

| `up` option | Effect |
|---|---|
| `--nodes a,b` | Any two nodes declared in `harness.json` (default: `defaultNodes`); a Minecraft version or loader stands for all its nodes |
| `--all` | Every declared node at once, capped by `allNodesMaxClients` (opt-in; see below) |
| `--with a,b` / `--without c` | Add or leave out optional mods: `--with sable` is `-Psable.run=true`. A name no build script reads is refused. `--prop name=value` passes any other property |
| (default) | Run Gradle only for nodes whose build inputs or launch options changed since their last captured launch |
| `--rebuild` | Always run Gradle, even when no input looks newer than the captured launch |
| `--no-build` | Never run Gradle; reuse the captured launch even if sources changed (refused when it was captured with other launch options) |
| `--no-sodium` | Leave out Sodium/Embeddium (and Indium) |
| `--show` | Keep the windows visible (still unfocused and deaf to your input) |
| `--interactive` | Visible, and controlled by your own keyboard and mouse as well |
| `--heap 1500M` | Change the heap per client |
| `--size 1920x1080` | Window size (default 1280x720). Windows shrinks a window larger than the screen to fit it, *after* boot, so `status` may still show the requested size; `up` warns when the size exceeds the screen. Read the real size from the framebuffer (`Minecraft.getWindow().getWidth()`) when it matters |
| `--world-type seeded` | Use the seeded normal world (see Worlds) |
| `--username Name` | Offline player name instead of the dev run's (`Dev` / `Player###`); a singleplayer host keeps one player in `level.dat` whatever the name |

How `up` saves time:

- **Gradle is skipped when nothing changed.** A node's launch spec (`versions/<node>/build/harness/spec.json`)
  is reused when it was captured with the same launch options and no file in either project's `src/`, `gradle/`, top-level `*.kts`/`*.properties` or the
  node's `versions/<node>/` folder (minus `build`, `runs`, `logs`) is newer than it. This is a timestamp
  check, so a touched-but-unchanged file still rebuilds; something it cannot see (a changed dependency in
  the Gradle cache, a file outside those folders) needs `--rebuild`.
- **One Gradle run for all nodes.** When nodes do need building, one invocation captures every one of them
  (`-Pharness.spec=.../{node}/...`), so Gradle starts and configures once rather than once per node. Fabric
  nodes build Golem Core first, also in one invocation.
- **Clients boot while Gradle is still working.** Each client launches the moment its own spec is written
  (in whatever order Gradle finishes them), and all clients wait for their world in parallel.

Measured on the 1.21.1 pair (2026-10-03): nothing changed **47 s** to both in world; one touched source
file **1 min 48 s** (both nodes recompiled).

### Who owns a client

Every client belongs to who started it: `--owner` or `HARNESS_OWNER`, otherwise the Claude Code session or the user name.
`down` without `--nodes` stops only your own clients, `run` uses only your own, and `up` refuses a node that somebody else
is running in this checkout instead of handing you their client. `--force` overrides `down`, `run` and the driving commands.
`status` also lists clients started from other checkouts on the machine.

### Driving one client

Driving one client from the shell (`--node` may be left out when only one client is up):

```bash
harness cmd --node 1.21.1-fabric /give @s minecraft:chest
harness key --node 1.21.1-fabric key.use          # key mapping name, letter, space, escape, f3, mouse.left
harness lookat --node 1.21.1-fabric 0 101 2
harness use --node 1.21.1-fabric
harness query --node 1.21.1-fabric screen         # slots and widgets with GUI coordinates
harness click --node 1.21.1-fabric 88 40          # GUI coordinates from the screen query
harness query --node 1.21.1-fabric block x=0 y=101 z=2
harness query --node 1.21.1-fabric log lines=40 filter=Exception
harness screenshot --node 1.21.1-fabric after-click --crop 0,0,200,120
harness exec --node 1.21.1-fabric '{"cmd":"wait_screen","contains":"Crate","timeout_ms":5000}'
```

`cmd` prints what the server answered and exits with 1 when the command failed.

All input goes through vanilla's own keyboard and mouse handlers, so key bindings, screens and slots react
as they do for a real device. A screen that asks whether Shift is held sees the keys the harness holds.

## Writing a scenario

A scenario is one public class that implements `Scenario`. It is compiled in memory; it is not a mod class
and needs no mod rebuild.

```java
import dev.golem.harness.api.*;

public class OpenCrate implements Scenario {
    public void run(Client c) throws Exception {
        c.markLog();
        Fixtures.platform(c, 0, 100, 0, 6);                  // forceload, fill, creative, day, tp, face +Z
        Fixtures.placeOnTop(c, "mymod:crate", 0, 100, 2);    // by hand: give, aim at the top face, use
        Fixtures.interact(c, 0, 101, 2);                     // empty-handed right-click
        c.waitScreen("Crate", 5000);
        Expect.screenStaysOpen(c, "Crate", 15);              // catches a menu the server closes next tick
        c.clickSlot(0);                                      // real mouse click at the slot's centre
        c.screenshot("crate-open");                          // out/runs/<run>/<node>/crate-open.png
        Expect.logCleanSinceMark(c, "/(ERROR|FATAL)[]]");    // pair with c.markLog() at the start
    }
}
```

`harness run OpenCrate.java` runs it once on every live client, in parallel. It writes `report.md` and
`report.json` (one row per node, every screenshot, the full command transcript) and a `failure.png` for a
failing node. The exit code is 1 when any node fails and 4 when every node skipped it.

| Result | Meaning |
|---|---|
| PASS | It checked something and everything held |
| FAIL | A check failed, it threw, or one of its slash commands failed |
| SKIPPED | It does not apply to that node or launch (`@Runs`, `c.skip(reason)`) |
| LOOK | It ran but checked nothing: only looking at its screenshots tells whether it is right |

**Slash commands count.** `c.cmd` waits until the server has run the command. One that fails (`/fill` over the block
limit, an unloaded position, a misspelled item) fails the scenario when it ends. A command that found nothing left to do is
fine: a `kill` that matched nobody, a `fill` or `setblock` of what is already there, a `clear` of an empty inventory. Use
`c.tryCmd`, which returns a `CommandResult`, for a command that may fail. Client-only commands and dedicated servers
cannot be checked.

**Say what a scenario needs** with `@Runs` above the class, so other nodes report SKIPPED and `matrix` starts the right
clients:

```java
@Runs(on = "1.21.1", with = "sable")                    // 1.21.1 nodes, client started --with sable
@Runs(on = {"neoforge", "forge"}, tags = "power")       // for matrix --tag power
@Runs(env = "DE_WORLD_16")                              // an environment variable the CLI must have
@Runs(manual = "needs a dedicated server")              // left out of a matrix unless it is named
@Runs(manual = "part 2 of 2", keepState = true)         // nothing is reset before it
```

**Every scenario starts from the same state.** Before it runs, client options, camera, tick rate and game rules (vanilla's
and the ones mods declare) go back to what they were, and the player is alive, creative, empty-handed and without effects at
noon in the client's own world. `--fresh` also restores the world from its snapshot (a few seconds), `--no-reset` changes
nothing. Each node gets its own instance and static fields.

**Shared helpers** go in `<mod>/harness/lib` as ordinary classes; a scenario uses them by name (`Machines.core(...)` in HBM).

- `Fixtures`: `platform`, `fill`, `waitForSkylight`, `waitForTarget`, `give`, `giveOnly`, `placeOnTop`, `interact`,
  `worldShot`, `template`, `setBlock`.
- `Expect`: `screenOpen`, `noScreen`, `screenStaysOpen`, `block`, `slotHolds`, `slotEmpty`, `inventoryHolds`,
  `logMatches`, `logClean`, `logCleanSinceMark`, `sameShot`, `shotsDiffer`, `equal`, `that`.
- `Pixels`: `read`, `count` (pixels passing a test, optionally inside a rectangle), `differing`, `compare`.
- `Client`: `cmd`, `tryCmd`, `waitUntil` and `waitFor` (poll a condition or value instead of guessing a number of ticks), `chat`, `key`, `keyDown/Up`, `type`, `mouseMove`, `click`, `scroll`, `use`, `attack`,
  `hotbar`, `slotClick`, `clickSlot`, `doubleClickSlot`, `clickWidget`, `look`, `lookAt`, `teleport`, `waitTicks`, `waitServerTicks`,
  `waitScreen`, `waitInWorld`, `tickRate`, `setOption`, `leaveWorld`, `joinWorld`, `createWorld`, `screenshot`, `node()`, and the
  queries `status`, `player`, `inventory`, `count`, `screen`, `block`, `blockEntity` (server-side NBT as SNBT), `nbt`,
  `blockEntities` (every match in a box with one query),
  `entities(radius)` (the raw `entities` query with `server:true` returns server positions, game time and effects), `log`, plus mod queries.
`tickRate` applies to the client and integrated server and persists across world rejoins. `waitTicks`
counts client ticks; RPC `timeout_ms` uses elapsed wall time. Screenshot `skip_frames` counts completed
rendered frames, so captures remain synchronized when ticks run faster than rendering.
`waitServerTicks` follows the integrated world's game time, so server startup timers retain their duration
when rendering and server simulation achieve different tick rates.
View changes complete after a rendered frame, including vanilla's crosshair pick. The raw `clear_chat`
command removes chat history before a pixel comparison.

**Comparing screenshots.** `harness diff <before> <after>` compares the shots of two runs (a folder, or a label for its
newest run), prints how many pixels differ and where, and writes a picture per changed shot with the differences in red.
`run --against last` does the same against the previous run of the scenario. A channel may differ by `--tolerance` (2) levels
before a pixel counts. Make both runs with `--fresh`, or what other scenarios left in the world shows up too, and compare two
runs of the same build first: particles, water and mobs never match.

**Look at the screenshots.** A passing check proves only what it checks: several real rendering bugs passed
every assertion and were visible only in the PNG.

## Worlds

- `world snapshot --node N` stores a clean copy of the save. `world reset --node N` restores it in a few
  seconds without restarting the JVM. Reset after a scenario that leaves craters, fluids or radiation.
- `world create --node N --world other` makes another superflat creative world.
- **Seeded world (opt-in, for worldgen tests):** `up --world-type seeded` or `world create --world-type seeded`
  uses `harness_seeded`: the default (non-flat) world preset with the fixed seed `4815162342`
  (`Client.SEEDED_WORLD_SEED`; never change it — worldgen tests depend on the terrain), creative, peaceful,
  commands on, time 6000, clear weather, no daylight/weather cycle, no mob spawning, with its own snapshot.
  From a scenario: `c.useSeededWorld()`, `c.useFlatWorld()`, `c.resetWorld()`, `c.currentWorld()`,
  `c.freezeWorld()`. The default stays the superflat `harness` world.
- `c.cmd` takes vanilla's game rules in either spelling on every node (1.21.11 renamed `doDaylightCycle` to `advance_time`
  and so on).

## Version differences scenarios must allow for

- **Reach:** 26.1 uses `minecraft:block_interaction_range`, 1.21.1 `minecraft:player.block_interaction_range`,
  and 1.20.1 has no reach attribute at all. Keep clicks within 5 blocks of the eye on every node.
- **Item syntax in `/give`:** 26.1 and 1.21.1 use components (`item[custom_name='x']`), 1.20.1 uses NBT.
- **Fabric before 1.21.11** gives a key to one key binding only, except a key that a Golem Core mapping shares.
- On 1.20.1, vanilla's "Loaded N recipes" line counts recipe *types*, not recipes.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `no harness.json found` | Run the CLI from inside the mod folder, or pass `--config <file>` / set `HARNESS_CONFIG`. |
| `up` says a node is running for somebody else | Another session owns it. Use another node or your own worktree; `harness status` names the owner. |
| `The paging file is too small` in the Gradle log | The machine has no memory left to promise. Stop other clients and Gradle daemons, or set `JAVA_TOOL_OPTIONS=-Xms64m`: every helper JVM otherwise reserves a 64th of the RAM. |
| JSON arguments break on Windows | Use `./harness` from Git Bash, not `harness.cmd`. |
| `up` reused a launch although something changed | The freshness check only looks at timestamps in `src/`, `gradle/`, build files and `versions/<node>/`. Run `up --rebuild`. |
| `up` hangs at "building and capturing the client launch" | The capture fell through to a real client. Build the node by hand, then `up --no-build` to reuse `versions/<node>/build/harness/spec.json`. |
| A Fabric node fails with a stale Golem Core jar | Golem Core sources are newer than its remapped jar. `up` builds Golem Core first; if you build by hand run `../Golem-Core/gradlew chiseledBuild`. Uncommitted broken Golem Core sources stop every Fabric node. |
| A Gradle build fails while clients are up | Configuring a Fabric node re-remaps the Golem Core jar a running client holds open. Use `--configure-on-demand` (the CLI does) or `harness down` first. |
| "client thread did not answer in time" | A query or command blocked the client, often on chunk generation after a big `/forceload`. Make the query non-blocking (see "Adding the harness"); restart the clients. |
| Log checks fail on boot warnings | Scope them with `c.markLog()` and `Expect.logCleanSinceMark`. |
| 1.21.1 on the wrong Java dies with `ClassNotFoundException: java.lang.Boolean` | Each node must run on its own Java (26.1 → 25, 1.21.1 → 21, 1.20.1 → 17); the captured spec does this. |

## Running scenarios on every node

```bash
harness matrix BarrelVsChest 'Gh29*'       # these scenarios on every node, two clients at a time
harness matrix --tag import --nodes 1.21.1
```

`matrix` starts and stops its own clients, so nothing may be up. It takes the nodes `maxClients` at a time, runs every
scenario on them in a freshly restored world, restarts a client that died, and gives scenarios that need other launch
options a round of their own. `out/runs/<stamp>-matrix/summary.md` holds one table of all results, written after every
scenario, next to each scenario's own report. `--all-scenarios` takes everything not marked `manual`.

## Running all nodes at once

```bash
harness up --all                       # every node in harness.json, launched one after another, all left running
harness run WiajCanneries.java         # runs on every live client in parallel, one report
harness down
```

- Without `--all` the cap stays `maxClients` (2): `--nodes all` alone refuses at the third client.
  `--max-clients N` overrides either cap.
- Nodes still launch one at a time (each `up` builds its Stonecutter node), so six take several minutes
  the first time. Plan for about 2 GB of working set per client — about 12 GB for six; lower `--heap` if needed.
- **Agents: run two nodes unless the user has explicitly asked for more.** Do not use `--all`, `--nodes all`
  or `--max-clients` above 2 on your own initiative — six clients can exhaust the machine's memory and stall
  the user's own work. When more than two nodes are needed and the user did not ask for `--all`, cover them two
  at a time (`down`, then `up --nodes` the next pair).

## Limits

- Server-side queries and command results need the integrated server; see Multiplayer for a dedicated one.
- `look`/`lookAt` set the rotation directly; there is no mouse-delta camera path while the cursor is free.
- Minimized windows still render. On 26.1 the idle FPS limit is `afk` (30 fps after a minute without
  physical input); screenshots are unaffected.
- Each client uses about 2 GB of working set (two by default; six with `up --all`).

## Disk use

Screenshots are full-size PNGs and add up quickly (a busy day of runs is several gigabytes). `up`, `restart`
and `run` therefore first delete harness output older than `retentionHours` (`harness.json`, default 10):

- run folders under `out/runs/`, aged by the `yyyyMMdd-HHmmss` stamp in their name;
- files under `out/adhoc/`, `out/clients/` and `out/gradle/`, aged by modification time (the log of a client
  that is still up is kept).

Nothing else in `out` is touched, so a tool's own folder there (HBM's `icon-audit`) stays. A line such as
`[harness] cleanup: removed 267 run folder(s) and 505 other file(s) older than 10 h, freed 2971.8 MB` says
what went. Keep a run you need by copying its folder out of `out/runs` first. `harness clean` does the same
on demand, `--older-than 2` with another age, `--older-than 0` empties it; `"retentionHours": 0` turns the
automatic cleanup off.
