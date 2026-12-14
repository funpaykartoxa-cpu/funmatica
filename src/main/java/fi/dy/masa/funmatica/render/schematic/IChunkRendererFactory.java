package fi.dy.masa.funmatica.render.schematic;

import fi.dy.masa.funmatica.render.IWorldSchematicRenderer;
import fi.dy.masa.funmatica.world.WorldSchematic;

public interface IChunkRendererFactory
{
    ChunkRendererSchematicVbo create(WorldSchematic worldIn, IWorldSchematicRenderer worldRenderer);
}
