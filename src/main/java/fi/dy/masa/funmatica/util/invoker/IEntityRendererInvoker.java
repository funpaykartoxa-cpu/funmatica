package fi.dy.masa.funmatica.util.invoker;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;





public interface IEntityRendererInvoker
{
	<E extends Entity> EntityRenderer<? super E, ?> funmatica_getEntityRendererNullSafe(E entity);
	<E extends Entity> EntityRenderState funmatica_getRenderStateNullSafe(E entity, float tickProgress);
	<E extends Entity> boolean funmatica_shouldRender(E entity, final Frustum culler, double camX, final double camY, final double camZ);
}
