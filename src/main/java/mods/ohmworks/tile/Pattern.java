package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import mods.ohmworks.ModContent;
import mods.ohmworks.block.BlockMachine;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/**
 * The shape of a multiblock, as layers from the bottom up. Each layer lists its rows from the front (the controller's
 * side) to the back, and each row its blocks from left to right as seen standing in front of the controller.
 *
 * <ul>
 * <li>{@code C} the controller</li>
 * <li>{@code #} a casing, or any hatch or port in its place</li>
 * <li>{@code c} a casing, and only a casing</li>
 * <li>{@code A} empty space</li>
 * <li>{@code M} a chimney, with open air above it</li>
 * <li>a letter given with {@link #with}: that block, such as the coils of the induction furnace</li>
 * <li>a space: anything</li>
 * </ul>
 */
public final class Pattern {

    public static final char CONTROLLER = 'C', CASING = '#', CASING_ONLY = 'c', AIR = 'A', CHIMNEY = 'M';

    public final Block casing;
    /** Blocks other than the casing, by their letter in the layers. */
    public final java.util.Map<Character, Block> extras = new java.util.LinkedHashMap<>();
    private final String[][] layers;
    private final int controllerLayer, controllerRow, controllerColumn;

    public Pattern(Block casing, String[]... layers) {
        this.casing = casing;
        this.layers = layers;
        int found = 0, cl = 0, cr = 0, cc = 0;
        for (int l = 0; l < layers.length; l++) {
            for (int r = 0; r < layers[l].length; r++) {
                for (int c = 0; c < layers[l][r].length(); c++) {
                    if (layers[l][r].charAt(c) == CONTROLLER) {
                        found++;
                        cl = l;
                        cr = r;
                        cc = c;
                    }
                }
            }
        }
        if (found != 1) {
            throw new IllegalArgumentException("A pattern needs exactly one controller");
        }
        controllerLayer = cl;
        controllerRow = cr;
        controllerColumn = cc;
    }

    /** Lets a letter in the layers stand for a block of its own. */
    public Pattern with(char kind, Block block) {
        extras.put(kind, block);
        return this;
    }

    public int height() {
        return layers.length;
    }

    /** The layers, bottom first, for drawing. */
    public String[] layer(int index) {
        return layers[index].clone();
    }

    /** How many blocks of a kind the structure has. */
    public int count(char kind) {
        int count = 0;
        for (String[] layer : layers) {
            for (String row : layer) {
                for (int c = 0; c < row.length(); c++) {
                    count += row.charAt(c) == kind ? 1 : 0;
                }
            }
        }
        return count;
    }

    public static final class Entry {
        public final BlockPos pos;
        public final char kind;

        Entry(BlockPos pos, char kind) {
            this.pos = pos;
            this.kind = kind;
        }
    }

    /** Every block of the structure in the level, for a controller at {@code controller} facing {@code front}. */
    public List<Entry> place(BlockPos controller, Direction front) {
        if (front.getAxis() == Direction.Axis.Y) {
            return Collections.emptyList();
        }
        Direction back = front.getOpposite();
        Direction right = front.getCounterClockWise(); // the right hand of someone looking at the front
        List<Entry> entries = new ArrayList<>();
        for (int l = 0; l < layers.length; l++) {
            for (int r = 0; r < layers[l].length; r++) {
                String row = layers[l][r];
                for (int c = 0; c < row.length(); c++) {
                    char kind = row.charAt(c);
                    if (kind != ' ') {
                        entries.add(new Entry(controller.above(l - controllerLayer).relative(back, r - controllerRow)
                                .relative(right, c - controllerColumn), kind));
                    }
                }
            }
        }
        return entries;
    }

    public List<Entry> place(BlockPos controller, BlockState state) {
        return place(controller, state.getValue(BlockMachine.FACING));
    }

    /** What belongs at a spot of this kind, for drawing a preview. */
    public BlockState expected(char kind) {
        switch (kind) {
            case CASING:
            case CASING_ONLY:
                return casing.defaultBlockState();
            case CHIMNEY:
                return ModContent.CHIMNEY.defaultBlockState();
            default:
                Block extra = extras.get(kind);
                return extra != null ? extra.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
    }

    // ------------------------------------------------------------------ the multiblocks

    /** A tower four high with a hot core two blocks tall and a chimney on top. */
    public static Pattern blastFurnace() {
        return new Pattern(ModContent.HEAT_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                new String[] {"###", "#A#", "###"},
                new String[] {"###", "#M#", "###"});
    }

    /** A long solid housing, three wide, two high and four deep. */
    public static Pattern industrialCrusher() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "###", "###", "###"});
    }

    /** A hollow cube: the old shape. */
    public static Pattern industrialFurnace() {
        return new Pattern(ModContent.HEAT_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                new String[] {"###", "###", "###"});
    }

    /** The steam engine: a long bronze housing, three wide, two high and four deep, hollow for the cylinder. */
    public static Pattern steamEngine() {
        return new Pattern(ModContent.BRONZE_CASING,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "#A#", "#A#", "###"});
    }

    /** The crucible furnace: firebrick around an open crucible, a chimney standing over it. */
    public static Pattern crucible() {
        return new Pattern(ModContent.FIREBRICK_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                new String[] {"   ", " M ", "   "});
    }

    /** The induction furnace: a ring of coils around a hot core, between a steel floor and roof. */
    public static Pattern inductionFurnace() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"#C#", "###", "###"},
                new String[] {"KKK", "KAK", "KKK"},
                new String[] {"###", "###", "###"}).with('K', ModContent.INDUCTION_COIL);
    }

    /** The distribution board: a panel three wide and two high, with the board in the middle of its foot. */
    public static Pattern distributionBoard() {
        return new Pattern(ModContent.MACHINE_CASING,
                new String[] {"#C#"},
                new String[] {"###"});
    }

    /** The substation: oil-filled transformer cores down the middle, radiators on both sides, steel above and below. */
    public static Pattern substation() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"#C#", "###", "###"},
                new String[] {"RTR", "RTR", "RTR"},
                new String[] {"###", "###", "###"}).with('T', ModContent.TRANSFORMER_CORE).with('R', ModContent.RADIATOR);
    }

    /** The high-pressure boiler: a column of boiler tubes in heat-resistant casings, a chimney over it. */
    public static Pattern highPressureBoiler() {
        return new Pattern(ModContent.HEAT_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#B#", "###"},
                new String[] {"###", "#B#", "###"},
                new String[] {"   ", " M ", "   "}).with('B', ModContent.BOILER_TUBES);
    }

    /** The steam turbine: a turbine casing four deep around a rotor two blocks long. */
    public static Pattern steamTurbine() {
        return new Pattern(ModContent.TURBINE_CASING,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "#R#", "#R#", "###"},
                new String[] {"###", "###", "###", "###"}).with('R', ModContent.TURBINE_ROTOR);
    }

    /** The coke oven battery: a firebrick block three wide, two high and four deep, hollow for the ovens, a chimney at the back. */
    public static Pattern cokeOven() {
        return new Pattern(ModContent.FIREBRICK_CASING,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "#A#", "#A#", "###"},
                new String[] {"   ", "   ", "   ", " M "});
    }

    /** The large blast furnace: a heat casing stack six high around a shaft four high, a chimney for the top gas. */
    public static Pattern largeBlastFurnace() {
        String[] shaft = {"###", "#A#", "###"};
        return new Pattern(ModContent.HEAT_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                shaft, shaft, shaft,
                new String[] {"###", "#M#", "###"});
    }

    /** The oxygen converter: a steel vessel two deep inside, narrowing at the mouth, with a chimney for the fumes. */
    public static Pattern oxygenConverter() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                new String[] {"###", "#A#", "###"},
                new String[] {" # ", "#M#", " # "});
    }

    /** The arc furnace: a heat casing bath five by five, three by three inside, under a roof with a fume chimney. */
    public static Pattern arcFurnace() {
        return new Pattern(ModContent.HEAT_CASING,
                new String[] {"#####", "#####", "#####", "#####", "#####"},
                new String[] {"##C##", "#AAA#", "#AAA#", "#AAA#", "#####"},
                new String[] {"#####", "#####", "##M##", "#####", "#####"});
    }

    /** The continuous caster: a steel line three wide, two high and five deep, hollow down the middle for the strand. */
    public static Pattern continuousCaster() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"###", "###", "###", "###", "###"},
                new String[] {"#C#", "#A#", "#A#", "#A#", "###"});
    }

    /** The rolling mill: a steel line three wide, two high and six deep, with two open roll stands inside. */
    public static Pattern rollingMill() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"###", "###", "###", "###", "###", "###"},
                new String[] {"#C#", "#A#", "###", "#A#", "###", "###"});
    }

    /** The capacitor bank: a rack of capacitor cells three wide and two deep between a machine casing floor and roof. */
    public static Pattern capacitorBank() {
        return new Pattern(ModContent.MACHINE_CASING,
                new String[] {"#C#", "###"},
                new String[] {"KKK", "KKK"},
                new String[] {"###", "###"}).with('K', ModContent.CAPACITOR_CELL);
    }

    /**
     * The tokamak: a cryostat cube 5 by 5 by 5. In its middle layer the plasma runs round the central solenoid in a
     * ring of eight empty blocks, walled in by a ring of eight superconducting coils (the corners and the middles of
     * the sides) and eight breeding blanket modules between them; tungsten first wall lines the ring above and below,
     * and the solenoid stands three coils high through the middle. The controller sits in the front of the second
     * layer.
     */
    public static Pattern tokamak() {
        String[] full = {"#####", "#####", "#####", "#####", "#####"};
        return new Pattern(ModContent.CRYOSTAT_CASING,
                full,
                new String[] {"##C##", "#WWW#", "#WSW#", "#WWW#", "#####"},
                new String[] {"SBSBS", "BAAAB", "SASAS", "BAAAB", "SBSBS"},
                new String[] {"#####", "#WWW#", "#WSW#", "#WWW#", "#####"},
                full).with('S', ModContent.SUPERCONDUCTING_COIL).with('B', ModContent.BREEDING_BLANKET)
                .with('W', ModContent.FIRST_WALL);
    }

    /** The gas turbine: a turbine casing cube around one rotor, with a chimney over it for the exhaust. */
    public static Pattern gasTurbine() {
        return new Pattern(ModContent.TURBINE_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#R#", "###"},
                new String[] {"###", "#M#", "###"}).with('R', ModContent.TURBINE_ROTOR);
    }

    /** The flare stack: the controller at the foot, a lattice mast three high, a chimney open to the sky on top. */
    public static Pattern flareStack() {
        String[] mast = {"L"};
        return new Pattern(ModContent.STEEL_CASING, new String[] {"C"}, mast, mast, mast, new String[] {"M"})
                .with('L', ModContent.LATTICE_MAST);
    }

    /** The hydro turbine: a concrete cube around a water wheel; the water above its roof drives it. */
    public static Pattern hydroTurbine() {
        return new Pattern(ModContent.CONCRETE,
                new String[] {"#C#", "###", "###"},
                new String[] {"###", "#W#", "###"},
                new String[] {"###", "###", "###"}).with('W', ModContent.WATER_TURBINE);
    }

    /**
     * The river dam: a concrete wall seven wide across a river. Three water turbines inside, each with an intake open
     * to the reservoir at the back and an outlet open at the front (spaces: water or air), the controller over the
     * middle outlet, and a deck on top.
     */
    public static Pattern riverDam() {
        return new Pattern(ModContent.CONCRETE,
                new String[] {"#######", "#######", "#######"},
                new String[] {"# # # #", "#W#W#W#", "# # # #"},
                new String[] {"###C###", "#######", "#######"},
                new String[] {"#######", "#######", "#######"}).with('W', ModContent.WATER_TURBINE);
    }

    /** The reactor: a concrete shell around the core. */
    public static Pattern reactor() {
        return new Pattern(ModContent.CONCRETE,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#K#", "###"},
                new String[] {"###", "###", "###"}).with('K', ModContent.REACTOR_CORE);
    }

    /** The clean room: panels around an empty middle, a roof of filters. */
    public static Pattern cleanroom() {
        return new Pattern(ModContent.CLEANROOM_PANEL,
                new String[] {"#C#", "#A#", "###"},
                new String[] {"FFF", "FFF", "FFF"}).with('F', ModContent.CLEANROOM_FILTER);
    }

    /** The greenhouse: glass walls two high and a glass roof over a 5 by 5 bed, on a ring of machine casings. */
    public static Pattern greenhouse() {
        String[] ring = {"GGGGGGG", "G     G", "G     G", "G     G", "G     G", "G     G", "GGGGGGG"};
        return new Pattern(ModContent.MACHINE_CASING,
                new String[] {"###C###", "#     #", "#     #", "#     #", "#     #", "#     #", "#######"},
                ring, ring,
                new String[] {"GGGGGGG", "GGGGGGG", "GGGGGGG", "GGGGGGG", "GGGGGGG", "GGGGGGG", "GGGGGGG"})
                .with('G', net.minecraft.world.level.block.Blocks.GLASS);
    }

    /** The cryogenic plant: an insulated cryostat shell around a cold box two blocks tall. */
    public static Pattern cryogenicPlant() {
        return new Pattern(ModContent.CRYOSTAT_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#K#", "###"},
                new String[] {"###", "#K#", "###"},
                new String[] {"###", "###", "###"}).with('K', ModContent.COLD_BOX);
    }

    /** The battery array: four battery modules in two stacks between steel walls. */
    public static Pattern batteryArray() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "#B#", "#B#", "###"},
                new String[] {"###", "#B#", "#B#", "###"},
                new String[] {"###", "###", "###", "###"}).with('B', ModContent.BATTERY_MODULE);
    }

    /** The superconducting store: a ring of eight coils round an empty middle, inside a cryostat 5 by 5. */
    public static Pattern superconductingStore() {
        return new Pattern(ModContent.CRYOSTAT_CASING,
                new String[] {"#####", "#####", "#####", "#####", "#####"},
                new String[] {"##C##", "#SSS#", "#SAS#", "#SSS#", "#####"},
                new String[] {"#####", "#####", "#####", "#####", "#####"}).with('S', ModContent.SUPERCONDUCTING_COIL);
    }

    /** The dispatcher's room: a desk with the controller, a wall of three screens above it. */
    public static Pattern dispatcher() {
        return new Pattern(ModContent.MACHINE_CASING,
                new String[] {"#C#"},
                new String[] {"SSS"}).with('S', ModContent.DISPATCH_SCREEN);
    }

    /**
     * The resonance tower: a concrete foundation 5 by 5, two rings of tower frame, a column six high of frame corners
     * and insulator stacks round a resonance coil, each stack behind a pane of polycarbonate glass, a cap, and the
     * resonator on top.
     */
    public static Pattern resonanceTower() {
        String[] column = {"  G  ", " #I# ", "GIRIG", " #I# ", "  G  "};
        return new Pattern(ModContent.TOWER_FRAME,
                new String[] {"KKKKK", "KKKKK", "KKKKK", "KKKKK", "KKKKK"},
                new String[] {"##C##", "#   #", "#   #", "#   #", "#####"},
                new String[] {"#####", "#   #", "#   #", "#   #", "#####"},
                column, column, column, column, column, column,
                new String[] {"     ", " ### ", " #R# ", " ### ", "     "},
                new String[] {"     ", "     ", "  E  ", "     ", "     "})
                .with('K', ModContent.CONCRETE).with('I', ModContent.INSULATOR_STACK)
                .with('R', ModContent.RESONANCE_COIL).with('E', ModContent.RESONATOR)
                .with('G', ModContent.POLYCARBONATE_GLASS);
    }

    /** The heat exchanger: heat-resistant casings four deep around two bundles of boiler tubes lying in a row. */
    public static Pattern heatExchanger() {
        return new Pattern(ModContent.HEAT_CASING,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "#B#", "#B#", "###"},
                new String[] {"###", "###", "###", "###"}).with('B', ModContent.BOILER_TUBES);
    }

    /** The cooling tower: a hollow concrete shaft 3x3, six high, open at the top for the plume. */
    public static Pattern coolingTower() {
        String[] wall = {"###", "#A#", "###"};
        return new Pattern(ModContent.CONCRETE,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                wall, wall, wall, wall);
    }

    /** The pumped storage station: a concrete hall four deep around two water wheels in a row. */
    public static Pattern pumpedStorage() {
        return new Pattern(ModContent.CONCRETE,
                new String[] {"###", "###", "###", "###"},
                new String[] {"#C#", "#W#", "#W#", "###"},
                new String[] {"###", "###", "###", "###"}).with('W', ModContent.WATER_TURBINE);
    }

    /** The oil derrick: a steel base 3x3 with the bore under its middle, a lattice tower four high over it. */
    public static Pattern derrick() {
        String[] tower = {"   ", " L ", "   "};
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"#C#", "###", "###"},
                tower, tower, tower, tower).with('L', ModContent.LATTICE_MAST);
    }

    /**
     * The ore drill: a steel platform with the controller in front and the drill head in the middle, and a lattice
     * mast three blocks high over the head.
     */
    public static Pattern oreDrill() {
        String[] mast = {"   ", " L ", "   "};
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"#C#", "#D#", "###"},
                mast, mast, mast).with('L', ModContent.LATTICE_MAST).with('D', ModContent.DRILL_HEAD);
    }

    /**
     * The distillation column: a steel foot with the controller, five hollow trays above it. Each tray gives one
     * fraction through an output hatch in its wall: tar at the bottom, then fuel oil, diesel, naphtha, gas at the top.
     */
    public static Pattern distillationColumn() {
        String[] tray = {"###", "#A#", "###"};
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"#C#", "###", "###"},
                tray, tray, tray, tray, tray);
    }

    /** A hollow cube with a chimney in the middle of the roof. */
    public static Pattern largeGenerator() {
        return new Pattern(ModContent.STEEL_CASING,
                new String[] {"###", "###", "###"},
                new String[] {"#C#", "#A#", "###"},
                new String[] {"###", "#M#", "###"});
    }
}
