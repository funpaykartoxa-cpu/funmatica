package fi.dy.masa.funmatica.mixin.entity;

import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SignBlockEntity.class)
public interface IMixinSignBlockEntity
{
    @Accessor("frontText")
    SignText funmatica_getFrontText();

    @Accessor("backText")
    SignText funmatica_getBackText();
}
