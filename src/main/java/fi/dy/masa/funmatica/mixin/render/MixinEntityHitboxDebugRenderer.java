package fi.dy.masa.funmatica.mixin.render;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.util.debug.DebugValueAccess;
import net.minecraft.util.profiling.ActiveProfiler;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.mixin.client.IMixinActiveProfiler;
import fi.dy.masa.funmatica.render.FunmaticaRenderer;
import fi.dy.masa.funmatica.util.invoker.IEntityHitboxDebugRendererInvoker;

@Mixin(EntityHitboxDebugRenderer.class)
public abstract class MixinEntityHitboxDebugRenderer implements IEntityHitboxDebugRendererInvoker
{
	@Shadow protected abstract void showHitboxes(Entity entity, float partialTicks, boolean isServerEntity);

	@Inject(method = "emitGizmos", at = @At("TAIL"))
	private void funmatica_renderEntityHitboxes(double camX, double camY, double camZ,
	                                             DebugValueAccess debugValues,
	                                             Frustum frustum, float partialTicks,
	                                             CallbackInfo ci)
	{
		if (Configs.Visuals.ENABLE_RENDERING.getBooleanValue() &&
			Configs.Visuals.ENABLE_SCHEMATIC_RENDERING.getBooleanValue() &&
			Configs.Visuals.RENDER_SCHEMATIC_ENTITIES.getBooleanValue())
		{
			ProfilerFiller profiler = Profiler.get();

			if (profiler instanceof ActiveProfiler ps && !((IMixinActiveProfiler) ps).funmatica_isStarted())
			{
				profiler.startTick();
			}

			FunmaticaRenderer.getInstance().renderEntityDebugHitboxes((IEntityHitboxDebugRendererInvoker) this, camX, camY, camZ, debugValues, frustum, partialTicks, profiler);
		}
	}

	@Override
	public void funmatica$addEntityHitbox(Entity entity, float partialTicks, boolean serverEntity)
	{
		this.showHitboxes(entity, partialTicks, serverEntity);
	}
}
