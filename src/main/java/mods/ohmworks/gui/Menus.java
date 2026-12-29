package mods.ohmworks.gui;

import mods.ohmworks.Ohmworks;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The windows of the mod. One serves every machine; its layout follows from the machine. */
public final class Menus {

    public static final DeferredRegister<MenuType<?>> REGISTER = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Ohmworks.MOD_ID);

    public static final RegistryObject<MenuType<ContainerMachine>> MACHINE =
            REGISTER.register("machine", () -> IForgeMenuType.create(ContainerMachine::new));

    private Menus() {}

    /** Server side: opens the machine's window for the player. */
    public static void open(Player player, TileEnergy tile) {
        if (player instanceof ServerPlayer server) {
            NetworkHooks.openScreen(server, new SimpleMenuProvider((id, inventory, p) -> new ContainerMachine(id, inventory, tile),
                    tile.getBlockState().getBlock().getName()), tile.getBlockPos());
        }
    }
}
