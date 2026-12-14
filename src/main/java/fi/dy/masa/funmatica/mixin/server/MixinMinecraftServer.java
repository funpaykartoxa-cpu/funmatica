package fi.dy.masa.funmatica.mixin.server;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.funmatica.scheduler.TaskScheduler;

@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServer
{
    @Shadow public abstract boolean isDedicatedServer();
    @Shadow public abstract boolean shouldInformAdmins();

    @Inject(method = "logTickMethodTime", at = @At("HEAD"))
    private void funmatica_onServerTickOmegaHackFixBecauseLunarBreaksMinecraftEvenThoughABooleanSupplierIsAlwaysSupposedToBeThereEvenAccordingToMojangMappingsButIsNotWhenYouAreRunningLunarAndTheyCannotExplainWhyThisWouldBreakButItDoesEvenThoughNothingHasChangedInMinecraftUnlessYouArePlayingWithLunar(long startTime, CallbackInfo ci)
    {
        if (!this.isDedicatedServer() && this.shouldInformAdmins())
        {
            TaskScheduler.getInstanceServer().runTasks();
        }
    }
}
