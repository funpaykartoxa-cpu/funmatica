package fi.dy.masa.funmatica.mixin.network;

import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundSectionBlocksUpdatePacket.class)
public interface IMixinClientboundSectionBlocksUpdatePacket
{
    @Accessor("sectionPos")
    SectionPos funmatica_getSection();
}
