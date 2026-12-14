package fi.dy.masa.funmatica.schematic.pickblock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.interfaces.ISchematicPickBlockEventListener;
import fi.dy.masa.funmatica.interfaces.ISchematicPickBlockEventManager;
import fi.dy.masa.funmatica.interfaces.ISchematicPickBlockSlotHandler;






public class SchematicPickBlockEventHandler implements ISchematicPickBlockEventManager
{
	private static final SchematicPickBlockEventHandler INSTANCE = new SchematicPickBlockEventHandler();
	private final List<ISchematicPickBlockEventListener> handlers = new ArrayList<>();
	public static SchematicPickBlockEventHandler getInstance() { return INSTANCE; }
	private ItemStack pickStack;
	private ISchematicPickBlockSlotHandler slotHandler;
	private boolean processingCancelled;
	private Supplier<String> processingCancelledBy;

	private SchematicPickBlockEventHandler()
	{
		this.pickStack = ItemStack.EMPTY;
		this.slotHandler = null;
		this.processingCancelled = false;
		this.processingCancelledBy = () -> "not_cancelled";
	}

	@Override
	public void registerSchematicPickBlockEventListener(@Nonnull ISchematicPickBlockEventListener listener)
	{
		if (!this.handlers.contains(listener))
		{
			this.handlers.add(listener);
		}
	}

	@Override
	public SchematicPickBlockEventResult invokeRedirectPickBlockStack(ISchematicPickBlockEventListener listener, ItemStack newStack)
	{
		if (!this.pickStack.isEmpty())
		{
			return SchematicPickBlockEventResult.ERROR;
		}
		else
		{
			this.pickStack = newStack.copy();
			return SchematicPickBlockEventResult.SUCCESS;
		}
	}

	@Override
	public SchematicPickBlockEventResult invokeRedirectPickBlockSlotHandler(ISchematicPickBlockEventListener listener, ISchematicPickBlockSlotHandler slotHandler)
	{
		if (this.slotHandler != null)
		{
			return SchematicPickBlockEventResult.ERROR;
		}
		else
		{
			this.slotHandler = slotHandler;
			return SchematicPickBlockEventResult.SUCCESS;
		}
	}

	@Override
	public boolean hasPickStack()
	{
		return !this.pickStack.isEmpty();
	}

	@Override
	public boolean hasSlotHandler()
	{
		return this.slotHandler != null;
	}

	@Override
	public ItemStack getPickStack()
	{
		return this.pickStack;
	}

	@Override
	public boolean isProcessingCancelled()
	{
		return this.processingCancelled;
	}

	@Override
	public void resetCancelled()
	{
		if (this.isProcessingCancelled())
		{
			this.processingCancelled = false;
			this.processingCancelledBy = () -> "not_cancelled";
		}
	}

	@Override
	public Supplier<String> getProcessingCancelledBy()
	{
		return this.processingCancelledBy;
	}

	@ApiStatus.Internal
	public boolean executePickBlockHandler(Level world, BlockPos pos, ItemStack stack)
	{
		if (this.slotHandler != null)
		{
			SchematicPickBlockEventResult result = this.slotHandler.executePickBlock(world, pos, stack);

			if (result == SchematicPickBlockEventResult.CANCEL)
			{
				Funmatica.LOGGER.warn("SchematicPickBlockEventHandler: Processing cancelled by: {} during 'executePickBlockHandler'", this.slotHandler.getName().get());
				this.processingCancelled = true;
				this.processingCancelledBy = this.slotHandler.getName();
				return true;
			}
			else if (result == SchematicPickBlockEventResult.ERROR)
			{
				Funmatica.LOGGER.error("SchematicPickBlockEventHandler: Error processing 'executePickBlockHandler' from: {}", this.slotHandler.getName().get());
				this.resetCancelled();
			}
			else
			{
				this.resetCancelled();
			}
		}

		return false;
	}

	@ApiStatus.Internal
	public boolean onSchematicPickBlockStart(boolean closest)
	{
		for (ISchematicPickBlockEventListener handler : this.handlers)
		{
			
			if (this.isProcessingCancelled())
			{
				handler.onSchematicPickBlockCancelled(this.getProcessingCancelledBy());
			}
			else
			{
				SchematicPickBlockEventResult result = handler.onSchematicPickBlockStart(closest);

				if (result == SchematicPickBlockEventResult.CANCEL)
				{
					Funmatica.LOGGER.warn("SchematicPickBlockEventHandler: Processing cancelled by: {} during 'onSchematicPickBlockStart'", handler.getName().get());
					this.processingCancelled = true;
					this.processingCancelledBy = handler.getName();
				}
				else if (result == SchematicPickBlockEventResult.ERROR)
				{
					Funmatica.LOGGER.error("SchematicPickBlockEventHandler: Error processing 'onSchematicPickBlockStart' from: {}", handler.getName().get());
					this.resetCancelled();
				}
				else
				{
					this.resetCancelled();
				}
			}
		}

		return this.isProcessingCancelled();
	}

	@ApiStatus.Internal
	public boolean onSchematicPickBlockPreGather(Level schematicWorld, BlockPos pos, BlockState expectedState)
	{
		for (ISchematicPickBlockEventListener handler : this.handlers)
		{
			if (this.isProcessingCancelled())
			{
				handler.onSchematicPickBlockCancelled(this.getProcessingCancelledBy());
			}
			else
			{
				SchematicPickBlockEventResult result = handler.onSchematicPickBlockPreGather(schematicWorld, pos, expectedState);

				if (result == SchematicPickBlockEventResult.CANCEL)
				{
					Funmatica.LOGGER.warn("SchematicPickBlockEventHandler: Processing cancelled by: {} during 'onSchematicPickBlockPreGather'", handler.getName().get());
					this.processingCancelled = true;
					this.processingCancelledBy = handler.getName();
				}
				else if (result == SchematicPickBlockEventResult.ERROR)
				{
					Funmatica.LOGGER.error("SchematicPickBlockEventHandler: Error processing 'onSchematicPickBlockPreGather' from: {}", handler.getName().get());
					this.resetCancelled();
				}
				else
				{
					this.resetCancelled();
				}
			}
		}

		return this.isProcessingCancelled();
	}

	@ApiStatus.Internal
	public boolean onSchematicPickBlockPrePick(Level schematicWorld, BlockPos pos, BlockState expectedState, ItemStack stack)
	{
		for (ISchematicPickBlockEventListener handler : this.handlers)
		{
			if (this.isProcessingCancelled())
			{
				handler.onSchematicPickBlockCancelled(this.getProcessingCancelledBy());
			}
			else
			{
				SchematicPickBlockEventResult result = handler.onSchematicPickBlockPrePick(schematicWorld, pos, expectedState, stack);

				if (result == SchematicPickBlockEventResult.CANCEL)
				{
					Funmatica.LOGGER.warn("SchematicPickBlockEventHandler: Processing cancelled by: {} during 'onSchematicPickBlockPrePick'", handler.getName().get());
					this.processingCancelled = true;
					this.processingCancelledBy = handler.getName();
				}
				else if (result == SchematicPickBlockEventResult.ERROR)
				{
					Funmatica.LOGGER.error("SchematicPickBlockEventHandler: Error processing 'onSchematicPickBlockPrePick' from: {}", handler.getName().get());
					this.resetCancelled();
				}
				else
				{
					this.resetCancelled();
				}
			}
		}

		return this.isProcessingCancelled();
	}

	@ApiStatus.Internal
	public void onSchematicPickBlockSuccess()
	{
		for (ISchematicPickBlockEventListener handler : this.handlers)
		{
			
			if (this.isProcessingCancelled())
			{
				handler.onSchematicPickBlockCancelled(this.getProcessingCancelledBy());
			}
			else
			{
				handler.onSchematicPickBlockSuccess();
			}

			this.resetCancelled();
		}
	}
}
