package fi.dy.masa.funmatica.scheduler.tasks;

import java.nio.file.Path;
import java.util.*;
import javax.annotation.Nullable;
import com.google.common.collect.ImmutableMap;
import org.jetbrains.annotations.NotNull;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.funmatica.data.EntityDataManager;
import fi.dy.masa.funmatica.data.SchematicHolder;
import fi.dy.masa.funmatica.render.infohud.InfoHud;
import fi.dy.masa.funmatica.schematic.FunmaticaSchematic;
import fi.dy.masa.funmatica.selection.AreaSelection;
import fi.dy.masa.funmatica.selection.Box;
import fi.dy.masa.funmatica.util.PositionUtils;
import fi.dy.masa.funmatica.util.FuntimeUtils;

public class TaskSaveSchematic extends TaskProcessChunkBase
{
    private final FunmaticaSchematic schematic;
    private final BlockPos origin;
    private final ImmutableMap<@NotNull String, @NotNull Box> subRegions;
    private final Set<UUID> existingEntities = new HashSet<>();
    @Nullable private final Path dir;
    @Nullable private final String fileName;
    private final FunmaticaSchematic.SchematicSaveInfo info;
    private final boolean overrideFile;
    protected final boolean fromSchematicWorld;
    private boolean blockedByServerRestriction;

    public TaskSaveSchematic(FunmaticaSchematic schematic, AreaSelection area, FunmaticaSchematic.SchematicSaveInfo info)
    {
        this(null, null, schematic, area, info, false);
    }

    public TaskSaveSchematic(@Nullable Path dir, @Nullable String fileName, FunmaticaSchematic schematic, AreaSelection area, FunmaticaSchematic.SchematicSaveInfo info, boolean overrideFile)
    {
        super("funmatica.gui.label.task_name.save_schematic");

        this.dir = dir;
        this.fileName = fileName;
        this.schematic = schematic;
        this.origin = area.getEffectiveOrigin();
        this.subRegions = area.getAllSubRegions();
        this.info = info;
        this.overrideFile = overrideFile;
        this.fromSchematicWorld = info.fromSchematicWorld();

        this.addPerChunkBoxes(area.getAllSubRegionBoxes());
    }

    @Override
    public boolean canExecute()
    {
        
        if (FuntimeUtils.isFuntimeServer())
        {
            this.blockedByServerRestriction = true;
            return false;
        }

        return super.canExecute();
    }

    @Override
    protected boolean canProcessChunk(ChunkPos pos)
    {
        if (this.fromSchematicWorld)
        {
            return this.schematicWorld != null && this.schematicWorld.getChunkSource().hasChunk(pos.x(), pos.z());
        }

        
        if ((EntityDataManager.getInstance().hasServuxServer() ||
            EntityDataManager.getInstance().getIfReceivedBackupPackets()) &&
            Objects.equals(EntityDataManager.getInstance().getBestWorld(), this.clientWorld))
        {
            if (EntityDataManager.getInstance().hasCompletedChunk(pos))
            {
                return this.areSurroundingChunksLoaded(pos, this.clientWorld, 0);
            }
            else if (EntityDataManager.getInstance().hasPendingChunk(pos) == false)
            {
                ImmutableMap<@NotNull String, @NotNull IntBoundingBox> volumes = PositionUtils.getBoxesWithinChunk(pos.x(), pos.z(), this.subRegions);
                int minY = 319;         
                int maxY = -60;

                for (Map.Entry<String, IntBoundingBox> volumeEntry : volumes.entrySet())
                {
                    IntBoundingBox bb = volumeEntry.getValue();

                    minY = Math.min(bb.minY(), minY);
                    maxY = Math.max(bb.maxY(), maxY);
                }

                if (this.areSurroundingChunksLoaded(pos, this.clientWorld, 0))
                {
                    if (EntityDataManager.getInstance().hasServuxServer())
                    {
                        EntityDataManager.getInstance().requestServuxBulkEntityData(pos, minY, maxY);
                    }
                    else if (EntityDataManager.getInstance().getIfReceivedBackupPackets())
                    {
                        EntityDataManager.getInstance().requestBackupBulkEntityData(pos, minY, maxY);
                    }
                }
                else
                {
                    return false;
                }
            }

            return false;
        }

        return this.areSurroundingChunksLoaded(pos, this.clientWorld, 0);
    }

    @Override
    protected boolean processChunk(ChunkPos pos)
    {
        Level world = this.fromSchematicWorld ? this.schematicWorld : this.world;
        ImmutableMap<@NotNull String, @NotNull IntBoundingBox> volumes = PositionUtils.getBoxesWithinChunk(pos.x(), pos.z(), this.subRegions);
        this.schematic.takeBlocksFromWorldWithinChunk(world, volumes, this.subRegions, this.info);

        if (this.info.ignoreEntities() == false)
        {
            this.schematic.takeEntitiesFromWorldWithinChunk(world, pos.x(), pos.z(), volumes, this.subRegions, this.existingEntities, this.origin);
        }

        if ((EntityDataManager.getInstance().hasServuxServer() ||
            EntityDataManager.getInstance().getIfReceivedBackupPackets()) &&
            EntityDataManager.getInstance().hasCompletedChunk(pos) &&
            Objects.equals(EntityDataManager.getInstance().getBestWorld(), this.clientWorld))
        {
            EntityDataManager.getInstance().markCompletedChunkDirty(pos);
            
        }

        return true;
    }

    @Override
    protected void onStop()
    {
        if (this.finished)
        {
            long time = System.currentTimeMillis();
            this.schematic.getMetadata().setTimeCreated(time);
            this.schematic.getMetadata().setTimeModified(time);
            this.schematic.getMetadata().setTotalBlocks(this.schematic.getTotalBlocksReadFromWorld());

            if (this.dir != null)
            {
                if (this.schematic.writeToFile(this.dir, this.fileName, this.overrideFile))
                {
                    if (this.printCompletionMessage)
                    {
                        InfoUtils.showGuiOrInGameMessage(MessageType.SUCCESS, "funmatica.message.schematic_saved_as", this.fileName);
                    }
                }
                else
                {
                    InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.message.error.schematic_save_failed", this.fileName);
                }
            }
            
            else
            {
                String name = this.schematic.getMetadata().getName();
                SchematicHolder.getInstance().addSchematic(this.schematic, true);

                if (this.printCompletionMessage)
                {
                    InfoUtils.showGuiOrInGameMessage(MessageType.SUCCESS, "funmatica.message.in_memory_schematic_created", name);
                }
            }
        }
        else
        {
            if (this.blockedByServerRestriction)
            {
                FuntimeUtils.showSaveBlockedMessage();
            }
            else
            {
                InfoUtils.showGuiOrInGameMessage(MessageType.WARNING, "funmatica.message.error.schematic_save_interrupted");
            }
        }

        InfoHud.getInstance().removeInfoHudRenderer(this, false);

        this.notifyListener();
    }
}
