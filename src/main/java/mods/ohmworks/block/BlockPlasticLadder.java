package mods.ohmworks.block;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.SoundType;

/** A light plastic ladder: a ladder like any other, which rust and fire do not touch. */
public class BlockPlasticLadder extends BlockLadder {

    public BlockPlasticLadder() {
        setSoundType(SoundType.LADDER);
    }
}
