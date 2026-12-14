package fi.dy.masa.funmatica.mixin.world;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import fi.dy.masa.funmatica.util.invoker.IWorldUpdateSuppressor;
import net.minecraft.world.level.Level;

@Mixin(Level.class)
public class MixinLevel implements IWorldUpdateSuppressor
{
    @Unique private boolean funmatica_preventBlockUpdates;

    @Override
    public boolean funmatica_getShouldPreventBlockUpdates()
    {
        return this.funmatica_preventBlockUpdates;
    }

    @Override
    public void funmatica_setShouldPreventBlockUpdates(boolean preventUpdates)
    {
        this.funmatica_preventBlockUpdates = preventUpdates;
    }
}
