package fi.dy.masa.funmatica.mixin.screen;

import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.malilib.compat.sodium.SodiumCompat;
import fi.dy.masa.funmatica.render.schematic.BlockModelCacheSchematic;

@Mixin(VideoSettingsScreen.class)
public abstract class MixinVideoSettingsScreen
{
	@Inject(method = "removed", at = @At("TAIL"))
	private void funmatica_onVideoSettingsClose(CallbackInfo ci)
	{
		if (!SodiumCompat.hasSodium())
		{
			BlockModelCacheSchematic.INSTANCE.onReloadResources();
		}
	}
}
