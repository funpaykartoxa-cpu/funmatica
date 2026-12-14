package fi.dy.masa.funmatica.mixin.model;

import java.util.Map;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FluidStateModelSet.class)
public interface IMixinFluidStateModelSet
{
	@Accessor("modelByFluid")
	Map<Fluid, FluidModel> funmatica_getModelByFluid();

	@Accessor("missingModel")
	FluidModel funmatica_getMissingModel();
}
