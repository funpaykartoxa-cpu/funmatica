package fi.dy.masa.funmatica.schematic.conversion;

import java.util.*;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import fi.dy.masa.malilib.util.data.Schema;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.funmatica.schematic.container.FunmaticaBlockStateContainer;
import fi.dy.masa.funmatica.schematic.conversion.SchematicConversionFixers.IStateFixer;


public class SchematicConverter
{
    
    private final Map<Class<? extends Block>, IStateFixer> fixersPerBlock = new IdentityHashMap<>();

    private SchematicConverter()
    {
    }

    public static SchematicConverter createForSchematica()
    {
        SchematicConverter converter = new SchematicConverter();
        converter.addPostUpdateBlocksSchematica();
        return converter;
    }

    public static SchematicConverter createForFunmatica(int sourceDataVersion)
    {
        SchematicConverter converter = new SchematicConverter();
        converter.addPostUpdateBlocksFunmatica(sourceDataVersion);
        return converter;
    }

    public static boolean getConvertedStatesForBlock(int schematicBlockId, String blockName, BlockState[] paletteOut)
    {
        int shiftedOldVanillaId = SchematicConversionMaps.getOldNameToShiftedBlockId(blockName);
        int successCount = 0;

        
        if (shiftedOldVanillaId >= 0)
        {
            for (int meta = 0; meta < 16; ++meta)
            {
                
                BlockState state = SchematicConversionMaps.get_1_13_2_StateForIdMeta((shiftedOldVanillaId & 0xFFF0) | meta);

                if (state != null)
                {
                    paletteOut[(schematicBlockId << 4) | meta] = state;
                    ++successCount;
                    
                }
            }
        }
        else
        {
            InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "Failed to convert block with old name '" + blockName + "'");
        }

        return successCount > 0;
    }

    public static boolean getVanillaBlockPalette(BlockState[] paletteOut)
    {
        for (int idMeta = 0; idMeta < paletteOut.length; ++idMeta)
        {
            BlockState state = SchematicConversionMaps.get_1_13_2_StateForIdMeta(idMeta);

            if (state != null)
            {
                paletteOut[idMeta] = state;
            }
        }

        return true;
    }

    public BlockState[] getBlockStatePaletteForBlockPalette(String[] blockPalette)
    {
        BlockState[] palette = new BlockState[blockPalette.length * 16];
        Arrays.fill(palette, Blocks.AIR.defaultBlockState());

        for (int schematicBlockId = 0; schematicBlockId < blockPalette.length; ++schematicBlockId)
        {
            String blockName = blockPalette[schematicBlockId];
            SchematicConverter.getConvertedStatesForBlock(schematicBlockId, blockName, palette);
        }

        return palette;
    }

    




    public Map<BlockState, IStateFixer> createPostProcessStateFilter(BlockState[] palette)
    {
        return this.createPostProcessStateFilter(Arrays.asList(palette));
    }

    




    public Map<BlockState, IStateFixer> createPostProcessStateFilter(Collection<BlockState> palette)
    {
        
        
        Map<BlockState, IStateFixer> postProcessingStateFixers = new IdentityHashMap<>();
        for (BlockState state : palette)
        {
            if (this.needsPostProcess(state))
            {
                postProcessingStateFixers.put(state, this.getFixerFor(state));
            }
        }

        return postProcessingStateFixers;

    }

    private boolean needsPostProcess(BlockState state)
    {
        return state.isAir() == false && this.fixersPerBlock.containsKey(state.getBlock().getClass());
    }

    @Nullable
    private IStateFixer getFixerFor(BlockState state)
    {
        return this.fixersPerBlock.get(state.getBlock().getClass());
    }

    public static void postProcessBlocks(FunmaticaBlockStateContainer container, @Nullable Map<BlockPos, CompoundData> tiles,
                                         Map<BlockState, IStateFixer> postProcessingFilter)
    {
        final int sizeX = container.getSize().getX();
        final int sizeY = container.getSize().getY();
        final int sizeZ = container.getSize().getZ();
        BlockReaderFunmaticaContainer reader = new BlockReaderFunmaticaContainer(container, tiles);
        BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos();

        for (int y = 0; y < sizeY; ++y)
        {
            for (int z = 0; z < sizeZ; ++z)
            {
                for (int x = 0; x < sizeX; ++x)
                {
                    BlockState state = container.get(x, y, z);
                    IStateFixer fixer = postProcessingFilter.get(state);

                    if (fixer != null)
                    {
                        posMutable.set(x, y, z);
                        BlockState stateFixed = fixer.fixState(reader, state, posMutable);

                        if (stateFixed != state)
                        {
                            container.set(x, y, z, stateFixed);
                        }
                    }
                }
            }
        }
    }

    private void addPostUpdateBlocksFunmatica(int sourceVersion)
    {
        if (sourceVersion < Schema.SCHEMA_17W47A.getDataVersion())
        {
            
            this.fixersPerBlock.put(RedstoneWireBlock.class, SchematicConversionFixers.FIXER_REDSTONE_WIRE_ADJACENCY);
        }
        else if (sourceVersion < Schema.SCHEMA_20W22A.getDataVersion())
        {
            
            this.fixersPerBlock.put(RedstoneWireBlock.class, SchematicConversionFixers.FIXER_REDSTONE_CROSS);
        }
        
        if (sourceVersion < Schema.SCHEMA_20W06A.getDataVersion())
        {
            this.fixersPerBlock.put(WallBlock.class, WallStateFixer.INSTANCE);
        }

        
        if (sourceVersion < Schema.SCHEMA_17W47A.getDataVersion())
        {
            this.fixersPerBlock.put(BannerBlock.class,     SchematicConversionFixers.FIXER_BANNER);
            this.fixersPerBlock.put(WallBannerBlock.class, SchematicConversionFixers.FIXER_BANNER_WALL);
            this.fixersPerBlock.put(BedBlock.class,        SchematicConversionFixers.FIXER_BED);
            this.fixersPerBlock.put(FlowerPotBlock.class,  SchematicConversionFixers.FIXER_FLOWER_POT);
            this.fixersPerBlock.put(NoteBlock.class,       SchematicConversionFixers.FIXER_NOTE_BLOCK);
            this.fixersPerBlock.put(SkullBlock.class,      SchematicConversionFixers.FIXER_SKULL);
            this.fixersPerBlock.put(WallSkullBlock.class,  SchematicConversionFixers.FIXER_SKULL_WALL);
        }

        
        if (sourceVersion < Schema.SCHEMA_23W12A.getDataVersion())
        {
            this.fixersPerBlock.put(WallSignBlock.class,     SchematicConversionFixers.FIXER_SIGN);
            this.fixersPerBlock.put(StandingSignBlock.class, SchematicConversionFixers.FIXER_SIGN);
        }
    }

    
    private void addPostUpdateBlocksSchematica()
    {
        
        this.fixersPerBlock.put(ChorusPlantBlock.class,             SchematicConversionFixers.FIXER_CHORUS_PLANT);
        this.fixersPerBlock.put(DoorBlock.class,                    SchematicConversionFixers.FIXER_DOOR);
        this.fixersPerBlock.put(FenceBlock.class,                   SchematicConversionFixers.FIXER_FENCE);
        this.fixersPerBlock.put(FenceGateBlock.class,               SchematicConversionFixers.FIXER_FENCE_GATE);
        this.fixersPerBlock.put(FireBlock.class,                    SchematicConversionFixers.FIXER_FIRE);
        this.fixersPerBlock.put(GrassBlock.class,                   SchematicConversionFixers.FIXER_DIRT_SNOWY);
        this.fixersPerBlock.put(MyceliumBlock.class,                SchematicConversionFixers.FIXER_DIRT_SNOWY);
        this.fixersPerBlock.put(IronBarsBlock.class,                SchematicConversionFixers.FIXER_PANE); 
        this.fixersPerBlock.put(RepeaterBlock.class,                SchematicConversionFixers.FIXER_REDSTONE_REPEATER);
        this.fixersPerBlock.put(RedstoneWireBlock.class,            SchematicConversionFixers.FIXER_REDSTONE_WIRE_ADJACENCY); 
        this.fixersPerBlock.put(SnowyBlock.class,                   SchematicConversionFixers.FIXER_DIRT_SNOWY); 
        this.fixersPerBlock.put(StemBlock.class,                    SchematicConversionFixers.FIXER_STEM);
        this.fixersPerBlock.put(StainedGlassPaneBlock.class,        SchematicConversionFixers.FIXER_PANE);
        this.fixersPerBlock.put(StairBlock.class,                   SchematicConversionFixers.FIXER_STAIRS);
        this.fixersPerBlock.put(TallFlowerBlock.class,              SchematicConversionFixers.FIXER_DOUBLE_PLANT);
        this.fixersPerBlock.put(DoublePlantBlock.class,             SchematicConversionFixers.FIXER_DOUBLE_PLANT);
        this.fixersPerBlock.put(TripWireBlock.class,                SchematicConversionFixers.FIXER_TRIPWIRE);
        this.fixersPerBlock.put(VineBlock.class,                    SchematicConversionFixers.FIXER_VINE);
        this.fixersPerBlock.put(WallBlock.class, WallStateFixer.INSTANCE);

        
        this.fixersPerBlock.put(BannerBlock.class,                  SchematicConversionFixers.FIXER_BANNER);
        this.fixersPerBlock.put(WallBannerBlock.class,              SchematicConversionFixers.FIXER_BANNER_WALL);
        this.fixersPerBlock.put(BedBlock.class,                     SchematicConversionFixers.FIXER_BED);
        this.fixersPerBlock.put(FlowerPotBlock.class,               SchematicConversionFixers.FIXER_FLOWER_POT);
        this.fixersPerBlock.put(NoteBlock.class,                    SchematicConversionFixers.FIXER_NOTE_BLOCK);
        this.fixersPerBlock.put(SkullBlock.class,                   SchematicConversionFixers.FIXER_SKULL);
        this.fixersPerBlock.put(WallSkullBlock.class,               SchematicConversionFixers.FIXER_SKULL_WALL);
        
        this.fixersPerBlock.put(WallSignBlock.class,                SchematicConversionFixers.FIXER_SIGN);
        this.fixersPerBlock.put(StandingSignBlock.class,            SchematicConversionFixers.FIXER_SIGN);
    }

    public static class BlockReaderFunmaticaContainer implements IBlockReaderWithData
    {
        private final FunmaticaBlockStateContainer container;
        private final Map<BlockPos, CompoundData> blockEntityData;
        private final Vec3i size;
        private final BlockState air;

        public BlockReaderFunmaticaContainer(FunmaticaBlockStateContainer container, @Nullable Map<BlockPos, CompoundData> blockEntityData)
        {
            this.container = container;
            this.blockEntityData = blockEntityData != null ? blockEntityData : new HashMap<>();
            this.size = container.getSize();
            this.air = Blocks.AIR.defaultBlockState();
        }

        @Override
        public @Nonnull BlockState getBlockState(BlockPos pos)
        {
            if (pos.getX() >= 0 && pos.getX() < this.size.getX() &&
                pos.getY() >= 0 && pos.getY() < this.size.getY() &&
                pos.getZ() >= 0 && pos.getZ() < this.size.getZ())
            {
                return this.container.get(pos.getX(), pos.getY(), pos.getZ());
            }

            return this.air;
        }

        @Override
        public @Nonnull FluidState getFluidState(@Nonnull BlockPos pos)
        {
            
            return this.getBlockState(pos).getFluidState();
        }

        @Override
        @Nullable
        public BlockEntity getBlockEntity(@Nonnull BlockPos pos)
        {
            return null;
        }

        @Override
        @Nullable
        public CompoundData getBlockEntityData(BlockPos pos)
        {
            return this.blockEntityData.get(pos);
        }
    }
}
