package fi.dy.masa.funmatica.mixin.render;

import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.profiling.ActiveProfiler;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.malilib.compat.sodium.SodiumCompat;
import fi.dy.masa.funmatica.mixin.client.IMixinActiveProfiler;
import fi.dy.masa.funmatica.render.FunmaticaRenderer;
import fi.dy.masa.funmatica.util.SchematicWorldRefresher;

@Mixin(value = LevelExtractor.class, priority = 600)
public abstract class MixinLevelExtractor
{
	@Shadow private @Nullable ClientLevel level;
	@Shadow @Final private Minecraft minecraft;
	@Unique private ProfilerFiller profiler;

	@Unique
	private void funmatica$prepareProfiler()
	{
		if (this.profiler == null)
		{
			this.profiler = Profiler.get();
		}
		if (this.profiler instanceof ActiveProfiler ps && !((IMixinActiveProfiler) ps).funmatica_isStarted())
		{
			this.profiler.startTick();
		}
	}

	@Inject(method = "allChanged", at = @At("RETURN"))
	private void funmatica_onLoadRenderers(CallbackInfo ci)
	{
		
		if (this.level != null && this.level == this.minecraft.level)
		{
			this.funmatica$prepareProfiler();
			FunmaticaRenderer.getInstance().loadRenderers(this.profiler);
			SchematicWorldRefresher.INSTANCE.updateAll();
		}
	}

	
	@Inject(method = "extract",
	        at = @At(value = "INVOKE",
	                 target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V",
	                 ordinal = 2, shift = At.Shift.BEFORE))
	private void funmatica_onExtractLevel(DeltaTracker deltaTracker, Camera camera, float deltaPartialTick, CallbackInfo ci,
	                                       @Local Frustum cullFrustum)
	{
		this.funmatica$prepareProfiler();
		FunmaticaRenderer.getInstance().piecewisePrepare(cullFrustum, this.profiler);

		







		FunmaticaRenderer.getInstance().piecewiseUpdate(camera, this.profiler);
		FunmaticaRenderer.getInstance().scheduleTranslucentSorting(camera.position(), this.profiler);
	}

	@Inject(method = "extractVisibleEntities", at = @At(value = "RETURN"))
	private void funmatica_onPostPrepareEntities(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci)
	{
		

		this.funmatica$prepareProfiler();
		FunmaticaRenderer.getInstance().piecewisePrepareEntities(camera, frustum, output, deltaTracker, this.profiler);

		
		if (SodiumCompat.hasSodium())
		{
			FunmaticaRenderer.getInstance().piecewisePrepareBlockEntities(camera, output, deltaTracker.getGameTimeDeltaPartialTick(true), this.profiler);
		}
	}

	@Inject(method = "extractVisibleBlockEntities", at = @At(value = "RETURN"))
	private void funmatica_onPostPrepareBlockEntities(Camera camera, float deltaPartialTick, LevelRenderState levelRenderState, CallbackInfo ci)
	{
		
		if (!SodiumCompat.hasSodium())
		{
			this.funmatica$prepareProfiler();
			FunmaticaRenderer.getInstance().piecewisePrepareBlockEntities(camera, levelRenderState, deltaPartialTick, this.profiler);
		}
	}
}
