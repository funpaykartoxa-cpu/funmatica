package fi.dy.masa.funmatica.util;

import javax.annotation.Nullable;
import org.jetbrains.annotations.ApiStatus;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.registry.Registry;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.malilib.util.game.PlacementUtils;
import fi.dy.masa.funmatica.world.SchematicWorldHandler;




@ApiStatus.Experimental
public class PickBlockUtils
{
	
    @Nullable
    public static InteractionHand doPickBlockForStack(ItemStack stack)
    {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null)
        {
            return null;
        }

        boolean ignoreNbt = false;
        InteractionHand hand = EntityUtils.getUsedHandForItem(player, stack, ignoreNbt);

        if (stack.isEmpty() == false && hand == null)
        {
            
            



			return null;
        }

        if (hand != null)
        {
            InventoryUtils.preRestockHand(player, hand, 6, true);
        }

        return hand;
    }

    
	@Nullable
    public static InteractionHand pickBlockLast()
    {
        Minecraft mc = Minecraft.getInstance();
        Level world = mc.level;
        BlockPos pos = Registry.BLOCK_PLACEMENT_POSITION_HANDLER.getCurrentPlacementPosition();

        if (mc.player == null)
        {
            return null;
        }

        
        if (pos == null)
        {
            double reach = mc.player.blockInteractionRange();
            Entity entity = mc.getCameraEntity();

			if (entity != null)
			{
				pos = RayTraceUtils.getPickBlockLastTrace(world, entity, reach, true);
			}
        }

        if (pos != null && world != null && PlacementUtils.isReplaceable(world, pos, true))
        {
            return doPickBlockForPosition(pos);
        }

        return null;
    }

	
    @Nullable
    private static InteractionHand doPickBlockForPosition(BlockPos pos)
    {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null)
        {
            return null;
        }

        Level world = SchematicWorldHandler.getSchematicWorld();
        Level clientWorld = mc.level;
        if (world == null || clientWorld == null)
        {
            return null;
        }
        BlockState state = world.getBlockState(pos);

        ItemStack stack = state.getBlock().asItem().getDefaultInstance();

        boolean ignoreNbt = false;

        if (stack.isEmpty() == false)
        {
            InteractionHand hand = EntityUtils.getUsedHandForItem(player, stack, ignoreNbt);

            if (hand == null)
            {
                if (player.isCreative() && GuiBase.isCtrlDown())
                {
                    BlockEntity te = world.getBlockEntity(pos);

                    
                    
                    
                    if (te != null && mc.level.isEmptyBlock(pos))
                    {
                        stack = stack.copy();
                        
                        
                        BlockUtils.setStackNbt(stack, te, clientWorld.registryAccess());
                    }
                }

                return doPickBlockForStack(stack);
            }

            return hand;
        }

        return null;
    }
}
