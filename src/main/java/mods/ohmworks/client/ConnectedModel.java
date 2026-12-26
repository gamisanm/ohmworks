package mods.ohmworks.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import org.lwjgl.util.vector.Vector3f;

import mods.ohmworks.block.BlockCasing;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockPartFace;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelRotation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.property.IExtendedBlockState;

/** A formed casing: each face picks one of sixteen sprites by the sides it joins. */
public class ConnectedModel implements IBakedModel {

    private static final FaceBakery BAKERY = new FaceBakery();
    private final IBakedModel plain;
    private final TextureAtlasSprite[] sprites;
    /** Quads by face and mask, baked once. */
    private final BakedQuad[][] quads = new BakedQuad[6][16];

    public ConnectedModel(IBakedModel plain, TextureAtlasSprite[] sprites) {
        this.plain = plain;
        this.sprites = sprites;
        for (EnumFacing face : EnumFacing.values()) {
            for (int mask = 0; mask < 16; mask++) {
                BlockPartFace part = new BlockPartFace(face, -1, "", new BlockFaceUV(new float[] {0, 0, 16, 16}, 0));
                quads[face.getIndex()][mask] = BAKERY.makeBakedQuad(new Vector3f(0, 0, 0), new Vector3f(16, 16, 16), part,
                        sprites[mask], face, ModelRotation.X0_Y0, null, false, true);
            }
        }
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        if (side == null) {
            return Collections.emptyList();
        }
        int joins = 0;
        if (state instanceof IExtendedBlockState) {
            Integer value = ((IExtendedBlockState) state).getValue(BlockCasing.JOINS);
            joins = value == null ? 0 : value;
        }
        List<BakedQuad> list = new ArrayList<>(1);
        list.add(quads[side.getIndex()][joins >> side.getIndex() * 4 & 15]);
        return list;
    }

    @Override
    public boolean isAmbientOcclusion() {
        return plain.isAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean isBuiltInRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return sprites[0];
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemCameraTransforms getItemCameraTransforms() {
        return plain.getItemCameraTransforms();
    }

    @Override
    public ItemOverrideList getOverrides() {
        return plain.getOverrides();
    }
}
