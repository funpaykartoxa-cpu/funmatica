package fi.dy.masa.funmatica.mixin.render;

import java.util.Map;
import org.jetbrains.annotations.ApiStatus;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.*;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.funmatica.Reference;
import fi.dy.masa.funmatica.compat.iris.IrisCompat;
import fi.dy.masa.funmatica.render.FunmaticaPipelines;

@ApiStatus.Internal
@Mixin(value = RenderPipelines.class, priority = 600)
public abstract class MixinRenderPipelines
{
	@Shadow @Final private static Map<Identifier, RenderPipeline> PIPELINES_BY_LOCATION;

	@Shadow
	private static RenderPipeline register(RenderPipeline pipeline)
	{
		PIPELINES_BY_LOCATION.put(pipeline.getLocation(), pipeline);
		return pipeline;
	}

	@Unique
	private static Identifier getId(String id)
	{
		return Identifier.fromNamespaceAndPath(Reference.MOD_ID, id);
	}

	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void funmatica_onRegisterPipelines(CallbackInfo ci)
	{
		
		FunmaticaPipelines.LEGACY_TERRAIN_STAGE =
				RenderPipeline.builder()
				              .withVertexShader(getId("core/legacy_terrain"))
				              .withFragmentShader(getId("core/legacy_terrain"))
				              .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				              .withBindGroupLayout(BindGroupLayouts.PROJECTION)
				              .withBindGroupLayout(BindGroupLayouts.FOG)
				              .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
				              .withBindGroupLayout(FunmaticaPipelines.LEGACY_TERRAIN_GROUP)
                              .withVertexBinding(0, DefaultVertexFormat.BLOCK)
                              .withColorTargetState(ColorTargetState.DEFAULT)
                              .withPrimitiveTopology(PrimitiveTopology.QUADS)
                              .buildSnippet();

		
		FunmaticaPipelines.LEGACY_SOLID_TERRAIN =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/solid"))
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build());

		FunmaticaPipelines.LEGACY_WIREFRAME =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/wireframe"))
				                       .withPolygonMode(PolygonMode.WIREFRAME)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build());

		FunmaticaPipelines.LEGACY_CUTOUT_TERRAIN =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/cutout"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.5F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build());

		
		FunmaticaPipelines.LEGACY_SOLID_TERRAIN_OFFSET =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/solid/masa/offset"))
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build());

		FunmaticaPipelines.LEGACY_WIREFRAME_OFFSET =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/wireframe/offset"))
				                       .withPolygonMode(PolygonMode.WIREFRAME)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build());

		FunmaticaPipelines.LEGACY_CUTOUT_TERRAIN_OFFSET =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/cutout/offset"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.5F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build());

		
		FunmaticaPipelines.LEGACY_TERRAIN_TRANSLUCENT_STAGE =
				RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_STAGE)
				              .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
				              .buildSnippet();

		
		FunmaticaPipelines.LEGACY_TRANSLUCENT =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_TRANSLUCENT_STAGE)
				                       .withLocation(getId("pipeline/legacy/translucent"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.1F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build());

		FunmaticaPipelines.LEGACY_TRANSLUCENT_OFFSET =
				register(RenderPipeline.builder(FunmaticaPipelines.LEGACY_TERRAIN_TRANSLUCENT_STAGE)
				                       .withLocation(getId("pipeline/legacy/translucent/offset"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.1F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build());

		
		IrisCompat.registerPipelines();
	}
}
