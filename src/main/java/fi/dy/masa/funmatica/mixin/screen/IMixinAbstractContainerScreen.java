package fi.dy.masa.funmatica.mixin.screen;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface IMixinAbstractContainerScreen
{
    @Accessor("leftPos")
    int funmatica_getX();

    @Accessor("topPos")
    int funmatica_getY();
}
