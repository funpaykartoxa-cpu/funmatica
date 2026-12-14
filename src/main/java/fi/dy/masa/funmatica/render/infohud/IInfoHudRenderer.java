package fi.dy.masa.funmatica.render.infohud;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import fi.dy.masa.malilib.config.HudAlignment;

public interface IInfoHudRenderer
{
    



    boolean getShouldRenderText(RenderPhase phase);

    



    default boolean getShouldRenderCustom()
    {
        return false;
    }

    



    default boolean shouldRenderInGuis()
    {
        return false;
    }

    



    List<String> getText(RenderPhase phase);

    





    default int render(GuiGraphicsExtractor drawContext, int xOffset, int yOffset, HudAlignment alignment)
    {
        return 0;
    }
}
