"""First, mechanical pass of porting the 1.12.2 Java sources to 1.20.1 (official mappings).

Copies ../voltworks/src/main/java/mods/ohmworks into src/main/java/mods/ohmworks (only files not ported yet, unless
--force) and renames the common API names. What is left is fixed by hand, guided by the compiler.
Usage: python port_java.py [--force] [file-or-package ...]
"""
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
SRC = HERE.parent.parent / "voltworks" / "src" / "main" / "java" / "mods" / "ohmworks"
DST = HERE.parent / "src" / "main" / "java" / "mods" / "ohmworks"

# Whole import lines: old -> new (several new ones separated by ';')
IMPORTS = {
    "net.minecraft.world.World": "net.minecraft.world.level.Level",
    "net.minecraft.world.WorldServer": "net.minecraft.server.level.ServerLevel",
    "net.minecraft.world.IBlockAccess": "net.minecraft.world.level.BlockGetter",
    "net.minecraft.tileentity.TileEntity": "net.minecraft.world.level.block.entity.BlockEntity",
    "net.minecraft.util.EnumFacing": "net.minecraft.core.Direction",
    "net.minecraft.util.math.BlockPos": "net.minecraft.core.BlockPos",
    "net.minecraft.util.math.AxisAlignedBB": "net.minecraft.world.phys.AABB",
    "net.minecraft.util.math.Vec3d": "net.minecraft.world.phys.Vec3",
    "net.minecraft.util.math.MathHelper": "net.minecraft.util.Mth",
    "net.minecraft.util.math.RayTraceResult": "net.minecraft.world.phys.HitResult",
    "net.minecraft.block.state.IBlockState": "net.minecraft.world.level.block.state.BlockState",
    "net.minecraft.block.Block": "net.minecraft.world.level.block.Block",
    "net.minecraft.block.SoundType": "net.minecraft.world.level.block.SoundType",
    "net.minecraft.block.material.Material": "",
    "net.minecraft.nbt.NBTTagCompound": "net.minecraft.nbt.CompoundTag",
    "net.minecraft.nbt.NBTTagList": "net.minecraft.nbt.ListTag",
    "net.minecraft.nbt.NBTTagString": "net.minecraft.nbt.StringTag",
    "net.minecraft.nbt.NBTTagInt": "net.minecraft.nbt.IntTag",
    "net.minecraft.nbt.NBTBase": "net.minecraft.nbt.Tag",
    "net.minecraft.item.ItemStack": "net.minecraft.world.item.ItemStack",
    "net.minecraft.item.Item": "net.minecraft.world.item.Item",
    "net.minecraft.item.ItemBlock": "net.minecraft.world.item.BlockItem",
    "net.minecraft.entity.player.EntityPlayer": "net.minecraft.world.entity.player.Player",
    "net.minecraft.entity.player.EntityPlayerMP": "net.minecraft.server.level.ServerPlayer",
    "net.minecraft.entity.Entity": "net.minecraft.world.entity.Entity",
    "net.minecraft.entity.EntityLivingBase": "net.minecraft.world.entity.LivingEntity",
    "net.minecraft.entity.item.EntityItem": "net.minecraft.world.entity.item.ItemEntity",
    "net.minecraft.init.Blocks": "net.minecraft.world.level.block.Blocks",
    "net.minecraft.init.Items": "net.minecraft.world.item.Items",
    "net.minecraft.init.SoundEvents": "net.minecraft.sounds.SoundEvents",
    "net.minecraft.util.SoundCategory": "net.minecraft.sounds.SoundSource",
    "net.minecraft.util.SoundEvent": "net.minecraft.sounds.SoundEvent",
    "net.minecraft.util.EnumParticleTypes": "net.minecraft.core.particles.ParticleTypes",
    "net.minecraft.util.ResourceLocation": "net.minecraft.resources.ResourceLocation",
    "net.minecraft.util.EnumHand": "net.minecraft.world.InteractionHand",
    "net.minecraft.util.EnumActionResult": "net.minecraft.world.InteractionResult",
    "net.minecraft.util.ActionResult": "net.minecraft.world.InteractionResultHolder",
    "net.minecraft.util.ITickable": "",
    "net.minecraft.util.text.TextComponentTranslation": "net.minecraft.network.chat.Component",
    "net.minecraft.util.text.TextComponentString": "net.minecraft.network.chat.Component",
    "net.minecraft.util.text.ITextComponent": "net.minecraft.network.chat.Component",
    "net.minecraft.util.text.TextFormatting": "net.minecraft.ChatFormatting",
    "net.minecraft.util.NonNullList": "net.minecraft.core.NonNullList",
    "net.minecraft.util.DamageSource": "net.minecraft.world.damagesource.DamageSource",
    "net.minecraft.util.BlockRenderLayer": "",
    "net.minecraft.inventory.EntityEquipmentSlot": "net.minecraft.world.entity.EquipmentSlot",
    "net.minecraft.inventory.Container": "net.minecraft.world.inventory.AbstractContainerMenu",
    "net.minecraft.inventory.Slot": "net.minecraft.world.inventory.Slot",
    "net.minecraft.inventory.IInventory": "net.minecraft.world.Container",
    "net.minecraft.entity.player.InventoryPlayer": "net.minecraft.world.entity.player.Inventory",
    "net.minecraft.potion.PotionEffect": "net.minecraft.world.effect.MobEffectInstance",
    "net.minecraft.init.MobEffects": "net.minecraft.world.effect.MobEffects",
    "net.minecraft.network.NetworkManager": "net.minecraft.network.Connection",
    "net.minecraft.network.play.server.SPacketUpdateTileEntity": "net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket",
    "net.minecraft.client.resources.I18n": "net.minecraft.client.resources.language.I18n",
    "net.minecraft.client.Minecraft": "net.minecraft.client.Minecraft",
    "net.minecraft.world.chunk.Chunk": "net.minecraft.world.level.chunk.LevelChunk",
    "net.minecraft.world.biome.Biome": "net.minecraft.world.level.biome.Biome",
    "net.minecraft.world.storage.WorldSavedData": "net.minecraft.world.level.saveddata.SavedData",
    "net.minecraft.world.storage.MapStorage": "net.minecraft.world.level.storage.DimensionDataStorage",
    "net.minecraftforge.fml.common.Mod": "net.minecraftforge.fml.common.Mod",
    "net.minecraftforge.fml.common.eventhandler.SubscribeEvent": "net.minecraftforge.eventbus.api.SubscribeEvent",
    "net.minecraftforge.fml.common.eventhandler.Event": "net.minecraftforge.eventbus.api.Event",
    "net.minecraftforge.fml.common.eventhandler.EventPriority": "net.minecraftforge.eventbus.api.EventPriority",
    "net.minecraftforge.fml.relauncher.Side": "net.minecraftforge.api.distmarker.Dist",
    "net.minecraftforge.fml.relauncher.SideOnly": "net.minecraftforge.api.distmarker.OnlyIn",
    "net.minecraftforge.common.capabilities.Capability": "net.minecraftforge.common.capabilities.Capability",
    "net.minecraftforge.items.CapabilityItemHandler": "net.minecraftforge.common.capabilities.ForgeCapabilities",
    "net.minecraftforge.fluids.capability.CapabilityFluidHandler": "net.minecraftforge.common.capabilities.ForgeCapabilities",
    "net.minecraftforge.energy.CapabilityEnergy": "net.minecraftforge.common.capabilities.ForgeCapabilities",
    "net.minecraftforge.fluids.Fluid": "net.minecraft.world.level.material.Fluid",
    "net.minecraftforge.fml.common.gameevent.TickEvent": "net.minecraftforge.event.TickEvent",
    "net.minecraftforge.fml.common.gameevent.PlayerEvent": "net.minecraftforge.event.entity.player.PlayerEvent",
    "net.minecraftforge.oredict.OreDictionary": "",
}

# Plain identifier renames (word boundaries)
WORDS = {
    "World": "Level", "WorldServer": "ServerLevel", "IBlockAccess": "BlockGetter", "TileEntity": "BlockEntity",
    "EnumFacing": "Direction", "IBlockState": "BlockState", "NBTTagCompound": "CompoundTag", "NBTTagList": "ListTag",
    "NBTTagString": "StringTag", "NBTTagInt": "IntTag", "NBTBase": "Tag", "AxisAlignedBB": "AABB", "Vec3d": "Vec3",
    "MathHelper": "Mth", "EntityPlayer": "Player", "EntityPlayerMP": "ServerPlayer", "EntityLivingBase": "LivingEntity",
    "EntityItem": "ItemEntity", "SoundCategory": "SoundSource", "EnumParticleTypes": "ParticleTypes",
    "EnumHand": "InteractionHand", "EnumActionResult": "InteractionResult", "ActionResult": "InteractionResultHolder",
    "TextFormatting": "ChatFormatting", "EntityEquipmentSlot": "EquipmentSlot", "ItemBlock": "BlockItem",
    "InventoryPlayer": "Inventory", "PotionEffect": "MobEffectInstance", "WorldSavedData": "SavedData",
    "MapStorage": "DimensionDataStorage", "ITextComponent": "Component", "NetworkManager": "Connection",
    "SPacketUpdateTileEntity": "ClientboundBlockEntityDataPacket",
}

# Member renames, applied as regexes
MEMBERS = [
    (r"\bworld\.isRemote\b", "level.isClientSide"),
    (r"\.isRemote\b", ".isClientSide"),
    (r"\bthis\.world\b", "this.level"),
    (r"(?<![\w.])world(?=\.)", "level"),
    (r"(?<![\w.])world(?=[,);\s])", "level"),
    (r"\.getTotalWorldTime\(\)", ".getGameTime()"),
    (r"\.getTileEntity\(", ".getBlockEntity("),
    (r"\.markDirty\(\)", ".setChanged()"),
    (r"(?<![\w.])markDirty\(\)", "setChanged()"),
    (r"\.offset\((\w+)\)", r".relative(\1)"),
    (r"\.getOpposite\(\)", ".getOpposite()"),
    (r"Direction\.VALUES\b", "Direction.values()"),
    (r"Direction\.HORIZONTALS\b", "Direction.Plane.HORIZONTAL"),
    (r"\.getHorizontalIndex\(\)", ".get2DDataValue()"),
    (r"\.getIndex\(\)", ".get3DDataValue()"),
    (r"\.getFrontOffsetX\(\)", ".getStepX()"),
    (r"\.getFrontOffsetY\(\)", ".getStepY()"),
    (r"\.getFrontOffsetZ\(\)", ".getStepZ()"),
    (r"\.rotateY\(\)", ".getClockWise()"),
    (r"\.rotateYCCW\(\)", ".getCounterClockWise()"),
    (r"\.getBlockState\(", ".getBlockState("),
    (r"\.setBlockState\(", ".setBlock("),
    (r"\.setBlockToAir\(([^)]*)\)", r".removeBlock(\1, false)"),
    (r"\.isAirBlock\(", ".isEmptyBlock("),
    (r"\.isBlockLoaded\(", ".isLoaded("),
    (r"\.getValue\(", ".getValue("),
    (r"\.withProperty\(", ".setValue("),
    (r"\.getTagCompound\(\)", ".getTag()"),
    (r"\.setTagCompound\(", ".setTag("),
    (r"\.hasTagCompound\(\)", ".hasTag()"),
    (r"\.getCompoundTag\(", ".getCompound("),
    (r"\.getTagList\(", ".getList("),
    (r"\.setTag\(", ".put("),
    (r"\.setInteger\(", ".putInt("),
    (r"\.getInteger\(", ".getInt("),
    (r"\.setBoolean\(", ".putBoolean("),
    (r"\.setString\(", ".putString("),
    (r"\.setLong\(", ".putLong("),
    (r"\.setDouble\(", ".putDouble("),
    (r"\.setFloat\(", ".putFloat("),
    (r"\.setByte\(", ".putByte("),
    (r"\.setShort\(", ".putShort("),
    (r"\.setIntArray\(", ".putIntArray("),
    (r"\.hasKey\(", ".contains("),
    (r"\.removeTag\(", ".remove("),
    (r"\.appendTag\(", ".add("),
    (r"\.tagCount\(\)", ".size()"),
    (r"\.getCompoundTagAt\(", ".getCompound("),
    (r"\.getKeySet\(\)", ".getAllKeys()"),
    (r"\.getItemDamage\(\)", ".getDamageValue()"),
    (r"\.setItemDamage\(", ".setDamageValue("),
    (r"\.getMaxDamage\(\)", ".getMaxDamage()"),
    (r"\.splitStack\(", ".split("),
    (r"\.isItemEqual\(", ".sameItem("),
    (r"ItemStack\.areItemStackTagsEqual\(", "ItemStack.isSameItemSameTags("),
    (r"\.getDisplayName\(\)", ".getHoverName()"),
    (r"\.sendMessage\(", ".sendSystemMessage("),
    (r"\.sendStatusMessage\(([^;]*), true\)", r".displayClientMessage(\1, true)"),
    (r"new TextComponentTranslation\(", "Component.translatable("),
    (r"new TextComponentString\(", "Component.literal("),
    (r"\.getHeldItem\(", ".getItemInHand("),
    (r"\.isSneaking\(\)", ".isShiftKeyDown()"),
    (r"\.getRNG\(\)", ".getRandom()"),
    (r"(?<![\w.])rand\.", "random."),
    (r"\.rand\b", ".random"),
    (r"\.posX\b", ".getX()"),
    (r"\.posY\b", ".getY()"),
    (r"\.posZ\b", ".getZ()"),
    (r"\.getPosition\(\)", ".blockPosition()"),
    (r"\.attackEntityFrom\(", ".hurt("),
    (r"\.addPotionEffect\(", ".addEffect("),
    (r"(?<=[a-z]layer)\.inventory\.", ".getInventory()."),
    (r"\.getItemStackFromSlot\(", ".getItemBySlot("),
    (r"\.getEntityWorld\(\)", ".level()"),
    (r"\.getEntitiesWithinAABB\(", ".getEntitiesOfClass("),
    (r"\.getWorldTime\(\)", ".getDayTime()"),
    (r"\.isRaining\(\)", ".isRaining()"),
    (r"\.isDaytime\(\)", ".isDay()"),
    (r"\.canSeeSky\(", ".canSeeSky("),
    (r"\.getBiome\(", ".getBiome("),
    (r"\.getLightFor\(", ".getBrightness("),
    (r"\.notifyBlockUpdate\(", ".sendBlockUpdated("),
    (r"\.notifyNeighborsOfStateChange\(([^,]+), ([^,]+), (true|false)\)", r".updateNeighborsAt(\1, \2)"),
    (r"\.scheduleUpdate\(", ".scheduleTick("),
    (r"\.playSound\(null, ", ".playSound(null, "),
    (r"\.spawnParticle\(", ".sendParticles("),
    (r"ParticleTypes\.SMOKE_LARGE\b", "ParticleTypes.LARGE_SMOKE"),
    (r"ParticleTypes\.SMOKE_NORMAL\b", "ParticleTypes.SMOKE"),
    (r"ParticleTypes\.REDSTONE\b", "ParticleTypes.DUST"),
    (r"ParticleTypes\.WATER_SPLASH\b", "ParticleTypes.SPLASH"),
    (r"ParticleTypes\.SPELL_WITCH\b", "ParticleTypes.WITCH"),
    (r"ParticleTypes\.FIREWORKS_SPARK\b", "ParticleTypes.FIREWORK"),
    (r"ParticleTypes\.CLOUD\b", "ParticleTypes.CLOUD"),
    (r"ParticleTypes\.CRIT_MAGIC\b", "ParticleTypes.ENCHANTED_HIT"),
    (r"CapabilityItemHandler\.ITEM_HANDLER_CAPABILITY", "ForgeCapabilities.ITEM_HANDLER"),
    (r"CapabilityFluidHandler\.FLUID_HANDLER_CAPABILITY", "ForgeCapabilities.FLUID_HANDLER"),
    (r"CapabilityFluidHandler\.FLUID_HANDLER_ITEM_CAPABILITY", "ForgeCapabilities.FLUID_HANDLER_ITEM"),
    (r"CapabilityEnergy\.ENERGY", "ForgeCapabilities.ENERGY"),
    (r"@SideOnly\(Side\.CLIENT\)", "@OnlyIn(Dist.CLIENT)"),
    (r"Tags\.MOD_ID", "Ohmworks.MOD_ID"),
    (r"\.getRegistryName\(\)", ".builtInRegistryHolder().key().location()"),
]


POS_RULE = (r"(?<![\w.])pos(?=[.,);\s\]])", "worldPosition")


def port(text, tile=False):
    out = []
    for line in text.splitlines():
        m = re.match(r"import (static )?([\w.]+);", line)
        if m and m.group(2) in IMPORTS:
            new = IMPORTS[m.group(2)]
            for imp in [i for i in new.split(";") if i]:
                out.append(f"import {imp};")
            continue
        if m and m.group(2) == "mods.ohmworks.Tags":
            continue
        out.append(line)
    text = "\n".join(out) + "\n"
    for old, new in WORDS.items():
        text = re.sub(rf"\b{old}\b", new, text)
    for pattern, repl in MEMBERS:
        text = re.sub(pattern, repl, text)
    if tile:  # the field of block entities; parameters named pos elsewhere stay
        text = re.sub(POS_RULE[0], POS_RULE[1], text)
    return text


def main():
    force = "--force" in sys.argv
    targets = [a for a in sys.argv[1:] if not a.startswith("--")]
    files = []
    if targets:
        for t in targets:
            p = SRC / t
            files += sorted(p.rglob("*.java")) if p.is_dir() else [p.with_suffix(".java") if p.suffix != ".java" else p]
    else:
        files = sorted(SRC.rglob("*.java"))
    done = 0
    for f in files:
        rel = f.relative_to(SRC)
        dst = DST / rel
        if dst.exists() and not force:
            continue
        dst.parent.mkdir(parents=True, exist_ok=True)
        dst.write_text(port(f.read_text(encoding="utf-8"), f.name.startswith("Tile")), encoding="utf-8", newline="\n")
        done += 1
    print(f"ported {done} files")


if __name__ == "__main__":
    main()
