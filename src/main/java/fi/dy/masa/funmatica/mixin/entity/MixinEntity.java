package fi.dy.masa.funmatica.mixin.entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import fi.dy.masa.funmatica.util.invoker.IEntityInvoker;
import net.minecraft.world.entity.Entity;

@Mixin(Entity.class)
public abstract class MixinEntity implements IEntityInvoker
{
    @Shadow protected boolean wasTouchingWater;

    public MixinEntity()
    {
        super();
    }

    @Override
    public void funmatica$toggleTouchingWater(boolean toggle)
    {
        if (toggle != this.wasTouchingWater)
        {
            this.wasTouchingWater = toggle;
        }
    }
}
