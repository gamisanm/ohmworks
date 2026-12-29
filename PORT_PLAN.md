# Ohmworks 1.20.1 port plan

Source: `../voltworks` (Ohmworks 1.21.0 for 1.12.2, package `mods.ohmworks`, 161 Java files, ~23k lines).
Target: Minecraft 1.20.1, Forge 47.4.x, official Mojang mappings, Java 17. Mod id `ohmworks`, version 2.0.0.

## User decisions (2026-12-27)
- Loader: Forge (should also run on NeoForge 1.20.1).
- One release when everything is ported (no per-era betas).
- Energy: Forge Energy (FE) everywhere. Voltage classes stay, as transfer-rate tiers of cables and machines. Balance: 1 EU = 4 FE (the old converter rate), so every EU number is multiplied by 4. The EU<->FE converter block is dropped.
- Compatibility: JEI, Jade (replaces Hwyla), AE2, Mekanism, KubeJS, CraftTweaker.

## Architecture changes
| 1.12.2 | 1.20.1 |
|---|---|
| static Block fields + RegistryEvent | DeferredRegister (blocks, items, block entities, menus, fluids, fluid types, recipe types/serializers, sounds, creative tab, loot modifiers) |
| metadata / IBlockState props | BlockState properties (FACING, ACTIVE, FORMED) |
| TileEntity + ITickable | BlockEntity + BlockEntityTicker |
| Container/GuiContainer + IGuiHandler | AbstractContainerMenu/MenuType + AbstractContainerScreen, ContainerData sync, SimpleChannel packets |
| EU EnergyNet | FE (`IEnergyStorage` capability). Our own cable network keeps losses, shocks, fuses, class limits; endpoints talk FE to any mod |
| JSON machine recipes in config/ohmworks/recipes | Vanilla `RecipeType`s + serializers in data/ohmworks/recipes (datapacks replace the config folder; KubeJS/CraftTweaker work on recipe types natively) |
| OreDictionary | item/block tags (`forge:ingots/copper`, ...) |
| worldgen in code | configured/placed features + biome modifiers (ores); custom Features for deposits and oil lakes |
| Fluid registry | FluidType + ForgeFlowingFluid; gases as fluids with a gaseous FluidType |
| lang .lang | lang .json |
| loot = drop self in code | loot tables for every block (generated) |
| Hwyla | Jade |
| GUI self test in client | GameTests (`runGameTestServer`, headless, no EULA prompt) |
| Copper ore/ingot from the mod | vanilla copper (ore, raw, ingot); the mod keeps its other metals |

## Assets
The 1.12.2 generator (`../voltworks/tools/gen_assets.py`) stays the one source. `tools/port_assets.py` converts its output
into 1.20.1 resources: lang json, forge tags, loot tables, mineable tags, recipes (crafting + machine recipe JSON),
advancements, models, blockstates, deepslate ores, materials.json (copper ingot/block moved to vanilla), sounds, handbook.
Rerun it after any change in voltworks. `tools/port_report.txt` lists texts that still mention EU (to rewrite by hand).

## Code port tools (run with voltworks/tools/.venv python -I)
- `tools/port_java.py`: first pass, copies 1.12 sources and renames imports/classes (done; never rerun with --force).
- `tools/fix_pass.py`: second pass, in place, idempotent: API renames, translation keys, capabilities
  (1.12 override becomes `capability()` returning T or null, `Caps.get` for callers, LazyOptional forwarder in classes
  that extend BlockEntity), ticking (`Ticking` + one ticker in BlockMachine.Ticks), NBT (load/saveAdditional), fluids
  (FluidAction, getAmount). Files rewritten by hand are in its KEEP set.
- `tools/tile_ctors.py`: gives block entity constructors (BlockPos pos, BlockState state); classes extending
  BlockEntity pass `ModContent.typeFor(state)`.

## Decisions made while porting
- Internal energy numbers stay the 1.12 ones; everything shown to players and other mods is FE = units × 4
  (`ModSettings.FE_PER_UNIT`). Recipe JSON energy is FE; the loader divides by 4.
- Copper ore/ingot/block are vanilla's; our other ores get deepslate variants.
- Fluids: all under `ohmworks:` (no shared names as in 1.12); gases have no block; crude oil and chemical waste have
  blocks and buckets. Other mods should see them through `forge:` fluid tags (to add in stage 9).
- Old world migration (Migration.java), the EU/FE converter, GuiHandler and Hwyla are dropped.
- One menu type `ohmworks:machine` for every machine (`gui/Menus`), data sent as 16-bit halves through DataSlots.
- Machine recipes are datapack recipes `data/ohmworks/recipes/machines/<machine>/<id>.json` of type `ohmworks:<machine>`;
  `RecipeLoader` fills the RecipeMaps on server start, datapack sync and the client's RecipesUpdatedEvent. The 1.12
  config/ohmworks/recipes override folder is dropped: datapacks, KubeJS and CraftTweaker replace it.
- Circuits keep their number in NBT "Number" (no metadata). Creative tab variants come from `item/TabFiller`.
- Worldgen is one feature `ohmworks:ores` (veins, deposits, oil lakes) added to every overworld biome by a biome
  modifier; 1.12 heights map as y' = 1.5y - 60, so deep ores sit in deepslate. Our copper veins are dropped.
- Saved data lives on the overworld. Tower chunk loading uses ForgeChunkManager with `TileTower.validate`.
- GUI code keeps its 1.12 shape over `gui/LegacyScreen` + `LegacyFont` (GuiGraphics underneath); the old fast TESRs
  draw through `client/FastRenderer` + `LegacyBuffer` (cutout layer; the river wheel's water in the translucent one,
  tower arcs in the lightning layer). The formed-casing model is `client/ConnectedModel` (ModelData, sprites baked
  lazily). Handbook: old-name handbook migration dropped.
- JEI and Mekanism-gas/CraftTweaker sources wait in `pending/` until their dependencies are added (stage 18);
  `compat/Compat` returns nothing for Mekanism until then.

## Status
Legend: [ ] todo, [~] in progress, [x] done

- [x] 0. Template builds (Forge MDK 47.4.32). Build with ./gw.sh (drive O:, see the script)
- [x] 1. Core: mod class, registries, creative tab, config (ForgeConfigSpec), materials, simple blocks/items, tags, loot
  (written: Ohmworks, ModContent, ModSettings, ModSounds, material/*, ModFluids, Tanks, TileEnergy, BlockMachine,
  ContainerMachine, Menus; the rest compiles down from about 1440 errors)
- [x] 2. Energy: FE storage, cable network with classes, losses, shocks, fuses; generators, batteries, transformers
- [x] 3. Machine framework: BlockMachine, machine BlockEntity base, processor, menus/screens, upgrades, wear/parts
- [x] 4. Recipes: recipe types and serializers, all machine recipes as data, smelting
- [x] 5. Multiblocks: Pattern, hatches/ports, holograms
- [x] 6. Workshop: steam, shafts, belts, shaft machines, dynamo, crucible
- [x] 7. Shop: induction furnace, dies, distribution boards, cables shock
- [x] 8. Substation, power lines (pylons, masts, line wire), heat model
- [x] 9. Fluids and gases, pipes, tanks, oil (derrick, column, cracker), chemistry, plastics, waste/contamination
- [x] 10. Power plant: HP boiler, turbines, hydro, dam, reactor, exchanger, cooling tower, pumped storage, clean room
- [x] 11. Grid: superconductors, cryo, storages, dispatcher, controller
- [x] 12. Resonance tower and receivers
- [x] 13. Worldgen: ores, deposits + seismic scanner, oil lakes/fields; mining (quarry, ore drill)
- [x] 14. Logistics: conveyors, transfer arm, sorter
- [x] 15. Farming: greenhouse, hydroponics, fertilizer
- [x] 16. Tools and protection: electric tools, battery pack, suit, radiation, hazards
- [x] 17. Handbook GUI, hologram, advancements, sounds, rendering (TESR/BER)
  - 2026-12-27: whole mod compiles; game test server and client start clean (no model/texture warnings);
    worldgen runs. Not yet looked at in a world by eye: machine screens, renderers, handbook, hologram.
- [x] 18. Compat: JEI 15.20, Jade 11.13, Mekanism 10.4 gases, KubeJS, CraftTweaker (all in the dev run)
  - FE everywhere: machines take FE where they take energy, sources/batteries give it; our cable nets feed
    FE blocks of other mods; chargeable items have FE (batteries give, tools only take). 4 FE = 1 unit.
  - KubeJS (event.custom / event.remove) and CraftTweaker (addJsonRecipe / removeByName) work on our recipe
    types with no code of ours; tested by run/kubejs/server_scripts/ohmworks_test.js and run/scripts/ohmworks_test.zs.
    The 1.12 ZenScript classes (CraftTweakerMachines) are dropped.
  - AE2: nothing needed (Forge item/fluid/FE capabilities; AE2 crusher recipes have mod_loaded conditions). Untested.
  - Dev run: mixins of KubeJS need build/mixin/srg-to-mcp.srg (tools/srg_to_mcp.py from the slime launcher's
    mcp-srg.srg; see runs in build.gradle). JEI 15.2x+ needs mezz_config, so 15.20.0.129.
- [x] 19. GameTests for every system; release build; docs
  - mods/ohmworks/test (left out of the jar with data/ohmworks/structures/test): 72 required tests: recipes load, recipe energy units,
    FE in/out, item FE, FE through an energy input hatch, cable net, electric furnace smelting, generator on coal,
    transformer step down/up and overvoltage wear, boiler steam, fluid pipe from a water source, steam engine ->
    shaft hatch -> shaft -> millstone, conveyor, ores in overworld biomes (not nether), power line between two
    pylons, resonance tower feeding a machine without cable, greenhouse harvest, drill charge/cost, chainsaw
    felling a tree (Forge FakePlayer), every simple electric
    machine runs a recipe, every multiblock forms, Mekanism gases, KubeJS, CraftTweaker.
    Run: ./gw.sh runGameTestServer (rm -rf run/world first). Tests must not let water run off: the test spaces touch.
  - The test server has no sky light: solarDaylight is optional (fails there; check in a world), and the greenhouse
    test puts glowstone over the bed so the wheat does not fall off. helper.relativePos is not reliable: use
    absolute level.setBlock for positions a block entity hands out.
  - Fixed by these tests: fluid pipes did not take source blocks (Forge 1.20 FluidUtil no longer wraps liquid
    blocks: TileFluidPipe.blockSource); water and lava washed away thin blocks (pipes, cables, belts) - metal(),
    stone() and cable() properties now forceSolidOn, as 1.12 materials were; energy input/output hatches had no FE
    (TilePort hands out the controller's FE view); "energy" in recipe JSON was divided by 4 for shaft and heat
    machines too (now FE only for electric machines, RU/heat as is).
  - Furnace recipes come from mods/ohmworks/test/SmeltingData (./gw.sh runData; the run writes and then hangs,
    stop it) into src/generated/resources.
  - Release jar (./gw.sh build) checked: no test classes or test structures in it.
  - docs/PACK_MAKERS.md: FE, recipe JSON keys and types, KubeJS/CraftTweaker, tags, Mekanism gases, config.
  - In-world check by the user, 2026-12-27, in the CurseForge instance "Ohmworks 1.20.1 Test" (JEI 15.75,
    Jade, Mekanism): everything works.
  - Left: AE2 untested (no code needed). The 2.0.0 release is uploaded by the user.
