package fi.dy.masa.funmatica.render.schematic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import org.apache.commons.lang3.tuple.Pair;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;

import fi.dy.masa.funmatica.render.FunmaticaPipelines;

public record ChunkRenderLayers()
{
    public static final List<ChunkSectionLayer> BLOCK_RENDER_LAYERS = getBlockRenderLayers();
    public static final List<OverlayRenderType> TYPES = getTypes();
    public static final HashMap<ChunkSectionLayer, Pair<RenderPipeline, RenderPipeline>> PIPELINE_MAP = getBlockRenderPipelineMap();

    private static List<ChunkSectionLayer> getBlockRenderLayers()
    {
	    
	    return new ArrayList<>(List.of(ChunkSectionLayer.values()));
    }

    private static HashMap<ChunkSectionLayer, Pair<RenderPipeline, RenderPipeline>> getBlockRenderPipelineMap()
    {
        HashMap<ChunkSectionLayer, Pair<RenderPipeline, RenderPipeline>> map = new HashMap<>();

        map.put(ChunkSectionLayer.SOLID,         Pair.of(FunmaticaPipelines.LEGACY_SOLID_TERRAIN,          FunmaticaPipelines.LEGACY_SOLID_TERRAIN_OFFSET));
        map.put(ChunkSectionLayer.CUTOUT,        Pair.of(FunmaticaPipelines.LEGACY_CUTOUT_TERRAIN,         FunmaticaPipelines.LEGACY_CUTOUT_TERRAIN_OFFSET));
        map.put(ChunkSectionLayer.TRANSLUCENT,   Pair.of(FunmaticaPipelines.LEGACY_TRANSLUCENT,            FunmaticaPipelines.LEGACY_TRANSLUCENT_OFFSET));

        return map;
    }

    public static Pair<RenderPipeline, RenderPipeline> getWireframe()
    {
        return Pair.of(FunmaticaPipelines.LEGACY_WIREFRAME, FunmaticaPipelines.LEGACY_WIREFRAME_OFFSET);
    }

    private static List<OverlayRenderType> getTypes()
    {
        
        return Arrays.stream(OverlayRenderType.values()).toList();
    }

    public static String getFriendlyName(RenderType layer)
    {
        String base = layer.toString();
        String[] results1;

        if (base.contains(":"))
        {
            String[] results2;

            results1 = base.split(":", 2);

            if (results1[0].contains("["))
            {
                results2 = results1[0].split("\\[");

                return layer.format() + "/" + results2[1];
            }

            return layer.format() + "/" + results1[0];
        }

        return layer.format() + "/" + base;
    }
}
