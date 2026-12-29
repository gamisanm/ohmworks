package mods.ohmworks.client;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import org.joml.Vector3f;

import mods.ohmworks.block.BlockCasing;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

/** A formed casing: each face picks one of sixteen sprites by the sides it joins. */
public class ConnectedModel extends BakedModelWrapper<BakedModel> {

    /** Four bits a face, as {@link BlockCasing#joins} gives them. */
    public static final ModelProperty<Integer> JOINS = new ModelProperty<>();
    private static final FaceBakery BAKERY = new FaceBakery();
    private static final ResourceLocation NAME = new ResourceLocation("ohmworks", "connected");

    private final ResourceLocation[] names;
    private TextureAtlasSprite[] sprites;
    /** Quads by face and mask, baked on first use, once the block atlas is stitched. */
    private BakedQuad[][] quads;

    public ConnectedModel(BakedModel plain, ResourceLocation[] names) {
        super(plain);
        this.names = names;
    }

    private void bake() {
        java.util.function.Function<ResourceLocation, TextureAtlasSprite> atlas =
                net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite[] sprites = new TextureAtlasSprite[16];
        for (int mask = 0; mask < 16; mask++) {
            sprites[mask] = atlas.apply(names[mask]);
        }
        BakedQuad[][] quads = new BakedQuad[6][16];
        for (Direction face : Direction.values()) {
            for (int mask = 0; mask < 16; mask++) {
                BlockElementFace part = new BlockElementFace(face, -1, "", new BlockFaceUV(new float[] {0, 0, 16, 16}, 0));
                quads[face.get3DDataValue()][mask] = BAKERY.bakeQuad(new Vector3f(0, 0, 0), new Vector3f(16, 16, 16), part,
                        sprites[mask], face, BlockModelRotation.X0_Y0, null, true, NAME);
            }
        }
        this.quads = quads;
        this.sprites = sprites;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        if (state.getBlock() instanceof BlockCasing casing) {
            return data.derive().with(JOINS, casing.joins(level, pos, state)).build();
        }
        return data;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
            ModelData data, @Nullable RenderType type) {
        if (side == null) {
            return Collections.emptyList();
        }
        Integer value = data.get(JOINS);
        if (quads == null) {
            bake();
        }
        int joins = value == null ? 0 : value;
        return List.of(quads[side.get3DDataValue()][joins >> side.get3DDataValue() * 4 & 15]);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return getQuads(state, side, rand, ModelData.EMPTY, null);
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        if (sprites == null) {
            bake();
        }
        return sprites[0];
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        if (sprites == null) {
            bake();
        }
        return sprites[0];
    }
}
