package fi.dy.masa.funmatica.schematic.container;

import net.minecraft.world.level.block.state.BlockState;

public interface IFunmaticaBlockStatePaletteResizer
{
    int onResize(int bits, BlockState state);
}
