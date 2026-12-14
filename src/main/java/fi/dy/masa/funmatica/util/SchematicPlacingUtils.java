package fi.dy.masa.funmatica.util;

import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;

import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.data.tag.ListData;
import fi.dy.masa.malilib.util.data.tag.util.DataTypeUtils;
import fi.dy.masa.malilib.util.nbt.NbtKeys;
import fi.dy.masa.malilib.util.nbt.NbtView;
import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.schematic.FunmaticaSchematic;
import fi.dy.masa.funmatica.schematic.FunmaticaSchematic.EntityInfo;
import fi.dy.masa.funmatica.schematic.container.FunmaticaBlockStateContainer;
import fi.dy.masa.funmatica.schematic.placement.SchematicPlacement;
import fi.dy.masa.funmatica.schematic.placement.SubRegionPlacement;
import fi.dy.masa.funmatica.world.ChunkSchematicState;
import fi.dy.masa.funmatica.world.WorldSchematic;

public class SchematicPlacingUtils
{
    public static boolean placeToWorldWithinChunk(Level world,
                                                  ChunkPos chunkPos,
                                                  SchematicPlacement schematicPlacement,
                                                  ReplaceBehavior replace,
                                                  PasteLayerBehavior layerBehavior,
                                                  boolean notifyNeighbors)
    {
        FunmaticaSchematic schematic = schematicPlacement.getSchematic();
        Set<String> regionsTouchingChunk = schematicPlacement.getRegionsTouchingChunk(chunkPos.x(), chunkPos.z());
        BlockPos origin = schematicPlacement.getOrigin();
        boolean allSuccess = true;

        
        
        if (world instanceof WorldSchematic &&
            layerBehavior != PasteLayerBehavior.ALL)
        {
            layerBehavior = PasteLayerBehavior.ALL;
        }

        try
        {
            if (notifyNeighbors == false)
            {
                WorldUtils.setShouldPreventBlockUpdates(world, true);
            }

            for (String regionName : regionsTouchingChunk)
            {
                FunmaticaBlockStateContainer container = schematic.getSubRegionContainer(regionName);

                if (container == null)
                {
                    allSuccess = false;
                    continue;
                }

                SubRegionPlacement placement = schematicPlacement.getRelativeSubRegionPlacement(regionName);

                if (placement.isEnabled())
                {
                    Map<BlockPos, CompoundData> blockEntityMap = schematic.getBlockEntityMapForRegion(regionName);
                    Map<BlockPos, ScheduledTick<Block>> scheduledBlockTicks = schematic.getScheduledBlockTicksForRegion(regionName);
                    Map<BlockPos, ScheduledTick<Fluid>> scheduledFluidTicks = schematic.getScheduledFluidTicksForRegion(regionName);

                    if (placeBlocksWithinChunk(world, chunkPos, regionName, container, blockEntityMap,
                                               origin, schematicPlacement, placement, scheduledBlockTicks,
                                               scheduledFluidTicks, replace, layerBehavior, notifyNeighbors) == false)
                    {
                        allSuccess = false;
                        Funmatica.LOGGER.warn("Invalid/missing schematic data in schematic '{}' for sub-region '{}'", schematic.getMetadata().getName(), regionName);
                    }

                    List<EntityInfo> entityList = schematic.getEntityListForRegion(regionName);

                    if (schematicPlacement.ignoreEntities() == false &&
                        placement.ignoreEntities() == false && entityList != null)
                    {
                        placeEntitiesToWorldWithinChunk(world, chunkPos, entityList, origin, schematicPlacement, placement, layerBehavior);
                    }
                }
            }
        }
        finally
        {
            WorldUtils.setShouldPreventBlockUpdates(world, false);
        }

        return allSuccess;
    }

    public static boolean placeBlocksWithinChunk(Level world, ChunkPos chunkPos, String regionName,
                                                 FunmaticaBlockStateContainer container,
                                                 Map<BlockPos, CompoundData> blockEntityMap,
                                                 BlockPos origin,
                                                 SchematicPlacement schematicPlacement,
                                                 SubRegionPlacement placement,
                                                 @Nullable Map<BlockPos, ScheduledTick<Block>> scheduledBlockTicks,
                                                 @Nullable Map<BlockPos, ScheduledTick<Fluid>> scheduledFluidTicks,
                                                 ReplaceBehavior replace,
                                                 PasteLayerBehavior layerBehavior,
                                                 boolean notifyNeighbors)
    {
        IntBoundingBox bounds = schematicPlacement.getBoxWithinChunkForRegion(regionName, chunkPos.x(), chunkPos.z());
        Vec3i regionSize = schematicPlacement.getSchematic().getAreaSizeAsVec3i(regionName);

        if (bounds == null || container == null || blockEntityMap == null || regionSize == null)
        {
            return false;
        }

        BlockPos regionPos = placement.getPos();

        
        BlockPos size = PositionUtils.getRelativeEndPositionFromAreaSize(regionSize);
        BlockPos posEndRel = (new BlockPos(size.getX(), size.getY(), size.getZ())).offset(regionPos);
        BlockPos posMinRel = PositionUtils.getMinCorner(regionPos, posEndRel);

        
        BlockPos regionPosTransformed = PositionUtils.getTransformedBlockPos(regionPos, schematicPlacement.getMirror(), schematicPlacement.getRotation());

        
        BlockPos boxMinRel = new BlockPos(bounds.minX() - origin.getX() - regionPosTransformed.getX(), 0, bounds.minZ() - origin.getZ() - regionPosTransformed.getZ());
        BlockPos boxMaxRel = new BlockPos(bounds.maxX() - origin.getX() - regionPosTransformed.getX(), 0, bounds.maxZ() - origin.getZ() - regionPosTransformed.getZ());

        
        boxMinRel = PositionUtils.getReverseTransformedBlockPos(boxMinRel, placement.getMirror(), placement.getRotation());
        boxMaxRel = PositionUtils.getReverseTransformedBlockPos(boxMaxRel, placement.getMirror(), placement.getRotation());

        boxMinRel = PositionUtils.getReverseTransformedBlockPos(boxMinRel, schematicPlacement.getMirror(), schematicPlacement.getRotation());
        boxMaxRel = PositionUtils.getReverseTransformedBlockPos(boxMaxRel, schematicPlacement.getMirror(), schematicPlacement.getRotation());

        
        boxMinRel = boxMinRel.subtract(posMinRel.subtract(regionPos));
        boxMaxRel = boxMaxRel.subtract(posMinRel.subtract(regionPos));

        BlockPos posMin = PositionUtils.getMinCorner(boxMinRel, boxMaxRel);
        BlockPos posMax = PositionUtils.getMaxCorner(boxMinRel, boxMaxRel);

        
        BlockPos totalRegionPosTransformed = regionPosTransformed.offset(origin);

        final int startX = posMin.getX();
        final int startZ = posMin.getZ();
        final int endX = posMax.getX();
        final int endZ = posMax.getZ();

        final int startY = 0;
        final int endY = Math.abs(regionSize.getY()) - 1;
        BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos();

        

        if (startX < 0 || startZ < 0 || endX >= container.getSize().getX() || endZ >= container.getSize().getZ())
        {
            System.out.printf("DEBUG ============= OUT OF BOUNDS - region: %s, sx: %d, sz: %d, ex: %d, ez: %d - size x: %d z: %d =============\n",
                              regionName, startX, startZ, endX, endZ, container.getSize().getX(), container.getSize().getZ());
            return false;
        }

        final Rotation rotationCombined = schematicPlacement.getRotation().getRotated(placement.getRotation());
        final Mirror mirrorMain = schematicPlacement.getMirror();
        final BlockState barrier = Blocks.BARRIER.defaultBlockState();
        Mirror mirrorSub = placement.getMirror();
        final boolean ignoreInventories = Configs.Generic.PASTE_IGNORE_INVENTORY.getBooleanValue();

        if (mirrorSub != Mirror.NONE &&
            (schematicPlacement.getRotation() == Rotation.CLOCKWISE_90 ||
            schematicPlacement.getRotation() == Rotation.COUNTERCLOCKWISE_90))
        {
            mirrorSub = mirrorSub == Mirror.FRONT_BACK ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK;
        }

        final int posMinRelMinusRegX = posMinRel.getX() - regionPos.getX();
        final int posMinRelMinusRegY = posMinRel.getY() - regionPos.getY();
        final int posMinRelMinusRegZ = posMinRel.getZ() - regionPos.getZ();



        for (int y = startY; y <= endY; ++y)
        {
            for (int z = startZ; z <= endZ; ++z)
            {
                for (int x = startX; x <= endX; ++x)
                {
                    BlockState state = container.get(x, y, z);

                    if (state.getBlock() == Blocks.STRUCTURE_VOID)
                    {
                        continue;
                    }

                    posMutable.set(x, y, z);
                    CompoundData teNBT = blockEntityMap.get(posMutable);
                    BlockPos origPos = posMutable.immutable();

                    posMutable.set(posMinRelMinusRegX + x,
                                   posMinRelMinusRegY + y,
                                   posMinRelMinusRegZ + z);

                    BlockPos pos = PositionUtils.getTransformedPlacementPosition(posMutable, schematicPlacement, placement);
                    pos = pos.offset(totalRegionPosTransformed);

                    if (!shouldPasteBlock(pos, layerBehavior))
                    {

                        continue;
                    }

                    BlockState stateOld = world.getBlockState(pos);

                    if ((replace == ReplaceBehavior.NONE && stateOld.isAir() == false) ||
                        (replace == ReplaceBehavior.WITH_NON_AIR && state.isAir() == true))
                    {
                        continue;
                    }

                    
                    if (state.hasBlockEntity() && state.is(Blocks.CHEST) &&
                        !ignoreInventories && mirrorMain != Mirror.NONE &&
                        !(state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) &&
                        Configs.Generic.FIX_CHEST_MIRROR.getBooleanValue())
                    {
                        Direction facing = state.getValue(ChestBlock.FACING);
                        Direction.Axis axis = facing.getAxis();
                        ChestType type = state.getValue(ChestBlock.TYPE).getOpposite();

                        if (mirrorMain != Mirror.NONE && axis != Direction.Axis.Y)
                        {
                            Direction facingAdj = type == ChestType.LEFT ? facing.getCounterClockWise(Direction.Axis.Y) : facing.getClockWise(Direction.Axis.Y);
                            BlockPos posAdj = origPos.relative(facingAdj);

                            if (blockEntityMap.containsKey(posAdj))
                            {
                                teNBT = blockEntityMap.getOrDefault(posAdj, teNBT).copy();
                            }
                        }
                    }

                    if (Configs.Generic.PASTE_ALWAYS_USE_PERSISTENT.getBooleanValue() && state.is(BlockTags.LEAVES))
                    {
                        if (state.getValue(LeavesBlock.PERSISTENT) == false)
                        {
                            state = state.setValue(LeavesBlock.PERSISTENT, true);
                        }
                    }

                    if (mirrorMain != Mirror.NONE) { state = state.mirror(mirrorMain); }
                    if (mirrorSub != Mirror.NONE)  { state = state.mirror(mirrorSub); }
                    if (rotationCombined != Rotation.NONE) { state = state.rotate(rotationCombined); }

                    BlockEntity te = world.getBlockEntity(pos);

                    if (te != null)
                    {
                        if (te instanceof Container)
                        {
                            ((Container) te).clearContent();
                        }

                        world.setBlock(pos, barrier, 0x14);
                    }

                    if (world.setBlock(pos, state, 0x12) && teNBT != null)
                    {
                        te = world.getBlockEntity(pos);

                        if (te != null)
                        {
                            teNBT = teNBT.copy();
                            teNBT.putInt("x", pos.getX());
                            teNBT.putInt("y", pos.getY());
                            teNBT.putInt("z", pos.getZ());

                            if (ignoreInventories)
                            {
                                teNBT.remove("Items");
                            }

                            try
                            {
                                NbtView view = NbtView.getReader(teNBT, world.registryAccess());
                                te.loadWithComponents(view.getReader());

                                if (ignoreInventories && te instanceof Container)
                                {
                                    ((Container) te).clearContent();
                                }
                            }
                            catch (Exception e)
                            {
                                Funmatica.LOGGER.warn("Failed to load BlockEntity data for {} @ {}", state, pos);
                            }
                        }
                    }
                }
            }
        }

        if (world instanceof WorldSchematic ws)
        {
            if (!ws.getChunk(chunkPos.x(), chunkPos.z()).getState().atLeast(ChunkSchematicState.FILLED))
            {
                ws.getChunkSource().setChunkState(chunkPos.x(), chunkPos.z(), ChunkSchematicState.FILLED);
            }
        }

        if (world instanceof ServerLevel serverWorld)
        {
            IntBoundingBox box = new IntBoundingBox(startX, startY, startZ, endX, endY, endZ);

            if (scheduledBlockTicks != null && scheduledBlockTicks.isEmpty() == false)
            {
                LevelTicks<Block> scheduler = serverWorld.getBlockTicks();

                for (Map.Entry<BlockPos, ScheduledTick<Block>> entry : scheduledBlockTicks.entrySet())
                {
                    BlockPos pos = entry.getKey();

                    if (box.contains(pos))
                    {
                        posMutable.set(posMinRelMinusRegX + pos.getX(),
                                       posMinRelMinusRegY + pos.getY(),
                                       posMinRelMinusRegZ + pos.getZ());

                        pos = PositionUtils.getTransformedPlacementPosition(posMutable, schematicPlacement, placement);
                        pos = pos.offset(totalRegionPosTransformed);
                        ScheduledTick<Block> tick = entry.getValue();

                        if (world.getBlockState(pos).getBlock() == tick.type())
                        {
                            scheduler.schedule(new ScheduledTick<>(tick.type(), pos, tick.triggerTick(), tick.priority(), tick.subTickOrder()));
                        }
                    }
                }
            }

            if (scheduledFluidTicks != null && scheduledFluidTicks.isEmpty() == false)
            {
                LevelTicks<Fluid> scheduler = serverWorld.getFluidTicks();

                for (Map.Entry<BlockPos, ScheduledTick<Fluid>> entry : scheduledFluidTicks.entrySet())
                {
                    BlockPos pos = entry.getKey();

                    if (box.contains(pos))
                    {
                        posMutable.set(posMinRelMinusRegX + pos.getX(),
                                       posMinRelMinusRegY + pos.getY(),
                                       posMinRelMinusRegZ + pos.getZ());

                        pos = PositionUtils.getTransformedPlacementPosition(posMutable, schematicPlacement, placement);
                        pos = pos.offset(totalRegionPosTransformed);
                        ScheduledTick<Fluid> tick = entry.getValue();

                        if (world.getBlockState(pos).getFluidState().getType() == tick.type())
                        {
                            scheduler.schedule(new ScheduledTick<>(tick.type(), pos, tick.triggerTick(), tick.priority(), tick.subTickOrder()));
                        }
                    }
                }
            }
        }

        if (notifyNeighbors)
        {
            for (int y = startY; y <= endY; ++y)
            {
                for (int z = startZ; z <= endZ; ++z)
                {
                    for (int x = startX; x <= endX; ++x)
                    {
                        posMutable.set(posMinRelMinusRegX + x,
                                       posMinRelMinusRegY + y,
                                       posMinRelMinusRegZ + z);
                        BlockPos pos = PositionUtils.getTransformedPlacementPosition(posMutable, schematicPlacement, placement);
                        pos = pos.offset(totalRegionPosTransformed);
                        world.updateNeighborsAt(pos, world.getBlockState(pos).getBlock());
                    }
                }
            }
        }

        return true;
    }

    private static void dumpBlockEntityMap(Map<BlockPos, CompoundData> teMap)
    {
        System.out.print("DUMP TE-MAP:\n");

        for (BlockPos pos : teMap.keySet())
        {
            CompoundData nbt = teMap.get(pos);

            System.out.printf("  pos[%s]: %s\n", pos.toShortString(), nbt.toString());
        }

        System.out.print("DUMP TE-MAP -- END\n");
    }

    public static void placeEntitiesToWorldWithinChunk(Level world, ChunkPos chunkPos,
                                                       List<EntityInfo> entityList,
                                                       BlockPos origin,
                                                       SchematicPlacement schematicPlacement,
                                                       SubRegionPlacement placement,
                                                       PasteLayerBehavior layerBehavior)
    {
        BlockPos regionPos = placement.getPos();

        if (entityList == null)
        {
            return;
        }

        BlockPos regionPosRelTransformed = PositionUtils.getTransformedBlockPos(regionPos, schematicPlacement.getMirror(), schematicPlacement.getRotation());
        final int offX = regionPosRelTransformed.getX() + origin.getX();
        final int offY = regionPosRelTransformed.getY() + origin.getY();
        final int offZ = regionPosRelTransformed.getZ() + origin.getZ();
        final double minX = (chunkPos.x() << 4);
        final double minZ = (chunkPos.z() << 4);
        final double maxX = (chunkPos.x() << 4) + 16;
        final double maxZ = (chunkPos.z() << 4) + 16;

        final Rotation rotationCombined = schematicPlacement.getRotation().getRotated(placement.getRotation());
        final Mirror mirrorMain = schematicPlacement.getMirror();
        Mirror mirrorSub = placement.getMirror();

        if (mirrorSub != Mirror.NONE &&
            (schematicPlacement.getRotation() == Rotation.CLOCKWISE_90 ||
             schematicPlacement.getRotation() == Rotation.COUNTERCLOCKWISE_90))
        {
            mirrorSub = mirrorSub == Mirror.FRONT_BACK ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK;
        }

        for (EntityInfo info : entityList)
        {
            Vec3 pos = info.posVec();
            pos = PositionUtils.getTransformedPosition(pos, schematicPlacement.getMirror(), schematicPlacement.getRotation());
            pos = PositionUtils.getTransformedPosition(pos, placement.getMirror(), placement.getRotation());
            double x = pos.x + offX;
            double y = pos.y + offY;
            double z = pos.z + offZ;
            float[] origRot = new float[2];

            if (!shouldPasteEntity(new Vec3(x, y, z), layerBehavior))
            {

                continue;
            }

            if (x >= minX && x < maxX && z >= minZ && z < maxZ)
            {
                CompoundData tag = info.nbt().copy();
                String id = tag.getStringOrDefault("id", "");


                Vec3 p = DataTypeUtils.readVec3dFromListTag(tag);
                Vec3 pn = new Vec3(x, y, z);

                
                if (p == null || (!p.equals(pn)))
                {
                    p = pn;

                    DataTypeUtils.putVec3dCodec(tag, pn, NbtKeys.POS);
                }

                
                
                
                if (id.equals("minecraft:glow_item_frame") ||
                    id.equals("minecraft:item_frame") ||
                    id.equals("minecraft:leash_knot") ||
                    id.equals("minecraft:painting"))
                {
                    tag.putInt("TileX", (int) p.x);
                    tag.putInt("TileY", (int) p.y);
                    tag.putInt("TileZ", (int) p.z);

                    
                    BlockPos ps = tag.getCodec(NbtKeys.ATTACHED_BLOCK_POS, BlockPos.CODEC).orElse(null);
                    BlockPos nps = new BlockPos((int) x, (int) y, (int) z);

                    if (ps == null || (!ps.equals(nps)))
                    {
                        tag.putCodec(NbtKeys.ATTACHED_BLOCK_POS, BlockPos.CODEC, nps);
                    }
                }

                ListData rotation = tag.getList("Rotation");
                origRot[0] = rotation.getFloatAt(0);
                origRot[1] = rotation.getFloatAt(1);

                
                
                BlockPos lp = tag.getCodec(NbtKeys.LEASH, BlockPos.CODEC).orElse(null);

                if (lp != null && !lp.equals(BlockPos.ZERO))
                {
                    final int adjX = lp.getX() + offX;
                    final int adjY = lp.getY() + offY;
                    final int adjZ = lp.getZ() + offZ;

                    BlockPos nlp = new BlockPos(adjX, adjY, adjZ);
                    tag.putCodec(NbtKeys.LEASH, BlockPos.CODEC, nlp);
                }

                
                BlockPos hp = tag.getCodec(NbtKeys.HOME_POS, BlockPos.CODEC).orElse(null);

                if (hp != null && !hp.equals(BlockPos.ZERO))
                {
                    final int hr = tag.getIntOrDefault(NbtKeys.HOME_RADIUS, -1);
                    final int adjX = hp.getX() + offX;
                    final int adjY = hp.getY() + offY;
                    final int adjZ = hp.getZ() + offZ;

                    if (hr > 0)
                    {
                        BlockPos nhp = new BlockPos(adjX, adjY, adjZ);
                        tag.putCodec(NbtKeys.HOME_POS, BlockPos.CODEC, nhp);
                    }
                }

                Entity entity = EntityUtils.createEntityAndPassengersFromData(tag, world);

                if (entity != null)
                {
                    rotateEntity(entity, x, y, z, rotationCombined, mirrorMain, mirrorSub);
                    

                    
                    if (entity instanceof LivingEntity living && living.isSleeping())
                    {
                        living.setSleepingPos(BlockPos.containing(x, y, z));
                    }

                    
                    
                    
                    
                    
                    if (entity instanceof Painting paintingEntity)
                    {
                        Direction right = paintingEntity.getDirection().getCounterClockWise();

                        if ((paintingEntity.getVariant().value().width() % 2) == 0 &&
                            right.getAxisDirection() == AxisDirection.POSITIVE)
                        {
                            x -= 1.0 * right.getStepX();
                            z -= 1.0 * right.getStepZ();
                        }

                        if ((paintingEntity.getVariant().value().height() % 2) == 0)
                        {
                            y -= 1.0;
                        }

                        entity.setPos(x, y, z);
                    }
                    if (entity instanceof ItemFrame frameEntity)
                    {
                        if (frameEntity.getYRot() != origRot[0] && (frameEntity.getXRot() == 90.0F || frameEntity.getXRot() == -90.0F))
                        {
                            
                            frameEntity.setYRot(origRot[0]);
                        }
                    }

                    EntityUtils.spawnEntityAndPassengersInWorld(entity, world);

                    if (entity instanceof Display || entity instanceof Leashable)
                    {
                        entity.tick(); 
                    }
                }
            }
        }
    }

    public static void rotateEntity(Entity entity, double x, double y, double z,
                                    Rotation rotationCombined, Mirror mirrorMain, Mirror mirrorSub)
    {
        float rotationYaw = entity.getYRot();

        if (mirrorMain != Mirror.NONE)         { rotationYaw = entity.mirror(mirrorMain); }
        if (mirrorSub != Mirror.NONE)          { rotationYaw = entity.mirror(mirrorSub); }
        if (rotationCombined != Rotation.NONE) { rotationYaw += entity.getYRot() - entity.rotate(rotationCombined); }

        entity.snapTo(x, y, z, rotationYaw, entity.getXRot());
        EntityUtils.setEntityRotations(entity, rotationYaw, entity.getXRot());
    }

    public static boolean shouldPasteBlock(BlockPos pos, PasteLayerBehavior layerBehavior)
    {
        if (layerBehavior == PasteLayerBehavior.ALL)
        {
            return true;
        }

        return DataManager.getRenderLayerRange().isPositionWithinRange(pos);
    }

    public static boolean shouldPasteEntity(Vec3 pos, PasteLayerBehavior layerBehavior)
    {
        if (layerBehavior == PasteLayerBehavior.ALL)
        {
            return true;
        }

        return DataManager.getRenderLayerRange().isPositionWithinRange((int) pos.x(), (int) pos.y(), (int) pos.z());
    }
}
