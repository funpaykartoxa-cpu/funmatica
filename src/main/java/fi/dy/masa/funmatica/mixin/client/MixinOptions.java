package fi.dy.masa.funmatica.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.malilib.compat.sodium.SodiumCompat;
import fi.dy.masa.funmatica.render.schematic.BlockModelCacheSchematic;

@Mixin(Options.class)
public abstract class MixinOptions
{
	@Shadow protected Minecraft minecraft;

	@Inject(method = "save", at = @At("TAIL"))
	private void funmatica_onOptionsSave(CallbackInfo ci)
	{
		
		if (SodiumCompat.hasSodium() && this.minecraft.level != null)
		{
			BlockModelCacheSchematic.INSTANCE.onReloadResources();
		}
	}
}
