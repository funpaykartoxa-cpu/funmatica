package fi.dy.masa.funmatica.mixin.client;

import net.minecraft.util.profiling.ActiveProfiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ActiveProfiler.class)
public interface IMixinActiveProfiler
{
    @Accessor("started")
    boolean funmatica_isStarted();
}
