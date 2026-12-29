"""Second mechanical pass over the ported sources, in place: renames the compiler found after port_java.py.

Idempotent; files written by hand for 1.20.1 are listed in KEEP and left alone.
Run: python -I tools/fix_pass.py
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "java" / "mods" / "ohmworks"
KEEP = {"Ohmworks.java", "SmeltingData.java", "CraftTweakerTests.java", "KubeJsTests.java", "MekanismTests.java", "MekanismGases.java", "Compat.java", "JadePlugin.java", "ItemEnergyCaps.java", "ItemElectric.java", "TileEnergy.java", "EnergyNet.java", "BlockCable.java", "OhmworksTests.java", "JeiPlugin.java", "JeiStructures.java", "RecipeMap.java", "GuiHandbook.java", "Hologram.java", "MachineSounds.java", "FastRenderer.java", "LegacyBuffer.java", "SideRenderer.java", "ShaftRenderer.java", "LineRenderer.java", "ArmRenderer.java", "WheelRenderer.java", "TowerRenderer.java", "TileDerrick.java", "Contamination.java", "ClientEvents.java", "ConnectedModel.java", "LegacyScreen.java", "LegacyFont.java", "GuiMachine.java", "ControllerPanel.java", "OilFields.java", "Deposits.java", "MachineRecipe.java", "RecipeLoader.java", "OreGenerator.java", "Saved.java", "FormedTrigger.java", "BlockMast.java", "BlockPylon.java", "BlockMarker.java", "BlockQuarryFrame.java", "BlockGearbox.java", "BlockShaft.java", "MetalTools.java", "Armor.java", "ItemProtective.java", "TabFiller.java", "ItemElectric.java", "ItemBatteryPack.java", "ItemElectricTool.java", "ItemCircuit.java", "ItemFluidCell.java", "ItemSparePart.java", "ItemFuelRod.java", "ItemPanelBrush.java", "ItemSorbent.java", "ItemFertilizer.java", "ItemScanner.java", "ItemWrench.java", "BlockConveyor.java", "BlockFitterBench.java", "BlockAsphalt.java", "RoadEvents.java", "BlockCasing.java", "BlockPort.java", "BlockConduit.java", "BlockCable.java", "BlockPipe.java", "Damage.java", "BlockPlasticLadder.java", "BlockOutlet.java", "BlockChimney.java", "BlockController.java", "BlockShaped.java", "BlockContaminatedSoil.java", "BlockSeeThrough.java", "ContainerMachine.java", "Menus.java", "BlockMachine.java", "ClientHooks.java", "ModFluids.java", "BlockCrudeOil.java", "BlockWaste.java", "Tanks.java", "Caps.java", "Ticking.java", "ModSettings.java", "ModSounds.java", "ModContent.java", "Form.java", "Material.java",
        "Materials.java"}

RULES = [
    # translation keys, as port_assets.py renamed them in the lang files
    (r'"tile\.ohmworks\.', '"block.ohmworks.'),
    (r'"fluid\.ohmworks\.', '"fluid_type.ohmworks.'),
    (r'"hwyla\.ohmworks\.', '"jade.ohmworks.'),
    (r'(\"(?:item|block)\.ohmworks\.[a-z0-9_]+)\.name\"', r'\1"'),
    (r'getTranslationKey\(\) \+ "\.name"', 'getDescriptionId()'),
    (r'\bgetTranslationKey\(\)', 'getDescriptionId()'),
    (r'\bgetUnlocalizedName\(\)', 'getDescriptionId()'),
    # text
    (r'\bnew TextComponentTranslation\(', 'Component.translatable('),
    (r'\bnew TextComponentString\(', 'Component.literal('),
    (r'\bITextComponent\b', 'Component'),
    # positions and directions
    (r'\.getPos\(\)', '.getBlockPos()'),
    (r'\bgetPos\(\)', 'getBlockPos()'),
    (r'\.getWorld\(\)', '.getLevel()'),
    (r'\bgetWorld\(\)', 'getLevel()'),
    (r'\.up\(', '.above('),
    (r'\.down\(', '.below('),
    (r'\.toLong\(\)', '.asLong()'),
    (r'BlockPos\.fromLong\(', 'BlockPos.of('),
    (r'\.getXOffset\(\)', '.getStepX()'),
    (r'\.getYOffset\(\)', '.getStepY()'),
    (r'\.getZOffset\(\)', '.getStepZ()'),
    (r'\.crossProduct\(', '.cross('),
    (r'(\b(?:pos|worldPosition|origin|corner|center|base|here|link)\b)\.add\(', r'\1.offset('),
    # blocks and states
    (r'\.getDefaultState\(\)', '.defaultBlockState()'),
    (r'\bgetDefaultState\(\)', 'defaultBlockState()'),
    (r'\.withProperty\(', '.setValue('),
    (r'\.getValue\(', '.getValue('),
    (r'\bisInvalid\(\)', 'isRemoved()'),
    (r'\bmarkDirty\(\)', 'setChanged()'),
    (r'\b(\w*[sS]tack)\.put\(([^,()]*)\);', r'\1.setTag(\2);'),
    (r'\.isRemote\b', '.isClientSide'),
    (r'\bisRemote\b', 'isClientSide'),
    (r'\.notifyBlockUpdate\(', '.sendBlockUpdated('),
    (r'\.isBlockLoaded\(', '.isLoaded('),
    (r'\.setBlockToAir\(', '.removeBlock('),
    (r'\.getTotalWorldTime\(\)', '.getGameTime()'),
    (r'\.getWorldTime\(\)', '.getDayTime()'),
    # players and items
    (r'\.capabilities\.isCreativeMode\b', '.getAbilities().instabuild'),
    (r'\.isCreative\(\)', '.isCreative()'),
    (r'\.getHeldItem\(', '.getItemInHand('),
    (r'\.sendStatusMessage\(', '.displayClientMessage('),
    (r'\.sendMessage\(', '.sendSystemMessage('),
    (r'\.isSneaking\(\)', '.isShiftKeyDown()'),
    (r'\.getItemDamage\(\)', '.getDamageValue()'),
    (r'\.isEmpty\(\)', '.isEmpty()'),
    (r'\.getTagCompound\(\)', '.getTag()'),
    (r'\.hasTagCompound\(\)', '.hasTag()'),
    (r'\.setTagCompound\(', '.setTag('),
    (r'\.grow\(', '.grow('),
    (r'\.splitStack\(', '.split('),
    (r'ItemStack\.areItemsEqual\(', 'ItemStack.isSameItem('),
    (r'ItemStack\.areItemStackTagsEqual\(', 'ItemStack.isSameItemSameTags('),
    (r'\.getMaxStackSize\(\)', '.getMaxStackSize()'),
    (r'import net\.minecraft\.nbt\.NBTTag(Long|String|Int);', r'import net.minecraft.nbt.\1Tag;'),
    (r'\bNBTTagLong\b', 'net.minecraft.nbt.LongTag'),
    (r'new net\.minecraft\.nbt\.LongTag\(', 'net.minecraft.nbt.LongTag.valueOf('),
    (r'\bNBTTagString\b', 'net.minecraft.nbt.StringTag'),
    (r'new net\.minecraft\.nbt\.StringTag\(', 'net.minecraft.nbt.StringTag.valueOf('),
    (r'\bNBTTagInt\b', 'net.minecraft.nbt.IntTag'),
    (r'new net\.minecraft\.nbt\.IntTag\(', 'net.minecraft.nbt.IntTag.valueOf('),
    (r'\.tagCount\(\)', '.size()'),
    (r'\.getCompoundTagAt\(', '.getCompound('),
    (r'\.getStringTagAt\(', '.getString('),
    (r'\.appendTag\(', '.add('),
    (r'\.hasKey\(', '.contains('),
    (r'\.removeTag\(', '.remove('),
    (r'\.getTagList\(', '.getList('),
    # client
    (r'\bMinecraft\.getMinecraft\(\)', 'Minecraft.getInstance()'),
    (r'\.fontRenderer\b', '.font'),
    (r'\bTextFormatting\b', 'ChatFormatting'),
    (r'\bSide\.CLIENT\b', 'Dist.CLIENT'),
    (r'@SideOnly\(Side\.CLIENT\)', '@OnlyIn(Dist.CLIENT)'),
    (r'@SideOnly\(Dist\.CLIENT\)', '@OnlyIn(Dist.CLIENT)'),
    (r'\bvalue = Side\.', 'value = Dist.'),
]

IMPORTS = {
    "import net.minecraft.util.text.TextFormatting;": "import net.minecraft.ChatFormatting;",
    "import net.minecraft.util.text.TextComponentTranslation;": "import net.minecraft.network.chat.Component;",
    "import net.minecraft.util.text.TextComponentString;": "import net.minecraft.network.chat.Component;",
    "import net.minecraft.util.text.ITextComponent;": "import net.minecraft.network.chat.Component;",
    "import net.minecraft.client.util.ITooltipFlag;": "import net.minecraft.world.item.TooltipFlag;",
    "import net.minecraftforge.fml.relauncher.Side;": "import net.minecraftforge.api.distmarker.Dist;",
    "import net.minecraftforge.fml.relauncher.SideOnly;": "import net.minecraftforge.api.distmarker.OnlyIn;",
    "import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;": "import net.minecraftforge.eventbus.api.SubscribeEvent;",
    "import net.minecraftforge.fml.common.Mod;": "import net.minecraftforge.fml.common.Mod;",
    "import net.minecraft.util.ResourceLocation;": "import net.minecraft.resources.ResourceLocation;",
    "import net.minecraft.client.renderer.GlStateManager;": "import com.mojang.blaze3d.systems.RenderSystem;",
    "import net.minecraft.util.math.MathHelper;": "import net.minecraft.util.Mth;",
    "import net.minecraft.util.EnumHand;": "import net.minecraft.world.InteractionHand;",
    "import net.minecraft.util.EnumActionResult;": "import net.minecraft.world.InteractionResult;",
    "import net.minecraft.util.EnumParticleTypes;": "import net.minecraft.core.particles.ParticleTypes;",
}

TOOLTIP = re.compile(r'tooltip\.add\(.*')

SOUNDS = {"BLOCK_ANVIL_USE": "ANVIL_USE", "BLOCK_END_PORTAL_SPAWN": "END_PORTAL_SPAWN",
          "BLOCK_FIRE_EXTINGUISH": "FIRE_EXTINGUISH", "BLOCK_GRAVEL_PLACE": "GRAVEL_PLACE",
          "BLOCK_PORTAL_AMBIENT": "PORTAL_AMBIENT", "BLOCK_SAND_STEP": "SAND_STEP",
          "BLOCK_SLIME_PLACE": "SLIME_BLOCK_PLACE", "ENTITY_FIREWORK_BLAST": "FIREWORK_ROCKET_BLAST",
          "ENTITY_GENERIC_EXPLODE": "GENERIC_EXPLODE", "ENTITY_ITEM_BREAK": "ITEM_BREAK"}

FORWARD = """
    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction face) {
        T value = capability(cap, face);
        return value != null ? net.minecraftforge.common.util.LazyOptional.of(() -> value) : super.getCapability(cap, face);
    }
"""


def two_arg_set_block(text):
    """level.setBlock(pos, state) had a default of 3 for the flags in 1.12; 1.20 wants them."""
    out = []
    i = 0
    for m in re.finditer(r'\.setBlock\(', text):
        start = m.end()
        depth, j, commas = 1, start, 0
        while j < len(text) and depth:
            c = text[j]
            if c in "([{":
                depth += 1
            elif c in ")]}":
                depth -= 1
            elif c == "," and depth == 1:
                commas += 1
            j += 1
        if commas == 1:
            out.append(text[i:j - 1] + ", 3)")
            i = j
    out.append(text[i:])
    return "".join(out)


def item_props(text):
    """Items of 1.20 get their stack size and durability through Item.Properties in the constructor."""
    if not re.search(r'\bclass \w+ extends Item\b', text):
        return text
    name = re.search(r'\bclass (\w+) extends Item\b', text).group(1)
    ctor = re.compile(r'(\n[ \t]*(?:public |protected |private )?' + name + r'\([^()]*\)\s*\{)([^{}]*?)(\n[ \t]*\})')

    def one(m):
        body = m.group(2)
        if re.search(r'\b(super|this)\(', body):
            return m.group(0)
        props = "new Item.Properties()"
        for call, method in (("setMaxStackSize", "stacksTo"), ("setMaxDamage", "durability")):
            found = re.search(call + r'\(([^;]*)\);', body)
            if found:
                props += f".{method}({found.group(1)})"
                body = body.replace(found.group(0), "")
        if re.search(r'setNoRepair\(\);', body):
            props += ".setNoRepair()"
            body = re.sub(r'\s*setNoRepair\(\);', '', body)
        body = re.sub(r'\n[ \t]*\n', '\n', body)
        indent = re.search(r'\n([ \t]*)', m.group(1)).group(1) + "    "
        return f"{m.group(1)}\n{indent}super({props});{body.rstrip()}{m.group(3)}"
    text = ctor.sub(one, text)
    text = re.sub(r'public void addInformation\(ItemStack (\w+), @Nullable Level (\w+), List<Component> (\w+), TooltipFlag (\w+)\)',
                  r'public void appendHoverText(ItemStack \1, @Nullable Level \2, List<Component> \3, TooltipFlag \4)', text)
    text = text.replace("public int getItemBurnTime(ItemStack stack)",
                        "public int getBurnTime(ItemStack stack, @Nullable net.minecraft.world.item.crafting.RecipeType<?> type)")
    text = text.replace("public boolean hasContainerItem(ItemStack stack)", "public boolean hasCraftingRemainingItem(ItemStack stack)")
    text = text.replace("public ItemStack getContainerItem(ItemStack stack)", "public ItemStack getCraftingRemainingItem(ItemStack stack)")
    if "@Nullable" in text and "import javax.annotation.Nullable;" not in text:
        text = re.sub(r'^(package [\w.]+;\n)', r'\1\nimport javax.annotation.Nullable;\n', text, count=1, flags=re.M)
    return text


def structural(text):
    text = item_props(text)
    """Block entity plumbing that changed shape: capabilities, ticking, saving and the update packet."""
    direct = re.search(r'\bclass \w+(?:<[^>]*>)? extends BlockEntity\b', text) is not None
    # capabilities: the 1.12 override becomes capability(), which answers a handler or null
    text = re.sub(r'\n([ \t]*)@Override\s*\n\s*(?:@Nullable\s*\n\s*)?public <T> T getCapability\(Capability<T> (\w+), @Nullable Direction (\w+)\)',
                  r'\n\1@Nullable\n\1public <T> T capability(Capability<T> \2, @Nullable Direction \3)', text)
    text = re.sub(r'\n([ \t]*)@Nullable\s*\n\s*@Override\s*\n\s*public <T> T getCapability\(Capability<T> (\w+), @Nullable Direction (\w+)\)',
                  r'\n\1@Nullable\n\1public <T> T capability(Capability<T> \2, @Nullable Direction \3)', text)
    if "public <T> T capability(" in text:
        if direct:
            text = re.sub(r'super\.getCapability\((?!cap, face\))(\w+), (\w+)\)(?!\.orElse)',r'super.getCapability(\1, \2).orElse(null)', text)
            if "LazyOptional<T> getCapability(" not in text:
                end = text.rstrip().rfind("}")
                text = text[:end] + FORWARD.lstrip("\n").replace("    @Override", "\n    @Override", 1) + text[end:]
        else:
            text = re.sub(r'super\.getCapability\(', 'super.capability(', text)
    text = re.sub(r'\n[ \t]*@Override\s*\n[ \t]*public boolean hasCapability\([^)]*\)\s*\{[^{}]*\}\n', '\n', text)
    text = re.sub(r'(?<![\w.])(\w+)\.getCapability\((ForgeCapabilities\.\w+|capability), ',
                  lambda m: m.group(0) if m.group(1) in ("super", "this", "stack") else f'Caps.get({m.group(1)}, {m.group(2)}, ',
                  text)
    # ticking
    if re.search(r'\bITickable\b', text):
        text = re.sub(r'implements ITickable\b', 'implements Ticking', text)
        text = re.sub(r', ITickable\b', ', Ticking', text)
        text = re.sub(r'public (final )?void update\(\)', r'public \1void tick()', text)
        text = re.sub(r'import net\.minecraft\.util\.ITickable;\n', '', text)
    # saving
    text = re.sub(r'(@Override\s+)public void readFromNBT\(CompoundTag (\w+)\)', r'\1public void load(CompoundTag \2)', text)
    text = text.replace("super.readFromNBT(", "super.load(")
    text = re.sub(r'(@Override\s+)public CompoundTag writeToNBT\(CompoundTag (\w+)\)', r'\1protected void saveAdditional(CompoundTag \2)', text)
    text = re.sub(r'return super\.writeToNBT\((\w+)\);', r'super.saveAdditional(\1);', text)
    # the update packet and dirty marks
    text = re.sub(r'new ClientboundBlockEntityDataPacket\(worldPosition, \d+, getUpdateTag\(\)\)',
                  'ClientboundBlockEntityDataPacket.create(this)', text)
    text = text.replace("packet.getNbtCompound()", "packet.getTag()").replace("pkt.getNbtCompound()", "pkt.getTag()")
    text = re.sub(r'level\.markChunkDirty\(worldPosition, this\)', 'level.blockEntityChanged(worldPosition)', text)
    text = re.sub(r'\n[ \t]*@Override\s*\n[ \t]*public boolean hasFastRenderer\(\)\s*\{[^{}]*\}\n', '\n', text)
    text = re.sub(r'\n[ \t]*@Override\s*\n[ \t]*public boolean shouldRefresh\([^)]*\)\s*\{[^{}]*\}\n', '\n', text)
    text = re.sub(r"return writeToNBT\(new CompoundTag\(\)\);", "return saveWithoutMetadata();", text)
    # fluids: actions instead of booleans, amounts behind methods, the game's water
    action = "net.minecraftforge.fluids.capability.IFluidHandler.FluidAction."
    text = re.sub(r'\.(drain|fill)Internal\(', r'.\1(', text)
    text = re.sub(r'(?<!Arrays)\.(drain|fill)\(([^;]*?), true\)', lambda m: f'.{m.group(1)}({m.group(2)}, {action}EXECUTE)', text)
    text = re.sub(r'(?<!Arrays)\.(drain|fill)\(([^;]*?), false\)', lambda m: f'.{m.group(1)}({m.group(2)}, {action}SIMULATE)', text)
    text = re.sub(r'\.amount = ([^;]+);', r'.setAmount(\1);', text)
    text = re.sub(r'\.amount -= ([^;]+);', r'.shrink(\1);', text)
    text = re.sub(r'\.amount \+= ([^;]+);', r'.grow(\1);', text)
    text = re.sub(r'(?<=[\w)\]])\.amount\b(?!\s*\()', '.getAmount()', text)
    text = text.replace("FluidRegistry.WATER", "net.minecraft.world.level.material.Fluids.WATER")
    text = text.replace("FluidRegistry.LAVA", "net.minecraft.world.level.material.Fluids.LAVA")
    text = text.replace("import net.minecraftforge.fluids.FluidTank;",
                        "import net.minecraftforge.fluids.capability.templates.FluidTank;")
    text = text.replace("net.minecraftforge.fluids.FluidTank ", "net.minecraftforge.fluids.capability.templates.FluidTank ")
    text = two_arg_set_block(text)
    text = re.sub(r'\.offset\(((?:side|facing|dir|direction|face|way|towards|d|f|s|out|back|front|forward|toward|turned)'
                  r'(?:\.getOpposite\(\))?)\)', r'.relative(\1)', text)
    text = re.sub(r'(?:\bnet\.minecraft\.tileentity\.)?\bTileEntityFurnace\.getItemBurnTime\(([^()]*(?:\([^()]*\))?[^()]*)\)',
                  r'net.minecraftforge.common.ForgeHooks.getBurnTime(\1, null)', text)
    text = text.replace("import net.minecraft.tileentity.TileEntityFurnace;\n", "")
    text = re.sub(r'\.offset\(((?:side|facing|dir|direction|face|back|front|right|left|forward|up)'
                  r'(?:\.getOpposite\(\))?), ', r'.relative(\1, ', text)
    text = text.replace("net.minecraft.tileentity.net.minecraftforge.common.ForgeHooks", "net.minecraftforge.common.ForgeHooks")
    text = text.replace("net.minecraftforge.fluids.net.minecraft.world.level.material.", "net.minecraft.world.level.material.")
    text = re.sub(r'(?:\bnet\.minecraft\.tileentity\.)?\bTileEntityFurnace\.isItemFuel\(([^()]*)\)',
                  r'(net.minecraftforge.common.ForgeHooks.getBurnTime(\1, null) > 0)', text)
    text = re.sub(r'\b(\w+)\.getItem\(\)\.hasContainerItem\(\1\)', r'\1.hasCraftingRemainingItem()', text)
    for a, b in [("ItemStack.areItemsEqualIgnoreDurability(", "ItemStack.isSameItem("),
                 ("ItemStack.areItemStacksEqual(", "ItemStack.matches("),
                 ("BlockPos.getAllInBoxMutable(", "BlockPos.betweenClosed("),
                 ("BlockPos.getAllInBox(", "BlockPos.betweenClosed("),
                 (".isBlockPowered(", ".hasNeighborSignal("),
                 (".spawnEntity(", ".addFreshEntity("),
                 (".isEntityAlive()", ".isAlive()"),
                 (".setDead()", ".discard()"),
                 ("getBlockType()", "getBlockState().getBlock()"),
                 ("this::markDirty", "this::setChanged"),
                 ("ParticleTypes.VILLAGER_HAPPY", "ParticleTypes.HAPPY_VILLAGER"),
                 (".provider.hasSkyLight()", ".dimensionType().hasSkyLight()"),
                 (".provider.getDimension() == 0", ".dimension() == net.minecraft.world.level.Level.OVERWORLD"),
                 (".provider.getDimension() != 0", ".dimension() != net.minecraft.world.level.Level.OVERWORLD"),
                 ("net.minecraft.util.SoundSource", "net.minecraft.sounds.SoundSource"),
                 ("public void invalidate()", "public void setRemoved()"),
                 ("super.invalidate()", "super.setRemoved()"),
                 ("public void onChunkUnload()", "public void onChunkUnloaded()"),
                 ("super.onChunkUnload()", "super.onChunkUnloaded()"),
                 ("public boolean receiveClientEvent(int ", "public boolean triggerEvent(int "),
                 ("super.receiveClientEvent(", "super.triggerEvent("),
                 ("readFromNBT(packet.getTag())", "load(packet.getTag())"),
                 ("net.minecraftforge.common.util.Constants.NBT.TAG_", "net.minecraft.nbt.Tag.TAG_"),
                 ("Constants.NBT.TAG_", "net.minecraft.nbt.Tag.TAG_"),
                 (".getCelestialAngle(", ".getTimeOfDay("),
                 (".distanceSq(", ".distSqr(")]:
        text = text.replace(a, b)
    text = re.sub(r'(\(\((?:net\.minecraft\.nbt\.)?LongTag\) [^)]*\))\.getLong\(\)', r'\1.getAsLong()', text)
    text = re.sub(r'\.grow\((\d+(?:\.\d+)?)\)\)', r'.inflate(\1))', text)
    text = re.sub(r'\b(\w+)\.getBlockHardness\(', r'\1.getDestroySpeed(', text)
    text = re.sub(r'\b[\w.()]+\.isAir\((\w+), \w+, [\w.()]+\)', r'\1.isAir()', text)
    text = re.sub(r'\b(\w+)\.getBlock\(\)\.isReplaceable\([^()]*\)', r'\1.canBeReplaced()', text)
    text = re.sub(r'\b[\w.()]+\.hasTileEntity\((\w+)\)', r'\1.hasBlockEntity()', text)
    text = re.sub(r'\b(\w+)\.getMaterial\(\) != Material\.WATER', r'!\1.getFluidState().is(net.minecraft.tags.FluidTags.WATER)', text)
    text = re.sub(r'\b(\w+)\.getMaterial\(\) == Material\.WATER', r'\1.getFluidState().is(net.minecraft.tags.FluidTags.WATER)', text)
    text = re.sub(r'\b(\w+)\.getMaterial\(\) == Material\.LAVA', r'\1.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)', text)
    for a, b in [("Block.getStateId(", "Block.getId("),
                 ("level.playEvent(", "level.levelEvent("),
                 ("net.minecraftforge.event.world.", "net.minecraftforge.event.level."),
                 ("import net.minecraft.block.BlockLiquid;", "import net.minecraft.world.level.block.LiquidBlock;"),
                 ("net.minecraft.block.BlockLiquid", "net.minecraft.world.level.block.LiquidBlock")]:
        text = text.replace(a, b)
    text = re.sub(r'\bBlockLiquid\b', 'LiquidBlock', text)
    text = re.sub(r'public InteractionResult onItemUse\(Player player, Level level, BlockPos pos, InteractionHand hand, '
                  r'Direction (\w+),\s*float hitX, float hitY, float hitZ\) \{',
                  r"""public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        InteractionHand hand = context.getHand();
        Direction \1 = context.getClickedFace();
        if (player == null) {
            return InteractionResult.PASS;
        }""", text)
    text = text.replace("public InteractionResultHolder<ItemStack> onItemRightClick(Level level, Player player, InteractionHand hand)",
                        "public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)")
    text = text.replace("public boolean hasEffect(ItemStack stack)", "public boolean isFoil(ItemStack stack)")
    text = re.sub(r'(\w+)\.putInt\("Dim", (\w+)\.provider\.getDimension\(\)\)',
                  r'\1.putString("Dim", \2.dimension().location().toString())', text)
    text = re.sub(r'(\w+)\.getInt\("Dim"\) == (\w+)\.provider\.getDimension\(\)',
                  r'\1.getString("Dim").equals(\2.dimension().location().toString())', text)
    text = text.replace(".toImmutable()", ".immutable()")
    text = re.sub(r'\b(\w+)\.union\(', r'\1.minmax(', text)
    text = re.sub(r'(\(\((?:net\.minecraft\.nbt\.)?LongTag\) [^()]*(?:\([^()]*\))?[^()]*\))\.getLong\(\)', r'\1.getAsLong()', text)
    text = re.sub(r'\b(box|aabb|area|bounds|range)\.grow\(', r'\1.inflate(', text)
    text = re.sub(r'(new AABB\([^;]*?\))\.grow\(', r'\1.inflate(', text)
    text = text.replace("TickEvent.WorldTickEvent", "TickEvent.LevelTickEvent")
    text = re.sub(r'\b(player|entity|living|target|mob|thrower|owner|placer|p)\.world\b', r'\1.level()', text)
    text = re.sub(r'\b(player|entity|living|target|mob|thrower|owner|placer)\.level\b(?!\s*\()', r'\1.level()', text)
    text = text.replace("getInventory().getSizeInventory()", "getInventory().getContainerSize()")
    text = text.replace("getInventory().getStackInSlot(", "getInventory().getItem(")
    text = text.replace(".getArmorInventoryList()", ".getArmorSlots()")
    text = re.sub(r'\b(\w+)\.damageItem\((\w+), (\w+)\);', r'\1.hurtAndBreak(\2, \3, e -> {});', text)
    text = text.replace("getInventory().addItemStackToInventory(", "getInventory().add(")
    text = text.replace(".addItemStackToInventory(", ".getInventory().add(")
    text = re.sub(r'\.dropItem\(([^,()]+(?:\([^()]*\))?), false\)', r'.drop(\1, false)', text)
    text = re.sub(r'\bevent\.world\b', 'event.level', text)
    for old, new in SOUNDS.items():
        text = text.replace("SoundEvents." + old, "SoundEvents." + new)
    if "FluidRegistry." not in text:
        text = text.replace("import net.minecraftforge.fluids.FluidRegistry;\n", "")
    if "IStringSerializable" in text:
        text = text.replace("import net.minecraft.util.IStringSerializable;", "import net.minecraft.util.StringRepresentable;")
        text = re.sub(r'\bIStringSerializable\b', 'StringRepresentable', text)
        text = re.sub(r'public String getName\(\)', 'public String getSerializedName()', text)
    if "Caps." in text and "import mods.ohmworks.Caps;" not in text and not text.startswith("package mods.ohmworks;"):
        text = re.sub(r'^(package [\w.]+;\n)', r'\1\nimport mods.ohmworks.Caps;\n', text, count=1, flags=re.M)
    if "Ticking" in text and "package mods.ohmworks.tile;" not in text and "import mods.ohmworks.tile.Ticking;" not in text:
        text = re.sub(r'^(package [\w.]+;\n)', r'\1\nimport mods.ohmworks.tile.Ticking;\n', text, count=1, flags=re.M)
    return text


sys.path.insert(0, str(Path(__file__).resolve().parent))
import port_java  # noqa: E402

# Full class names written in code, not imported: the same renames as the imports.
QUALIFIED = {old: new for old, new in port_java.IMPORTS.items() if new and old != new}
QUALIFIED.update({
    "net.minecraft.entity.player.ServerPlayer": "net.minecraft.server.level.ServerPlayer",
    "net.minecraft.entity.player.EntityPlayerMP": "net.minecraft.server.level.ServerPlayer",
    "net.minecraft.world.ServerLevel": "net.minecraft.server.level.ServerLevel",
    "net.minecraft.world.WorldServer": "net.minecraft.server.level.ServerLevel",
    "net.minecraft.util.math.AABB": "net.minecraft.world.phys.AABB",
    "net.minecraft.util.math.AxisAlignedBB": "net.minecraft.world.phys.AABB",
    "net.minecraft.util.Direction": "net.minecraft.core.Direction",
    "net.minecraft.world.Level": "net.minecraft.world.level.Level",
    "net.minecraft.world.BlockGetter": "net.minecraft.world.level.BlockGetter",
    "net.minecraftforge.fluids.Fluid": "net.minecraft.world.level.material.Fluid",
    "net.minecraft.item.ItemStack": "net.minecraft.world.item.ItemStack",
    "net.minecraft.entity.player.Player": "net.minecraft.world.entity.player.Player",
    "net.minecraft.entity.Entity": "net.minecraft.world.entity.Entity",
    "net.minecraft.entity.LivingEntity": "net.minecraft.world.entity.LivingEntity",
})
QUALIFIED_RE = re.compile(r'(?<![\w.])(' + "|".join(re.escape(k) for k in sorted(QUALIFIED, key=len, reverse=True)) + r')(?![\w])')


def fix(text):
    body_start = re.search(r'^(?:public |final |abstract )*(?:class|interface|enum|@interface) ', text, re.M)
    if body_start:
        head, body = text[:body_start.start()], text[body_start.start():]
        text = head + QUALIFIED_RE.sub(lambda m: QUALIFIED[m.group(1)], body)
    text = re.sub(r'@Nullable(\s*)@Nullable', r'@Nullable', text)
    text = re.sub(r'ForgeCapabilities\.\w+\.cast\(', '(T) (', text)
    text = structural(text)
    for old, new in IMPORTS.items():
        text = text.replace(old, new)
    for pattern, repl in RULES:
        text = re.sub(pattern, repl, text)
    text = re.sub(r'\bTooltipFlag\b(?! flag)', 'TooltipFlag', text)
    text = text.replace("ITooltipFlag", "TooltipFlag")
    text = text.replace("MathHelper.", "Mth.").replace("EnumHand", "InteractionHand")
    text = text.replace("EnumActionResult", "InteractionResult").replace("EnumParticleTypes", "ParticleTypes")
    # Tooltips hold components in 1.20: a line and its arguments are translated when shown.
    lines = []
    for line in text.split("\n"):
        if TOOLTIP.search(line):
            line = line.replace("I18n.format(", "Component.translatable(")
            line = re.sub(r'tooltip\.add\((?!Component\.)(".*")\);', r'tooltip.add(Component.literal(\1));', line)
        else:
            line = line.replace("I18n.format(", "I18n.get(")
        lines.append(line)
    text = "\n".join(lines)
    text = re.sub(r'List<String> tooltip', 'List<Component> tooltip', text)
    # imports the new names need
    needs = {
        "Component.": "import net.minecraft.network.chat.Component;",
        "ChatFormatting.": "import net.minecraft.ChatFormatting;",
        "Mth.": "import net.minecraft.util.Mth;",
        "Ohmworks.": "import mods.ohmworks.Ohmworks;",
        "Dist.": "import net.minecraftforge.api.distmarker.Dist;",
        "@OnlyIn": "import net.minecraftforge.api.distmarker.OnlyIn;",
        "InteractionHand": "import net.minecraft.world.InteractionHand;",
        "InteractionResult": "import net.minecraft.world.InteractionResult;",
        "ParticleTypes.": "import net.minecraft.core.particles.ParticleTypes;",
        "TooltipFlag": "import net.minecraft.world.item.TooltipFlag;",
    }
    package = re.search(r'^package ([\w.]+);', text, re.M)
    for use, imp in needs.items():
        cls = imp.rsplit(".", 1)[1].rstrip(";")
        own_pkg = package and imp == f"import {package.group(1)}.{cls};"
        if use in text and imp not in text and not own_pkg and not re.search(rf'import [\w.]+\.{cls};', text):
            text = re.sub(r'^(package [\w.]+;\n)', r'\1\n' + imp + "\n", text, count=1, flags=re.M)
    return text


def main():
    changed = 0
    for path in sorted(ROOT.rglob("*.java")):
        if path.name in KEEP:
            continue
        old = path.read_text(encoding="utf-8")
        new = fix(old)
        if new != old:
            path.write_text(new, encoding="utf-8")
            changed += 1
    print(f"changed {changed} files")


if __name__ == "__main__":
    sys.exit(main())
