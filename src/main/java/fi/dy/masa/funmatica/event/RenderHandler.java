package fi.dy.masa.funmatica.event;

import java.util.function.Supplier;
import org.joml.Vector4f;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.profiling.ProfilerFiller;

import fi.dy.masa.malilib.interfaces.IRenderer;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.util.GuiUtils;
import fi.dy.masa.funmatica.Reference;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.gui.GuiSchematicManager;
import fi.dy.masa.funmatica.render.OverlayRenderer;
import fi.dy.masa.funmatica.render.infohud.InfoHud;
import fi.dy.masa.funmatica.render.infohud.ToolHud;
import fi.dy.masa.funmatica.tool.ToolMode;

public class RenderHandler implements IRenderer
{
    @Override
    public void onExtractWorldLast(DeltaTracker deltaTracker, Camera camera, float ticks, ProfilerFiller profiler)
    {
        
    }

    @Override
    public void onRenderWorldLast(RenderTarget fb, CameraRenderState cameraState, Frustum culling, RenderBuffers buffers, GpuBufferSlice terrainFog, Vector4f fogColor, ProfilerFiller profiler)
    {
        Minecraft mc = Minecraft.getInstance();

        if (Configs.Visuals.ENABLE_RENDERING.getBooleanValue() && mc.player != null)
        {
            profiler.push("overlay_boxes");
            OverlayRenderer.getInstance().renderBoxes(profiler);

            if (Configs.InfoOverlays.VERIFIER_OVERLAY_ENABLED.getBooleanValue())
            {
                profiler.popPush("overlay_mismatches");
                OverlayRenderer.getInstance().renderSchematicVerifierMismatches(profiler);
            }

            if (DataManager.getToolMode() == ToolMode.REBUILD)
            {
                profiler.popPush("overlay_targeting");
                OverlayRenderer.getInstance().renderSchematicRebuildTargetingOverlay(profiler);
            }





        }
    }

    @Override
    public Supplier<String> getProfilerSectionSupplier()
    {
        return () -> Reference.MOD_ID+"_render_handler";
    }

    @Override
    public void onExtractGuiOverlayPost(GuiContext ctx, float partialTicks, ProfilerFiller profiler)
    {
        if (Configs.Visuals.ENABLE_RENDERING.getBooleanValue() && ctx.mc().player != null)
        {
            profiler.push("overlay_hud");
            
            InfoHud.getInstance().renderHud(ctx);

            if (GuiUtils.getCurrentScreen() == null)
            {
                if (ctx.mc().gui.hud.isHidden() == false)
                {
                    ToolHud.getInstance().renderHud(ctx);
                    profiler.popPush("overlay_hover_info");
                    OverlayRenderer.getInstance().renderHoverInfo(ctx, profiler);
                }

                if (GuiSchematicManager.hasPendingPreviewTask())
                {
                    profiler.popPush("overlay_preview_frame");
                    OverlayRenderer.getInstance().renderPreviewFrame(ctx, profiler);
                }
            }

            profiler.pop();
        }
    }
}
