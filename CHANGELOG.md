# Changelog

Each release has a `## <version>` section; the release workflow uploads only the section matching
`mod.version` in gradle.properties.

## 1.0.10

GemRender remains optional. If installed, use 0.2.2 or later.

### Added
- GemRender support on Minecraft 1.21.11 for NeoForge and Fabric.
- `ConnectedTextures` keeps the model's shape on stairs, slabs and other box-shaped models.
- `ItemExposure` can simulate sided insertion and extraction. Extraction can filter by item and stack data.
- `IndexedFluidMachine` lets different faces expose different subsets and orders of shared tanks. Transfers reserve
  against the underlying tanks and validate every affected tank before writing.
- `Weathers.advancing` reads the weather cycle gamerule across versions. `Compat.systemMessage` sends a player chat
  message across versions.
- `CompatSpecialModelRenderer` adapts special item rendering for 1.21.11 and newer.
- `GuiShapes.Batch.quad`: a plain quad of any corners, or a triangle.
- `GuiShapes.Batch.mask`: cuts what follows to a rounded box, smooth along its edge. The mask goes to the shader with each
  vertex or instance of batches that have one, so any number share a draw and batches without cost what they did.
- `GuiShapes.world`, `worldLine` and `worldArc` also cut to a convex polygon after the clip rectangle.
- Harness: `up --with <mods>` / `--without`, `matrix` (scenarios on every node, two clients at a time, one table), `diff`
  and `run --against` (screenshots compared), `list`, and `@Runs` for the nodes, mods and variables a scenario needs.
  Scenarios may share helpers in `harness/lib`; `Client` gains `tryCmd`, `waitUntil`, `waitFor`, `nbt`, `count` and
  `blockEntities`, and `Pixels` counts and compares.
- `WorldRules.resetAll(server)`: every declared rule back to its default.

### Changed
- The 26.4 NeoForge and Fabric jars are also listed for Minecraft 26.4.1.
- `GuiShapes.Batch` writes its quads packed, straight into vanilla's vertex memory, and copies them whole into the GUI's
  mesh from 1.21.11. Before 1.21.11 a quad upright on screen and every shape is one 48-byte instance instead of four
  36-byte vertices, streamed through one buffer (`gui_shapes_instanced_legacy`); slanted glyphs, turned rectangles and
  drivers without instanced attributes keep the four vertices. The pixels are the same. 2,000 a frame against 1.0.9: on
  1.21.1 shapes 0.16-0.20 ms to 0.08-0.10 ms, text 1.33 ms to 0.35 ms; recording on 26.1 falls by up to 37%.
- Harness: a run is PASS, FAIL, SKIPPED or LOOK (it checked nothing), and a scenario whose slash command failed fails.
  Every scenario starts from reset options, game rules and player. A client belongs to who started it, and takes the
  next free port when its own is in use.

### Fixed
- `Chunks.loadEntityTicking` and `loadForSending` ran one queued chunk task per wait of over 10 ms, so a load behind a busy
  queue froze the server for up to half a minute. They now run up to 64 tasks per pass and yield to other server work.
- Fabric 1.21.1 with Tessellate: GameTests ran while region workers did, as Fabric API does not tick them where the
  harness looked. They get the exclusive window now, as on NeoForge.
- On 26.3 and newer, a `GuiShapes.Batch` with two textures drew the second as the first: their shader copy lacked the
  second sampler.
- Sliders inside container screens receive drag and release events before Minecraft 1.21.11.
- On 1.21.11, game tests use padded empty structures, Fabric applies model render layers, and build-time data
  conversion preserves biome carvers and advancement text colors.
- Custom dimensions on 1.21.11 can drive their sky timelines from their own clock. Custom sunset layers on versions
  before 26.1 no longer write to the depth buffer and hide terrain.
- Fabric 1.21.1 and 1.20.1: a key that a mod's `KeyMappings` mapping shares goes to every mapping on it, as on the other
  loaders. With JEI installed the player could not sneak: JEI also binds left Shift, and Sneak never got the key.
- Harness: a client window no longer shows, or takes focus, while the game loads, and ignores the real keyboard and mouse
  (`up --interactive` lets them through).
- 1.21.11 and 26.1, under a shader pack through Colorwheel: no-cull and translucent gem parts no longer get vanilla's
  shading on top of the pack's, and parts inside an embedding sample their light where Colorwheel does.

## 1.0.9

Use GemRender 0.2.1; older versions are refused. 0.2.0 can crash at startup on 1.20.1 Forge next to other mods that change
entity rendering.

### Added
- `Regions`: one way to work with Tessellate, which ticks world regions on worker threads. `onOwner` runs work where a block
  may be changed, `onMain` on the server thread, `exclusive` at the end of a tick with every region paused. Without
  Tessellate all of it runs inline. Golem Core's own networking, saved data, block entity and entity fields, chunk
  claims and computer support go through it. The final merge is untested under Tessellate itself.
- `PostPasses`: a mod's fragment shader over the finished frame or an offscreen target, from one shader file for every node.
- `StackScratch`: values kept on an item stack that change every tick without resyncing its slot; copied with the stack
  and written into its components only for saves.
- `CameraHooks.TRANSFORM`: turns, rolls and moves the camera, the world view included, on every node.
- Grouped mesh block models read the rest of ntm-next's schema: groups, boxes, emissive, shade, overlay and UV scale. A
  `Disguises` mesh takes a `Finish`: colour, full-bright, unshaded or tiled.
- Rendering hooks: hide entities from the world frame (`EntityRenderHooks.HIDDEN`), effect icons, title-screen splashes, rain
  columns and splashes, fog ranges and modifier phases, `Frames.onAfterRender`, a hook before screenshots, the level
  renderer's lifetime, and `overrideEntity` to replace another mod's entity renderer.
- World hooks: `Collisions`, `NeighborUpdates`, `Equipment.onReplace`, `DamageEvents.onAccepted`, `Fires.onBurnAttempt`,
  `Lifecycle.onClientLoaded`, `ClientTags.onReceived`, `BlockProperties`, creative slot writes, and `BlockHooks` for blocks
  that do not extend `CompatBlock`.
- Items: `StackRemainder` (a crafting leftover that depends on the stack), `CompatDrinkItem`, `CompatShieldItem`,
  `CompatBucketItem`, shield decorations on any shield, `Banners`, armour that draws its own worn model, and
  `#golemcore:no_container_nesting` for container items that may not hold each other.
- `Capabilities.invalidate`: tells the loader that a block's fluid, energy or item faces changed. Handlers bound to a face
  refuse once it is gone.
- `CompatBlockEntity.saveUpdateData`: a chunk-load sync tag apart from the save.
- `ViewerPlugin.hiddenCategories`: hides recipe categories in JEI, REI and EMI, another mod's included.
- `CompatContainerScreen`: click filters, mouse transforms and overridable frame, contents and slot drawing.
- Smaller version-neutral helpers: `CompatVegetationBlock`, `CompatDispenseBehavior`, `CompatSpriteSource`,
  `CompatParticleOptions`, `CompatButton`, `CompatZombieRenderer`, `OpenableContainer`, `ContainerJournal`, `Reach`, `Rotations`,
  `ChatStyles`, `ItemBlockStates`, `BlockSprites`, `BlockTessellation`, `WorldgenCompat`, and more on `Compat`, `Tags`, `Codecs`,
  `Effects`, `Tooltips` and `Tracking`.
- `ParticleLayer.PREMULTIPLIED`: premultiplied-alpha particles, fullbright. The colour is what the quad adds and the
  alpha how much of what lies behind it the quad hides, so one particle can fade from an additive glow to translucent
  smoke. The sprite is premultiplied as sampled, nothing with coverage is discarded, and fog is premultiplied too.
- `GameTestHelpers.onBlockUse`: a GameTest's listener on the loader's right-click-block event.
- `CompatSlot`: a menu slot with 26.4's section (screen group and keyboard order); nodes before 26.4 ignore it.
- `FormattedTexts.visit`: a text's styled runs, across 26.4's rename of that `visit` to `visitUnbounded`.
- `Gpu.finish`: waits for the GPU for timing; returns at once on 26.4, which has no OpenGL context.
- `Stencil` on 1.20.1 and 1.21.1: Forge's and NeoForge's render target stencil on every loader. `requireMain` gives the
  main target one; on Fabric, Golem Core adds `enable` and `enabled`, and post chain targets take their screen
  target's stencil as on the other loaders.

### Changed
- `WorldEffects` draws overlapping scene warps farthest first, each over the last, instead of letting one erase another.
- `FluidBlock.densityAt` is an instance method, so a fluid can answer its own density for what it flows into.
- Entity, coloured and line vertices are written in fewer calls.
- `GuiShapes.Batch` on 1.21.11 and newer writes vertices into a frame-scoped arena reset at `FrameStart` instead of
  copying a fresh `int[]` per submitted state, batches textures alongside shapes and glyphs across two sampler slots
  (`Sampler0` and `Sampler1`, matching pre-1.21.11 multi-texture batching), caches parsed texture ids on every era,
  adds a translation-only pose fast path, and replays plain single-style `CharSequence` slices directly through
  `TextGlyphs` with one slot lookup per glyph.
- NeoForge 26.4 builds on 26.4.0.25-beta and requires it: HUD layers are its renamed `HudLayer` API, menus send
  extra open data through the provider, fire odds answer `getBurnOdds`/`getIgniteOdds`, and entity types track
  deltas through vanilla. NeoForge 26.3 builds on 26.3.0.119 and 26.1 on 26.1.2.130.

### Fixed
- JEI on Fabric 1.21.11 and newer shows recipes with component ingredients; Fabric did not send them to clients.
- Component ingredients that name a fluid or potion show filled containers in recipe viewers from 26.1.
- Water- and lava-physics world fluids count as vanilla water and lava for entities on NeoForge and Forge.
- Buckets take whole blocks of finite world fluids.
- Container screens keep vanilla's backdrop on every node.
- Block sprites, ghost blocks and connected textures read mesh-backed models on Fabric.
- `Interactions.allowsUse` asks as the off hand, so mods that use the block themselves for an empty main hand
  (TerraFirmaCraft) no longer reopen a menu and swallow its controls.
- `CompatContainerScreen` on 26.4: its `extractBackground(graphics, mouseX, mouseY, partialTick)` hook is called
  again (26.4's background hook takes only the graphics, so subclass backgrounds were never drawn), and slot widgets
  follow slots moved after `init` (`Slots.move`, `setContainerBox`), so moved slots are drawn and clicked where they are.
- Harness on 26.3 and newer: the client is minimized only once vanilla has shown its window, which before
  stayed visible and active on Fabric, and the window cannot be focused, so it never takes the keyboard or the cursor.
- Weather on 26.3 and newer: the draw takes the shared quad index buffer when it runs, not when the frame is
  prepared, so a buffer grown in between no longer crashes the client ("Index buffer has been closed").
- World effects when the main target has a stencil: their depth targets take the main target's depth format, so the
  depth copies between them are no longer rejected (an OpenGL "Depth formats do not match" error every frame) and the
  effects are tested against the world's depth again.

## 1.0.8

### Added
- Minecraft 26.4 on Fabric and NeoForge (26.4.0.0-beta). A world fluid is one fluid there; its old
  `flowing_<name>` id is a registry alias of it.
  Entities meet world fluids there as on 26.3: no-physics fluids are air, lava-physics fluids count as lava, and
  water-physics fluids float mobs.
- `FluidForms`: vanilla water and lava in either form, water sources and a fluid's bucket, spelled once for every node.
- `TextureHandles`: a texture's view and sampler by id, and textures that show a render target.
- `GuiPipelines.of`: the pipeline a GUI draw takes on each node.
- `Biomes.at`: the biome stored at a block of a chunk.
- `BlockFields`: block entity fields declared once (`fields().add(key, codec, initial).saved().synced()`), saved with
  the block entity and sent to tracking players at the end of the tick they change and in the chunk's update tag.
  Call `BlockFields.install()` while the mod constructs.
- `EntityFields`: fields declared once (`EntityFields.declare(ns, name, codec, initial).saved().synced()`) and kept on
  every entity, vanilla ones and players included: saved with it, and sent to players tracking it, in full when they
  start tracking and to a player in full after joining, respawning or changing dimension. Call
  `EntityFields.install()` while the mod constructs.
- `FieldValue`: one block entity or entity field's value, to get, set and listen to.
- `GuiShapes.line` and `arc`, with `worldLine` and `worldArc` for world panels: anti-aliased lines with butt or round
  ends, and arcs of a ring or disc, from the rounded-rectangle shaders.
- `GuiShapes.batch`: rounded rectangles, lines, arcs, fills, gradients and text recorded in turn and drawn at `end()` as
  one GUI element from 1.21.11 (vanilla's GUI state tests one bounds instead of one per shape) and one draw call before.
  Fills and text come out pixel for pixel as vanilla's `fill`, `fillGradient` and `drawString` on every node: the same
  corners, vanilla's own text layout and glyph bitmaps, its lightmap factor before 26.2 and its depth steps before
  1.21.11. Text on a sheet no glyph render type named goes through vanilla. `Batch.texture` is `GuiDraw.blitUv`: before
  1.21.11 it joins the batch, up to seven textures and font sheets a batch, drawn as vanilla's blit pixel for pixel;
  from 1.21.11 it ends the batch and is vanilla's, and a batch holds one font sheet. Recording allocates nothing: vertex
  arrays pass from batch to batch, and before 1.21.11 a batch writes straight into a pooled vertex buffer of its own
  with vanilla's one-call vertex write. 2000 a frame on 1.21.1: shapes and fills from about 6 ms to 0.2 ms, text from
  24 ms to 1.2 ms. `GuiShapes.batches()` counts them.
- `TextQuads.visit`: text's vertices as vanilla writes them, with their sheet and, before 1.21.11, depth. GUI text
  (`flat`, and every batch) is replayed from a cache of each glyph's quads as vanilla laid it out at the origin and of
  each colour channel as vanilla tinted it, rather than laid out by vanilla's font each time; text with effects, a
  shadow colour or coordinates off the 64ths grid, and text on unknown sheets, still goes through vanilla. After each
  font reload test strings are laid out both ways and any difference turns replay off with a warning.
  `TextQuads.replayed()` counts replayed texts.
- `GolemNetwork.sendToTracking(Entity, ...)` and `GameTestHelpers.copyPersistentData(Entity, Entity)`.
- `Menus.typeWithTag` and `openWithTag`: a menu opened with a `CompoundTag` of opening data on every loader.
- `Tags.parse`: one SNBT value across 1.21.5's `TagParser` rewrite.
- `Hud.isHidden`: whether F1 hid the HUD, across 26.2's move of the flag.
- `UseInput.takeWhile(guard, click)` and `ScrollInput.takeWhile(guard, scroll)`: the use key and the mouse wheel taken
  from vanilla while a guard holds (no item use, no hotbar change), as `AttackInput` does for attack. Fabric's wheel
  goes through `MixinMouseInput`.
- `FrameStart.onFrameStart`: a callback before each frame extracts or draws anything (Fabric through `MixinFrameStart`).
- World panels: `TextQuads.of` (text as the game's glyph quads with their sheets, recorded by `MixinGlyphRenderTypes`),
  `PanelQuads` (sprite, glyph and depth-only seal layers that never write depth or sort, and a submit helper that keeps
  `RenderType` out of mods), `GuiShapes.world` (rounded shapes in the world, cut to a clip rectangle, from the new
  `golem_ui_rounded_rect` shaders), `FlatCutoutRenderType.ordered` and `depthOnly`.
- `OffscreenGui.draw`: GUI drawing rendered into a texture at the next frame's start, by vanilla's own GUI renderer from
  1.21.11 (`MixinOffscreenGui` points its target, and on 1.21.11 its window size, at the texture), by a bound
  `GuiGraphics` before.
- `ViewerPlugins.register`: a mod hands Core a `ViewerPlugin` (categories, recipes, catalysts, click areas) and
  Core's JEI, REI and EMI plugins give it to each viewer, so the mod names no viewer type and ships no plugin class.
- `GameTests.register(Suite)` exists on every node (it does nothing where the loader registers suites itself), and
  `GolemTestGenerator` is public, so a mod lists it as its `fabric-gametest` entrypoint below 1.21.11 and keeps no
  era guard. Release jars drop the `fabric-gametest` entrypoint.
- `GuiDraw.pushClip`/`popClip`: a GUI clip rectangle in the current transform's space, nested in the clip in force.
  1.21.11 and newer map the rectangle through the pose; 1.21.1 and 1.20.1 ignored it, so a clip inside a translated
  or scaled panel landed in the wrong place. They now map it the same way.
- `GuiDraw.text` for a `FormattedCharSequence` (a line from `Font.split`), keeping its formatting.
- `KeyInput.hasControlDown`, `hasAltDown`, `isSelectAll`, `isCopy`, `isPaste`, `isCut`: vanilla's own reading on
  every node, Command on macOS included.
- `CharInput.text()`: the typed character in full; from 1.21.11 `codePoint()` cuts characters such as emoji.
- `Slots.move` places a menu slot where a screen laid it out (`Slot.x`/`y` made mutable), and
  `CompatContainerScreen.setContainerBox` resizes the container box (final from 26.1).
- `CompatContainerScreen.prepareFrame`: runs before vanilla reads `leftPos` or slot positions in a frame; 1.20.1
  copies them before the background hook.

- `GuiShapes.roundedRect`: an anti-aliased rounded rectangle for screens (radius per corner, gradient fill, inside
  stroke) drawn by a signed-distance shader. From 1.21.11 it is a GUI element that batches with vanilla's and keeps
  its paint order; 1.21.1 and 1.20.1 draw it at once with the same shader.
- `FluidSprites`: a fluid's still sprite, GUI tint and name on every node (fluid models from 26.1, client fluid
  extensions on NeoForge and Forge before that, render handlers on Fabric). Water is `0xFF3F76E4` everywhere,
  including Fabric 26.x, which has no biome-free water tint.
- `ViewerScreen`: any screen can tell JEI, REI and EMI about exclusion areas, drop targets for dragged items and
  fluids, recipe areas and its own text focus. Core ships its own plugin for each viewer, so mods need none for
  this. Screens on `CompatScreen`/`CompatContainerScreen` carry a hidden text box that reports the focus where each
  viewer looks for one; a viewer that takes focus for its own search field takes it from the screen too.
  `CompatContainerScreen.containerLeft`/`containerTop`. Harness queries `jei_screens`, `rei_screens` and `emi_screens`
  report what each viewer computes for the open screen.
- `BodyAnimations.ANIMATED`: a mod reports that it poses an entity's skeleton; any true answer counts.
- `BodyAnimations.FRAMES` and `frame(pose, bone)`: the posing mod's frame for a `Bone`, so worn models follow it. The
  first non-null answer wins; null falls back to the model part.
- `BlockStorage.inSections`, `minY`, `maxY`: whether a column keeps its blocks in the level's chunk sections, and its
  real height. Earth Platform's Earth world keeps them in its own cubes (y -16384 to 16383) behind 16-block chunks.
- `PlayerRenderHooks.hide`: skips the whole player render (model, layers, name) while a condition holds (Fabric through
  `MixinPlayerRenderHide`).
- `Chunks.runPending`: runs queued chunk work on the server thread until none is left or a deadline passes, so a mod
  never waits on one chunk with no time limit.
- `BlockInfo.ownEnergy`: a mod names block entities whose energy it shows itself, and Jade drops its generic energy bar
  there.
- `ClientThread.run` and `ItemStacks.giveOrDrop`.
- Snapshot builds of every node are published as `<mod.version>-SNAPSHOT` to repo.warfactory.co/snapshots.

### Changed
- `BodyAnimations.install(Predicate)` is replaced by `BodyAnimations.ANIMATED.register(...)`, so several mods can
  answer.
- Dev runs use GemRender 0.2.0.

### Fixed
- NeoForge 1.21.11: an entity in a world fluid with lava or no physics moved twice per tick.
- NeoForge: a rider whose eyes are under a water-physics world fluid now dismounts, as under vanilla water.
- 1.21.11: GameTests registered with padding no longer share their ground with the tests beside them.
- Fabric 1.20.1 GameTests no longer depend on mod start order: Fabric could ask `GolemTestGenerator` for tests before
  any suite was declared, and the test server then refused to start ("No test batches were given").
- GUI scenes (`GuiScenes`) from 1.21.11 are clipped to the clip in force, as 1.21.1 and 1.20.1 already were: a scene
  in a scrolled panel no longer draws outside it.
- Forge 1.20.1: client-bound payloads were dropped unless the mod set the client context itself; Golem Core now
  installs it at client start-up.
- `HarnessQueryRegistry.registerWidgets`: screens whose controls are not vanilla widgets can list them in the
  `screen` query, so `clickWidget` finds them.
- `Harvests.playerDestroy` replaces `afterBreak`: a tool that breaks blocks itself runs the block's own
  `playerDestroy`, so blocks that drop in `playerWillDestroy` (CC: Tweaked computers and turtles) no longer drop twice.
- With Iris or Oculus installed but no shader pack on, gem machines and static meshes skipped frustum culling and drew
  every machine off screen; they now step aside only while a pack is in use.
- `CompatBlockEntity.remesh` crashed when a network mod (Krypton Hybrid) loaded block entity data off the client thread;
  the re-mesh now runs on the client thread.
- Before 26.1, mod particle layers drawn after vanilla's item pickup particle sampled a black lightmap for that frame
  (faint particles such as radiation fog flashed dark); they bind the lightmap themselves.
- Before 1.21.11, resident `StaticMeshes` refused no-cull cutout surfaces, so every 3D GUI icon (the slot's flip makes
  it no-cull) was rebuilt and uploaded on the CPU each frame. An inventory of 36 machine and gun icons went from 82 to
  about 700 fps on 1.20.1 Forge.

## 1.0.7

GemRender 0.1.22 or newer (older versions are refused). Fabric nodes need Fabric Loader 0.20.1. On 1.20.1 Fabric the
client needs Indium (with Sodium): without it every chunk model, such as cables, poles and painted blocks, is invisible,
so Core refuses to start.

### Added
- Six new nodes: 1.21.11, 26.2 and 26.3, each on NeoForge and Fabric (twelve in all). The stale 26.3 snapshot node is
  gone. JEI, REI, Jade and CC: Tweaked are wired on all six, AE2 on NeoForge 26.2 and 26.3; EMI, KubeJS, GemRender,
  Sable and the Mo' Bends port Core adapts have no builds for these versions. 26.2 and 26.3 run on OpenGL and Vulkan.
- On 26.3 a registered skybox replaces vanilla's sun, moon and stars, `Precipitation` weather also draws under
  order-independent transparency, and `Fuels` fuels burn half as long in smokers and blast furnaces, as on every
  earlier node.
- GameTests on Fabric 1.21.11 (the bridge into Fabric's registry hook now covers it).
- NeoForge 1.21.11: `Precipitation` weather replaces vanilla's again. NeoForge 21.11 never calls its custom weather
  renderers, so Core hooks vanilla's weather there as it does on Fabric.
- `Passes`, `CompatTesselator`, `ImmediateBuffers`, `WorldTargets`: immediate draws, the shared tesselator, a buffer
  source and the Fabulous targets with one spelling on every node (26.2 removed `MultiBufferSource` and `Tesselator`;
  26.3 removed output targets and Fabulous).
- `PipelineStates.vertices`, `sampler`, `uniform`, `blendFunction(Factor...)` and pipeline inspection helpers, for
  26.2's bind group layouts and split vertex topology.
- `Poses.rotate(PoseStack, Quaternionfc)`: `PoseStack.mulPose(Quaternion)`, which 26.3 renamed `rotate`.
- `Sounds.setCategoryGain` (26.1's temporary per-category gain, backported to 1.20.1 and 1.21.1, where vanilla's
  call re-reads the option and stops a sound at 0) and `Sounds.finalVolume`.
- `DynamicTextures.update`: rewrites a dynamic texture in place, for textures redrawn every frame.
- `CompatScreen.mouseDraggedCompat`; `CompatScreen` reports double-clicks on 1.20.1 and 1.21.1 by 1.21.11's rule
  (same button, same screen, under 250 ms), where it passed `false` before.
- `gui.Checkboxes` (no `Checkbox.builder` on 1.20.1) and `gui.SliderButton` (a release hook; 1.21.11 changed
  `onRelease`).
- `gradle/mod/shaders-26.3.gradle.kts`: a mod's `src/shaders-26.3` copies (explicit locations for SPIR-V) replace
  its shared shaders on 26.3, as Core's own do.
- Development checks `-Dgolem.mixinAudit=true` (applies every mixin at the first client tick) and
  `-Dgolem.pipelineAudit=true` (compiles every static Core pipeline once a world is loaded).
- `FlatWorlds.placeStructures(namespace)`: a mod's structure sets are placed in superflat worlds, which otherwise get
  only their preset's sets (NTM - Continuum issue 215).
- `Smelts`: a hook for items taken from any furnace result slot, vanilla's included (NTM - Continuum issue 224).
- `ComponentIngredient.DISPLAY`: lets a mod add derived data, such as a tint, to an ingredient's display stack.
- `WorldFluids.isWater` and the `golemcore:water_like` fluid tag for code that asks whether a fluid behaves as water.
- `GameTestHelpers.featureRegion` (a real feature-step world region for tests) and harness `Client.doubleClickSlot`.
- `BodyAnimations.BENDS`: a body animation mod bends elbows, knees and the waist (`Limb`, `Limb.about`); `gem.Cuts`
  cuts a mesh in two on a plane so a modelled limb can follow.
- `CompatRenderTypes.translucentWithoutFog()`: a translucent type that ignores fog, for things drawn in the sky.
- A mod logo in the mod list.

### Changed
- A water-like world fluid no longer joins `#minecraft:water`, which other mods (JEI's tag view, Mekanism) read as real
  water. It joins only on Fabric before 26.1, where nothing else lets entities swim in it; on 26.1 Fabric it registers
  Fabric's water-like fluid behaviour. Core gives these fluids vanilla's lava contact (obsidian, cobblestone, stone) and
  1.7's dark-blue fog itself (NTM - Continuum issue 237).
- JEI droplet slots hold the fluid itself, drawn as the droplet, and REI lists the fluid before the droplet, so AE2
  patterns encoded from a viewer carry fluids (NTM - Continuum issue 241). Patterns encoded before must be re-encoded.
- Faint particle layers and, on 1.20.1, the plasma glow type use vanilla's program while a shader pack is on, as Iris
  and Oculus only replace vanilla programs (NTM - Continuum issue 240).
- The release workflow raises `mod.version` on main after each release.

### Fixed
- Invisible particles under Iris and Oculus shader packs before 26.1: cooling tower steam, chimney and crucible smoke
  (NTM - Continuum issue 240).
- On 1.20.1, copying shapeless recipes (`component_copy_shapeless`) matched nothing, so recipes such as HBM's ZIRNOX
  rods could not be crafted although viewers showed them (NTM - Continuum issue 243).
- Viewers showed an ingredient with item data as its plain item, such as an empty tank where a filled one was needed
  (NTM - Continuum issue 234). On 1.20.1, whole numbers in item data JSON were read as doubles and never matched.
- Component shapeless recipes showed their unfinished result in viewers.
- An unbound key mapping made GLFW log "Invalid key -1" on every poll.
- Faint particles below alpha 0.1 (white-phosphorus haze, radiation fog, the tail of a steam plume) were invisible under
  a shader pack, whose particle program discards them. Each quad is drawn at alpha 0.4 with matching probability, so the
  plume keeps its average cover (pull request 3, DerFussek).
- `chiseledBuild` built 26.2 and 26.3 with the access widener and transformers of whichever node was active; both are
  now rewritten for the node being built.
- Harness clicks did nothing on 26.3: scenario buttons count from 0 as GLFW does, and are mapped to SDL's numbering.
- `gui.MouseInput.button()` was SDL's numbering on 26.3 (left = 1); it counts from 0 on every node.
- `DynamicTextures.decodePng` ran out of native stack on 1.21.1 and older for PNGs over 64 KB.
- `GuiCanvas` and `Sky.Shader` draws inside a `GuiScenes` scene went to the main target on 26.3, which has no output
  override: the scene's picture-in-picture texture is now handed to `Passes.outputColor`/`outputDepth`.
- IntelliJ could not sync the project or a mod that includes it: two ModDev versions (2.0.141 for 1.20.1 Forge, 2.0.148
  elsewhere) each installed idea-ext on the root project. Every node now uses ModDev 2.0.148, loaded by the root build.
- NeoForge: `GolemNetwork.canSendToPlayer` threw for a player whose connection has no network channel (a fake player,
  a test stub); it answers false, as on Forge (pull request 2, SilentYeti).

## 1.0.6

GemRender 0.1.21 or newer (older versions are refused). On 26.1, GemRender 0.1.22 needs NeoForge 26.1.2.126 or newer.
The 26.1 NeoForge jar accepts NeoForge 26.1.2.114 again (KubeJS 8.0.8 runs there).

### Added
- `/golem profiler [seconds]` (default 30, also `stop`, `status`, `open`): captures the client, and in singleplayer the
  integrated server, and writes `<game dir>/golem/profile-*.html` (an offline viewer with frame, tick and render-pass
  timings, a timeline, flame graphs, spikes, memory, threads and mods) plus a `.jfr`. `/golem profiler server` makes a
  dedicated server profile itself (op 4). The seconds left show in the action bar.
- Gem machines instance under a shader pack when Colorwheel or Iris & Oculus Flywheel Compat is installed, shadows
  included; without one they draw on the CPU as before.
- 26.1 runs on upstream Flywheel (GemRender 0.1.22) as well as GemRender 0.1.21's own Flywheel.
- `SubLevels.prepareArea`: makes sure a Sable ship's plot holds a box before blocks are written into it.
- `LivingLooks`: the hurt flash and death roll for mobs drawn through a plain `CompatEntityRenderer`.
- `Particles.noPhysics` and `render.GeometryPoints` (records a model's vertices without drawing).

### Changed
- `Spawns.onPotentialSpawns` fires once per spawn group pick, before placement checks, as 1.7's potential-spawns event
  did; it used to fire for every spawn attempt.
- Forge: a block can be exposed as an energy carrier more than once (a cable and a machine on the same block).

### Fixed
- The glider and other resident models could turn the whole world white with GemRender on strict GPU drivers
  (NTM - Continuum issue 209).
- On 1.21.1, helmet and scope overlays hid HUD mods drawn after them, such as Jade (NTM - Continuum issue 210).
- See-through line boxes (ore markers) were drawn in the fog colour far away on 1.21.1 and 1.20.1.
- On 1.20.1 Fabric, straight rails in rotated structures turned the wrong way on a half turn.
- On 1.20.1, a drained item whose colour was removed kept an empty tag and no longer stacked.
- EMI printed the mod name twice on fluids.
- The profiler sometimes wrote only the `.jfr` and no report; failures now reach chat and the log, and allocation
  rates are no longer inflated by each thread's start-up.

## 1.0.5

Use GemRender 0.1.20.

### Added
- EMI support on 1.21.1 and 1.20.1: every viewer category a mod declares becomes a native EMI category, with recipe ids,
  favourites, the recipe tree and recipe filling (EMI has no 26.1 build).
- `viewer.FluidIcons`: a slot that shows a fluid as an item stands for that fluid in EMI, JEI and REI, so looking up a
  fluid finds the mod's recipes.
- `Fov.registerMultiplier`: zoom through the eased per-tick FOV multiplier, which keeps other mods' FOV modifiers and
  leaves the hand's FOV alone.
- `Harvests.afterBreak`: ore experience through each loader's own rule for tools that break blocks themselves.
- `HeldItems`: components whose change alone does not re-equip the held item.
- `Poses.copyOf`, `CameraHooks` pitch and yaw offsets, `EntityInterpolation` for interpolated projectiles.
- `Surface.flat`: alpha-tested, unlit, depth-writing Gem parts; fog-free particle and additive triangle types.
- `Crafting.smoke` for smoker recipes, `TagSource` for tags generated from the running game, and
  `DeferredRegister.Blocks.defaultMapColors`.
- `Precipitation.weatherModLoaded()`: weather renderers stand aside for Particle Rain and Pretty Rain.
- `Platform.conventionNamespace()`: `c` or `forge`.

### Fixed
- Stereo sounds were heard at full volume at any distance; they fade out linearly like 1.7's sound system.
- Particles whose fade dipped below zero flashed at full opacity for a frame.
- A 26.1 NeoForge world could fail to load with an `ArrayIndexOutOfBoundsException` in biome modifiers; exclusions get
  their own tags.
- Additive effects drew as plain alpha blending on 1.20.1.
- Gun aiming changed the hand's FOV on NeoForge and Forge.
- Plane particles faced the wrong way and drew one face only.
- After a respawn, block entities synced through `GolemSync` (casts, battery sockets) showed empty until rejoining.
- Non-uniformly scaled models were dark on 1.21.1 and 26.1.
- Old-AI mobs used the new-AI melee reach; `CompatMeleeAttackGoal.inReach` gives them 1.7's.
- Dynamic lights stood down only for GemRender's own shader-pack check; Oculus and 26.1 Iris now count too.
- Blocks had no map colour, so vanilla and Xaero's maps showed the ground under them.
- On Sable ships, smoke and steam particles without physics stuck inside blocks.
- Tints registered their reload listener more than once.
- Player-rider poses turned about the camera instead of the viewer's eye, throwing riders across the sky in third
  person.
- Under a shader pack on 1.20.1 and 1.21.1, textured sky parts (suns, planets, skyboxes) were hidden by the pack's sky.
- JEI click-area hints printed over a screen's own tooltip.

## 1.0.4

### Added
- `Protection`: land-protection mods register a provider that can refuse block changes and entity harm from explosions,
  spreading effects and hazards, per chunk or per position; `Explosions` and mob griefing ask it on every node.
- GameTests: `GameTestHelpers.detachedServerPlayer` (a player that never joined, so other mods' login handlers stay
  quiet) and `setOp`.
- Computer components: `ComputerComponent`, `@ComputerMethod`, `ComputerPorts` and `Computers.expose` describe one
  component per block without naming a computer mod. They are served as CC: Tweaked peripherals on every node and as
  OpenComputers: Rebooted components on 1.21.1 NeoForge (cables, cases and Adapters).
- `Hud.addCameraOverlay`: fullscreen helmet and camera overlays drawn under the hotbar and crosshair on every node.
- `Damage.NO_KNOCKBACK`: damage types with no attacker that must not knock the victim in a random direction (1.20.5+).

### Fixed
- A 1.20.1 Forge server with Canary, or any mod that overwrites `processPendingLoads` privately, failed at "Preparing
  level".

### Changed
- `PeripheralPorts` is now `ComputerPorts`.

## 1.0.3

Use GemRender 0.1.20.

### Added
- World facades for dimension mods: teleports that keep rotation (`Teleports`), a level's own weather (`Weathers`) and
  time of day (`TimeOfDay`), live bed, respawn and burning rules (`WorldAttributes`, `Respawns`), portal creation
  (`Portals`), water evaporation by position (`Evaporation`), fishing loot categories (`FishingLoot`) and light queries
  (`LightLevels`).
- Entity and death hooks: callbacks after each server entity tick (`EntityTicks`), death vetoes that run before drops
  (`Deaths`), entity removal and the initial state sent to a new tracker (`Tracking`).
- Integer opening data for menus whose layout depends on server state.
- `Wearable`: a non-armour item worn in an armour slot, taken by shift-click, mobs and the armour slot.
- `Remainders`: crafting leftovers for another mod's items.
- Grouped and resource-backed item models on the legacy nodes (`GroupedModels`, `UnbakedModels`), item-model aliases
  (`ItemModels`) and particle, HUD and sky registration seams.
- `GuiDraw.aboveSlots` and `GuiDraw.tooltipStratum`: overlays and hand-drawn tooltip panels sit above a menu's slot items
  on every node.
- `gui.TextSearch`: search bars match through Just Enough Characters (pinyin) when it is installed.
- `Subtypes.listed`: variants shown apart in JEI and REI that all match one recipe, like a 1.7 wildcard output.
- Development harness: matching client and integrated-server tick rates, and screenshots that wait for a finished frame.

### Fixed
- 1.21.1 hung on world exit while terrain was still generating.
- Held weapons left camera space under an Iris shader pack on 26.1.
- Mirrored Gem parts were culled, so offhand gun models were inside out.
- Wind charges ran block removal hooks meant for real explosions.
- Loot `set_count` on 1.20.1 clamped to the stack size (`golemcore:set_count`); integer count ranges keep their counts.
- Chest loot rolls that came out empty were kept on Fabric.
- GemRender lighting sampled the wrong lightmap texel when instance and embedded light were combined.
- Loaded-chunk queries blocked while generation was pending.
- Recipe-table replacements were lost before the recipe manager reloaded.
- Recipe-viewer queries ignored hidden categories.
- `CompatFallingEntity` lost the carried block, fall time and drop flags on save.
- Water-physics fluids did not put out burning entities on Fabric; creative-tab insertions lost their position on older
  nodes; armour model selection, before-chat overlays and container dragging differed between nodes.

### Changed
- Dev runs use GemRender 0.1.20.
- `BlockChanges` no longer needs a mixin.

## 1.0.2

### Added
- Item data on scripted recipe outputs: `ItemPatch` (components from 1.20.5, NBT on 1.20.1) and
  `RecipeFields.ItemOut.data`, filled by both KubeJS adapters, so a scripted output such as a vehicle crate keeps its data.
- Facades for configurable data: the `golemcore:looting` loot condition and `LootFunctions`, dynamic data maps
  (`DataMaps.dynamic`), `BlockChanges`, and item use and click hooks (`ItemUses`, `ItemClicks`) that also reach vanilla items.
- Item automation on faces (`ItemExposure.exposeAutomation`): a face query gets a hopper's access, so Refined Storage
  importers, AE2 buses and item pipes can reach a mod's machines on NeoForge and Forge.
- `ItemExposure.FaceView`: a multiblock part lists every slot but moves only its own, so Holo Inventory does not count
  items twice.
- `ItemStacks.fitsInContainerItem` (nothing that carries items goes into a container item) and carried-data helpers
  (`setCarriedLong`, `carriedLong`, `removeCarried`, `isPlain`) for 1.7-style stack locks.
- `world.OrderedShape`: a voxel shape that picks its first box in declaration order, with no access widening.
- Recipe viewer tab-order queries for JEI and REI.

### Fixed
- Gem machines were invisible under a shader pack on 26.1 with GemRender; `GemBER` draws them while a pack is in use.
- World fluid blocks (`FluidBlock`) are `LiquidBlock`s, so Voxy can bake them instead of crashing; vanilla fluid ticks
  and lava mixing stay off.
- EMI hid every `CompatCustomRecipe`; it is a plain `CraftingRecipe` now and `ComponentShapedRecipe` reports its grid size
  below 26.1.
- First-person items under an Iris shader pack below 26.1 were drawn off screen (`HandSpace`).
- Legacy item models keep a gun's base model below 1.21.4; player skin layers on `HumanoidPose`.
- GameTest helpers count Golem payloads exactly on Forge 1.20.1.

### Changed
- GemRender comes from CurseForge on every node; the 0.1.14 refmap reflection is gone (0.1.14 is refused).
- Release jars are named without the version prefix. GitHub releases also carry `<name>-dev.jar` (with the harness) and
  `golem-harness.jar` for addon developers; the harness spec moved to `gradle/mod/`.
- Pre-release build numbers restart at 1 for each version.

## 1.0.1

### Added
- AE2 support: autocrafting machines that pattern providers push whole jobs into (`autocraft.CraftingMachines`), blocks a
  storage bus reads as ME storage (`storage.ItemStores`), storage cell contents (`CellContents`) and a block click hook.
  Adapters for AE2 on 26.1 and 1.21.1 NeoForge and 1.20.1 Forge and Fabric.
- Dynamic lights facade (`client.DynamicLights`) for mod-supplied spot and point lights through GemRender 0.1.17+.
- Mo' Bends support: `BodyAnimations` lets a mod turn off its own crouch offsets for players Mo' Bends animates
  (1.20.1 Forge, 1.21.1 NeoForge).
- Sable: whole-structure assembly (`SableMoves.wholeStructures`), block masses by rule (`SubLevels.MassRule`), sub-level
  points, pushes and carried velocity (`SubLevels.intoSubLevels`, `push`, `accelerate`, `carriedVelocity`).
- `Disguises` chunk looks: blocks whose look depends on placement (paint, connections) are baked into the chunk mesh,
  with face overlays and keyed meshes from Gem geometry, instead of a block entity renderer.
- Block outline replacement (`BlockOutlines.replaceShape`) on each loader's outline event.
- Recipe viewers: hidden-ingredient lists (`ViewerPlugin.hidden`, honours JEI's "Show Hidden Ingredients") and a focus
  query.
- `BiomeModifiers.addFeatures` with an excluded biome set (used for TerraFirmaCraft worlds).
- Read-only item view on NeoForge's item capability (for Holo Inventory and similar).
- `CompatScreen.menuBackground()` to skip the blur and darkening behind a screen.
- Harness: crosshair target in the `player` query, JEI focus counts, a view-bobbing option, and `gradlew` on Linux and macOS.

### Fixed
- 1.20.1 Forge dedicated servers dropped every Golem payload (wrong channel name).
- `GemBER` culled machines on Sable sub-levels by their grid position.
- GemRender 0.1.14 view bobbing and its 1.20.1 refmap; GemRender workarounds are now gated on the GemRender version.
- `CarriedBlock` drops read the block entity from the loot context (a player break on 1.20.1 removed it first).
- Dev runs of mods built on Golem Core load the vendored GemRender on 26.1 Fabric with no setup of their own.

### Changed
- GemRender 0.1.18 (fixes 0.1.17's 1.20.1 Forge + Embeddium crash).

## 1.0.0

Initial release
