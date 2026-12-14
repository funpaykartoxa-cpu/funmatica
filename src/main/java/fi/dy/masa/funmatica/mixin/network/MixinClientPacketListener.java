package fi.dy.masa.funmatica.mixin.network;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.data.EntityDataManager;
import fi.dy.masa.funmatica.util.SchematicWorldRefresher;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTagQueryPacket;

@Mixin(ClientPacketListener.class)
public abstract class MixinClientPacketListener
{
    @Inject(method = "handleLevelChunkWithLight", at = @At("RETURN"))
    private void funmatica_onUpdateChunk(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci)
    {
        int chunkX = packet.x();
        int chunkZ = packet.z();
        

        if (Configs.Visuals.ENABLE_RENDERING.getBooleanValue() &&
            Configs.Visuals.ENABLE_SCHEMATIC_RENDERING.getBooleanValue())
        {
            SchematicWorldRefresher.INSTANCE.markSchematicChunksForRenderUpdate(chunkX, chunkZ);
        }

        DataManager.getSchematicPlacementManager().onClientChunkLoad(chunkX, chunkZ);
        
    }

    @Inject(method = "handleForgetLevelChunk", at = @At("RETURN"))
    private void funmatica_onChunkUnload(ClientboundForgetLevelChunkPacket packet, CallbackInfo ci)
    {
        if (Configs.Generic.LOAD_ENTIRE_SCHEMATICS.getBooleanValue() == false)
        {
            
            DataManager.getSchematicPlacementManager().onClientChunkUnload(packet.pos().x(), packet.pos().z());
        }
    }

    @Inject(method = "handleSystemChat", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void funmatica_onGameMessage(ClientboundSystemChatPacket packet, CallbackInfo ci)
    {
        if (DataManager.onChatMessage(packet.content()))
        {
            ci.cancel();
        }
    }

    


    @Inject(method = "handleCustomPayload", at = @At("HEAD"))
    private void funmatica_onCustomPayload(CustomPacketPayload payload, CallbackInfo ci)
    {
        if (payload.type().id().equals(DataManager.CARPET_HELLO))
        {
            Funmatica.debugLog("MixinClientPlayNetworkHandler#funmatica_onCustomPayload(): received carpet hello packet");
            DataManager.setIsCarpetServer(true);
        }
        else if (payload.type().id().getNamespace().equals("servux"))
        {
            DataManager.setHasServuxServer(true);
        }
    }

    @Inject(method = "handleTagQueryPacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DebugQueryHandler;handleResponse(ILnet/minecraft/nbt/CompoundTag;)Z"))
    private void funmatica_onQueryResponse(ClientboundTagQueryPacket packet, CallbackInfo ci)
    {
        if (Configs.Generic.ENTITY_DATA_SYNC_BACKUP.getBooleanValue())
        {
            EntityDataManager.getInstance().handleVanillaQueryNbt(packet.getTransactionId(), packet.getTag());
        }
    }

    @Inject(method = "handleCommands", at = @At("RETURN"))
    private void minihud_onCommandTree(CallbackInfo ci)
    {
        if (Configs.Generic.ENTITY_DATA_SYNC_BACKUP.getBooleanValue())
        {
            
            EntityDataManager.getInstance().resetOpCheck();
        }
    }
}
