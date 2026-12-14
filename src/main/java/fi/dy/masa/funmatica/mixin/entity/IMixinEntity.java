package fi.dy.masa.funmatica.mixin.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface IMixinEntity
{
    @Accessor("level")
    void funmatica_setWorld(Level world);

    @Invoker("readAdditionalSaveData")
    void funmatica_readCustomData(ValueInput view);

    @Accessor("wasTouchingWater")
    boolean funmatica_isTouchingWater();
}
