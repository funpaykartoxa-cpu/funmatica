package fi.dy.masa.funmatica.schematic.container;

import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;

import fi.dy.masa.malilib.util.data.tag.ListData;

public interface IFunmaticaBlockStatePalette
{
    void setResizer(IFunmaticaBlockStatePaletteResizer resizer);

    



    int idFor(BlockState state);

    


    @Nullable
    BlockState getBlockState(int indexKey);

    int getPaletteSize();

    void readFromData(ListData tagList);

    ListData writeToData();

    





    boolean setMapping(List<BlockState> list);

    List<BlockState> fromMapping();
}
