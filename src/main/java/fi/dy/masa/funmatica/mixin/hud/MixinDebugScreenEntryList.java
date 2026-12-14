package fi.dy.masa.funmatica.mixin.hud;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.funmatica.render.FunmaticaDebugHud;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;

@Mixin(DebugScreenEntryList.class)
public abstract class MixinDebugScreenEntryList
{
	@Inject(method = "rebuildCurrentList", at = @At("TAIL"))
	private void funmatica_updateVisibleEntries(CallbackInfo ci)
	{
		FunmaticaDebugHud.INSTANCE.checkConfig();
	}
}
