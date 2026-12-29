# Ohmworks for pack makers (Minecraft 1.20.1, Forge)

## Energy

- Ohmworks machines run on Forge Energy (FE). Machines take FE from any side that takes energy. Generators,
  batteries and energy output hatches give FE to other mods' cables and machines.
- Ohmworks cables carry FE straight into other mods' machines. A pylon line does the same.
- Inside the mod, 4 FE make 1 unit. Every number the player sees (tooltips, JEI, Jade, the handbook) is already in FE.
- Voltage classes I–V still apply on Ohmworks cables. FE coming from another mod has no class and is always
  accepted.
- Multiblocks take FE through their energy input hatches and give FE through an energy output hatch.
- Batteries and battery packs take and give FE as items. Electric tools only take FE.

## Machine recipes

Every machine recipe is an ordinary datapack recipe in `data/<namespace>/recipes/...`:

```json
{
  "type": "ohmworks:electrolyzer",
  "ingredients": [{ "tag": "forge:dusts/salt", "count": 2 }],
  "results": [{ "item": "ohmworks:caustic_soda", "count": 1, "chance": 1.0 }],
  "fluid_ingredients": [{ "fluid": "minecraft:water", "amount": 1000 }],
  "fluid_results": [
    { "fluid": "ohmworks:chlorine", "amount": 500 },
    { "fluid": "ohmworks:hydrogen", "amount": 500 }
  ],
  "time": 400,
  "energy": 120,
  "tier": 1,
  "circuit": 0
}
```

| Key | Meaning | Default |
|---|---|---|
| `ingredients` | Items in, each with an `item` or a `tag`, and a `count` | none |
| `results` | Items out. `chance` is from 0 to 1 | `chance` 1 |
| `fluid_ingredients`, `fluid_results` | Fluids in and out, in mB. Gases are fluids too | none |
| `time` | Ticks per run | 200 |
| `energy` | Per tick: FE for electric machines; RU for shaft machines; heat for the crucible | the machine's own value |
| `tier` | Lowest voltage class that runs it: 1 = I … 5 = V. A machine on a higher class runs several at once | 1 |
| `circuit` | Number of the programmed circuit (or mold) that must be in the circuit slot; 0 means none | 0 |

A recipe needs at least one input and one output. If a recipe asks for more slots or tanks than its machine has,
the game logs an error and skips that recipe.

### Recipe types

The slot counts are the most each recipe may use.

| Type `ohmworks:...` | Items in / out | Fluids in / out | Energy unit |
|---|---|---|---|
| `crusher`, `press`, `bender`, `vacuum_pump` | 1 / 1 | – | FE |
| `wire_mill` (circuit slot also takes dies) | 1 / 1 | – | FE |
| `ore_washer` | 1 / 2 | 1 / 0 | FE |
| `centrifuge`, `cutter` | 1 / 2 | – | FE |
| `alloy_smelter`, `induction_furnace` | 2 / 1 | – | FE |
| `electrolyzer` | 1 / 1 | 1 / 2 | FE |
| `blast_furnace`, `electrolytic_bath`, `photolithograph` | 2 / 1 | 1 / 0 | FE |
| `mixer` | 4 / 1 | 1 / 0 | FE |
| `caster` (molds) | 1 / 1 | – | FE |
| `extruder`, `injection_molder` (molds) | 2 / 1 | – | FE |
| `assembler` | 6 / 1 | – | FE |
| `refinery` (circuits) | 1 / 2 | 1 / 1 | FE |
| `distillation_column` | 0 / 0 | 1 / 5 | FE |
| `cracker` | 0 / 0 | 2 / 2 | FE |
| `polymerizer`, `chemical_reactor` | 2 / 2 | 2 / 2 | FE |
| `hydroponics` | 2 / 3 | 1 / 0 | FE |
| `millstone`, `lathe` | 1 / 2 | – | RU |
| `power_hammer` | 1 / 1 | – | RU |
| `crank_press` (circuits) | 1 / 1 | 0 / 1 | RU |
| `crucible` (burns fuel) | 2 / 1 | – | heat |

The electric furnace has no recipe type of its own: it uses the game's smelting recipes.

### The mod's own recipes

The mod's own recipes have ids of the form `ohmworks:machines/<machine>/<name>`, for example
`ohmworks:machines/crusher/gravel`. A datapack can override a recipe under the same id, or remove it.

### KubeJS

```js
ServerEvents.recipes(event => {
  event.custom({
    type: 'ohmworks:crusher',
    ingredients: [{ item: 'minecraft:diamond', count: 1 }],
    results: [{ item: 'minecraft:emerald', count: 2 }],
    time: 100
  }).id('mypack:diamond_to_emerald')
  event.remove({ id: 'ohmworks:machines/crusher/gravel' })
})
```

### CraftTweaker

```zenscript
<recipetype:ohmworks:crusher>.addJsonRecipe("diamond_to_emerald", {
    type: "ohmworks:crusher",
    ingredients: [{item: "minecraft:diamond", count: 1}],
    results: [{item: "minecraft:emerald", count: 2}],
    time: 100
});
<recipetype:ohmworks:crusher>.removeByName("ohmworks:machines/crusher/cobblestone");
```

JEI shows recipes added or removed this way after a reload.

## Tags

- Ohmworks uses the usual Forge tags for its own materials, for example `forge:ores/tin`, `forge:ingots/tin`,
  `forge:dusts/copper`. Other mods' metals with the same tags work in Ohmworks recipes.
- Every fluid has a Forge tag: `forge:<fluid>`, for example `forge:crude_oil`.

## Mekanism

With Mekanism installed, Ohmworks gases move as Mekanism gases: they flow through its pressurized tubes and into its tanks.

- Hydrogen, oxygen, chlorine, steam and ethylene are Mekanism's own gases. Ohmworks ethylene is Mekanism's ethene.
- The other Ohmworks gases, such as `ohmworks:ammonia`, are registered as new Mekanism gases.

## Configuration

The config file `config/ohmworks.toml` (common, one per game or server) holds the balance settings, among them:

- `machineWear`: whether machines wear out and break when fed a higher voltage class. When false, they only
  refuse it.
- `towerRange`: how far a resonance tower feeds machines without cables.
