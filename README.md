[CurseForge](https://www.curseforge.com/minecraft/mc-mods/ohmworks) · [Русская версия](README.ru.md) · [Changelog](CHANGELOG.md)

# Ohmworks

**Build a power grid, from a steam boiler and a spinning shaft to a tower that sends power through the air, even into the Nether and the End.**

Ohmworks is a standalone industrial tech mod for Minecraft 1.12.2 (Forge). It has its own energy (EU), five **voltage classes (I–V)**, 64 machines, multiblock power stations, real ore deposits, oil and plastics, farming, logistics, and a final goal to work towards. It needs no other mods.

> **Minecraft 1.20.1 (Forge):** the 1.20.1 version (2.x) is in the [`1.20.1` branch](https://github.com/gamisanm/ohmworks/tree/1.20.1). This branch (`main`) is the 1.12.2 version.

Every stage has a reason to exist. Small generators stop being enough, so you build stations. Stations are far from your factory, so you string up power lines. The grid grows past what one substation can handle, so you balance load and heat. At the end, you cut the cables entirely.

---

## Progression by era

### 1. Workshop: steam and shafts
- A **steam boiler** and a multiblock **steam engine** turn shafts. Gearboxes and leather belts carry the rotation.
- Shaft machines: millstones, crank press, lathe, mechanical hammer. If you add more machines than the steam can drive, the whole line slows down.
- A **dynamo** turns rotation into your first class I electricity. A **crucible furnace** makes your first steel.

### 2. Shop: classes I and II
- Processing machines, vacuum tubes made in two steps, a drawing mill with steel and diamond dies, and an induction furnace for tungsten, chrome and nichrome.
- **Distribution boards** with fuses: a fuse burns out, not the machines behind it.
- **Bare cables shock you** when they carry current. Insulate them with rubber, or coat them in place with bitumen.

### 3. Substation: class III
- A multiblock **substation** with a transformer core, oil-filled radiators and a **heat model**. It heats up with load, and how fast it cools depends on the biome's air temperature. If it overheats, it throttles and then trips.
- **Power lines** on pylons and tall lattice masts, with spans of up to 96 blocks. Losses depend on voltage class.
- New ores, a chemical reactor, an electrolytic bath, porcelain insulators, asphalt roads.

### 4. Power station: class IV
- Each station type has its own conditions: a **high-pressure boiler** with a **steam turbine**, a **hydro turbine** behind a dam, a **river dam** across a real river, and a **nuclear reactor** that heats up but never explodes.
- Turbines spin up and down gradually. Optional upgrades: a sodium heat exchanger, a cooling tower, pumped storage.
- **Microchips** made in a **clean room**, where dust lowers your yield and the filters clog over time.

### 5. Grid: class V
- **Superconducting cable** with zero loss. A **cryogenic plant** liquefies air into liquid nitrogen and oxygen.
- **Battery arrays** (40 M EU) and a **superconducting store** (1 billion EU, cooled by liquid nitrogen).
- A **dispatch center** with priorities: when storage runs low, it switches off minor consumers first, then normal ones. It also draws a live graph of your grid.

### Finale: the resonance tower
- An 11-block tower built from the products of every era. Charge it with 100 M EU and feed it liquid nitrogen, and it **resonates**.
- While it resonates, every machine within 64 blocks is powered **without cables**. **Resonance receivers** take power anywhere, **including other dimensions**. Several towers form one network.
- If the nitrogen or the energy runs out, the field collapses and you have to charge the tower again from scratch.

---

## Side systems

- **Ore deposits and seismic survey**: large two-ore lenses 20–50 blocks wide, found with a seismic scanner. The **ore drill rig** works a deposit's deep reserve; the **quarry** digs a marked area down to bedrock.
- **Oil**: surface lakes and deep oil fields, an **oil derrick**, a five-tray **distillation column**, a cracker, and a diesel generator.
- **Plastics**: polyethylene, PVC, epoxy and fluoroplastic chains; an **extruder** and an **injection molder**; colored plastic panels, polycarbonate glass, and plastic spare parts.
- **Chemical waste**: neutralize it, or pour it out and deal with **poisoned soil**. Clean it up with sorbent or a remediation station.
- **Smoke capture**: a flue scrubber on a chimney catches soot and sulfur, and both have uses.
- **Renewables**: solar panels that follow the sun, the weather and settling dust; wind; river turbines; hydrogen storage with an electrolyzer, a gas holder and a fuel cell.
- **Farming**: ammonia, nitrogen fertilizer, a multiblock **greenhouse** that harvests and replants, and hydroponics.
- **Logistics**: conveyor belts, transfer arms, sorters with filters, and a **controller** ("if a sensor reads X, stop a machine or send a redstone signal").
- **Electric tools and protection**: drills with a 3×3 mode, an advanced titanium drill, a chainsaw that fells a whole tree, a battery pack that charges the tools you carry, and a protective suit against cable shocks, chemical poisoning and radiation from working reactors.
- **Wear and parts**: machines wear out their windings, drives, heaters and other parts. Replace them by hand or with a repair manipulator. Better alloys and plastic parts last longer.
- **Nothing explodes**: overloads burn a winding or a cable, not your base.

## Help in the game

- **Engineer's handbook** (new players get one; book + copper ingot to craft): chapters for each era, a page for every machine with its crafting grid and **multiblock layer by layer**, processing chains, and search. Pages are built from the game's real recipes, so changes from config files or CraftTweaker show up too.
- **Hologram** of any multiblock: Shift + right-click its controller with an empty hand.
- Advancement tab with the main build of each era. English and Russian translations.
- Machine sounds with subtitles, made for the mod; volume is adjustable in the config.

---

## Compatibility (all optional)

| Mod | What works |
|---|---|
| **JEI** | Recipes for every machine, plus a "Multiblock structures" category |
| **Applied Energistics 2** | Storage buses take outputs; interfaces and export buses fill inputs; fluid storage buses take fluids and gases. The crusher grinds AE2 certus and fluix into AE2 dusts |
| **Mekanism** | Logistical transporters, mechanical pipes and pressurized tubes connect. Every gas of the mod is also a Mekanism gas |
| **Hwyla** | Shows energy, progress, tanks, the most worn part and solar panel dust |
| **CraftTweaker** | Add, remove or replace machine recipes with `mods.ohmworks.Machines` |
| **Forge Energy** | An energy converter links EU and FE in both directions (1 EU = 4 FE, configurable) |

No dependencies are required.

---

## FAQ

**Which Minecraft version?** 1.12.2 with Forge. No other versions are planned right now.

**Does it need other mods?** No. JEI is strongly recommended so you can see recipes.

**Does it work on a server?** The mod is built for client and server, but **a dedicated server has not been tested yet**. Please report any problems you find in the issues here.

**Can I use it in a modpack?** Yes. You are welcome to include Ohmworks in any modpack.

**Is it balanced against other tech mods?** Ohmworks is designed as a complete progression of its own. Machines from other mods can be powered through the FE converter. Recipes can be changed in the config files or with CraftTweaker.

**Can I turn off cable shocks, waste spreading or wear?** Yes: `cableShock`, `wasteSpreads` and `workWear` in the config. Many other values (deposits, oil fields, sounds, tower radius) are configurable too.

---

## Bug reports

Please open an issue here on GitHub. Include the mod version, the list of other mods, and the crash report or `latest.log` if there is one.

## Building from source

```
./gradlew build
```

The jar appears in `build/libs/ohmworks-<version>.jar` (use this one, not `-dev` or `-sources`). The build uses RetroFuturaGradle and targets Java 8; Gradle downloads the toolchain it needs. `tools/` holds the Python scripts that generate textures, sounds, recipes, language files and the handbook (`tools/gen_assets.py`).

## License

All Rights Reserved, see [LICENSE](LICENSE). The source is public so you can read it, learn from it and report bugs. You may include Ohmworks in any modpack.

Made by gamisanm. The mod was developed with the help of AI tools: parts of the code and some item textures.
