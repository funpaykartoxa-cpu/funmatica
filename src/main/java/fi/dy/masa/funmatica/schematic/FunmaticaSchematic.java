package fi.dy.masa.funmatica.schematic;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.VisibleForTesting;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.interfaces.IStringConsumer;
import fi.dy.masa.malilib.util.FileNameUtils;
import fi.dy.masa.malilib.util.FileUtils;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.malilib.util.data.Constants;
import fi.dy.masa.malilib.util.data.Schema;
import fi.dy.masa.malilib.util.data.tag.BaseData;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.data.tag.ListData;
import fi.dy.masa.malilib.util.data.tag.LongArrayData;
import fi.dy.masa.malilib.util.data.tag.converter.DataConverterNbt;
import fi.dy.masa.malilib.util.data.tag.util.DataFileUtils;
import fi.dy.masa.malilib.util.data.tag.util.DataTypeUtils;
import fi.dy.masa.malilib.util.nbt.NbtKeys;
import fi.dy.masa.malilib.util.nbt.NbtUtils;
import fi.dy.masa.malilib.util.nbt.NbtView;
import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.data.EntityDataManager;
import fi.dy.masa.funmatica.mixin.world.IMixinLevelTicks;
import fi.dy.masa.funmatica.network.ServuxFunmaticaHandler;
import fi.dy.masa.funmatica.network.ServuxFunmaticaPacket;
import fi.dy.masa.funmatica.scheduler.tasks.TaskPasteSchematicPerChunkDirect;
import fi.dy.masa.funmatica.scheduler.tasks.TaskProcessChunkBase;
import fi.dy.masa.funmatica.scheduler.tasks.TaskSaveSchematic;
import fi.dy.masa.funmatica.schematic.container.IFunmaticaBlockStatePalette;
import fi.dy.masa.funmatica.schematic.container.FunmaticaBlockStateContainer;
import fi.dy.masa.funmatica.schematic.conversion.SchematicConversionFixers;
import fi.dy.masa.funmatica.schematic.conversion.SchematicConversionMaps;
import fi.dy.masa.funmatica.schematic.conversion.SchematicConverter;
import fi.dy.masa.funmatica.schematic.conversion.SchematicDowngradeConverter;
import fi.dy.masa.funmatica.schematic.placement.SchematicPlacement;
import fi.dy.masa.funmatica.schematic.placement.SubRegionPlacement;
import fi.dy.masa.funmatica.schematic.transmit.SchematicBuffer;
import fi.dy.masa.funmatica.schematic.transmit.SchematicBufferManager;
import fi.dy.masa.funmatica.selection.AreaSelection;
import fi.dy.masa.funmatica.selection.Box;
import fi.dy.masa.funmatica.util.*;
import fi.dy.masa.funmatica.world.SchematicWorldHandler;

public class FunmaticaSchematic
{
	public static final String FILE_EXTENSION = ".litematic";
	public static final int SCHEMATIC_VERSION_1_13_2 = 5;
	public static final int MINECRAFT_DATA_VERSION_1_12 = 1139; 
	public static final int MINECRAFT_DATA_VERSION_1_13_2 = 1631; 
	public static final int MINECRAFT_DATA_VERSION_1_20_4 = 3700; 
	public static final int MINECRAFT_DATA_VERSION = SharedConstants.getCurrentVersion().dataVersion().version();
	public static final int SCHEMATIC_VERSION = 7;
	
	
	public static final int SCHEMATIC_VERSION_SUB = 1; 

	private final Map<String, FunmaticaBlockStateContainer> blockContainers = new HashMap<>();
	private final Map<String, Map<BlockPos, CompoundData>> tileEntities = new HashMap<>();
	private final Map<String, Map<BlockPos, ScheduledTick<Block>>> pendingBlockTicks = new HashMap<>();
	private final Map<String, Map<BlockPos, ScheduledTick<Fluid>>> pendingFluidTicks = new HashMap<>();
	private final Map<String, List<EntityInfo>> entities = new HashMap<>();
	private final Map<String, BlockPos> subRegionPositions = new HashMap<>();
	private final Map<String, BlockPos> subRegionSizes = new HashMap<>();
	private final SchematicMetadata metadata = new SchematicMetadata();
	private int totalBlocksReadFromWorld;
	@Nullable
	private final Path schematicFile;
	private final FileType schematicType;

	public FunmaticaSchematic(Path file, CompoundData nbt, FileType type)
	{
		this.readFromData(nbt);
		this.schematicFile = file;
		this.schematicType = type;
	}

	private FunmaticaSchematic(@Nullable Path file)
	{
		this(file, FileType.FUNMATICA_SCHEMATIC);
	}

	private FunmaticaSchematic(@Nullable Path file, FileType schematicType)
	{
		this.schematicFile = file;
		this.schematicType = schematicType;
	}

	@Nullable
	public Path getFile()
	{
		return this.schematicFile;
	}

	public Vec3i getTotalSize()
	{
		return this.metadata.getEnclosingSize();
	}

	public int getTotalBlocksReadFromWorld()
	{
		return this.totalBlocksReadFromWorld;
	}

	public SchematicMetadata getMetadata()
	{
		return this.metadata;
	}

	public int getSubRegionCount()
	{
		return this.blockContainers.size();
	}

	@Nullable
	public BlockPos getSubRegionPosition(String areaName)
	{
		return this.subRegionPositions.get(areaName);
	}

	public Map<String, BlockPos> getAreaPositions()
	{
		ImmutableMap.Builder<String, BlockPos> builder = ImmutableMap.builder();

		for (String name : this.subRegionPositions.keySet())
		{
			BlockPos pos = this.subRegionPositions.get(name);
			builder.put(name, pos);
		}

		return builder.build();
	}

	public Map<String, BlockPos> getAreaSizes()
	{
		ImmutableMap.Builder<String, BlockPos> builder = ImmutableMap.builder();

		for (String name : this.subRegionSizes.keySet())
		{
			BlockPos pos = this.subRegionSizes.get(name);
			builder.put(name, pos);
		}

		return builder.build();
	}

	@Nullable
	public BlockPos getAreaSize(String regionName)
	{
		return this.subRegionSizes.get(regionName);
	}

	@Nullable
	public Vec3i getAreaSizeAsVec3i(String regionName)
	{
		return this.subRegionSizes.get(regionName);
	}

	public Map<String, Box> getAreas()
	{
		ImmutableMap.Builder<String, Box> builder = ImmutableMap.builder();

		for (String name : this.subRegionPositions.keySet())
		{
			BlockPos pos = this.subRegionPositions.get(name);
			BlockPos posEndRel = PositionUtils.getRelativeEndPositionFromAreaSize(this.subRegionSizes.get(name));
			Box box = new Box(pos, pos.offset(posEndRel), name);
			builder.put(name, box);
		}

		return builder.build();
	}

	


	@Nullable
	public static FunmaticaSchematic createFromWorld(Level world, AreaSelection area, SchematicSaveInfo info,
	                                                  String author, IStringConsumer feedback)
	{
		List<Box> boxes = PositionUtils.getValidBoxes(area);

		if (boxes.isEmpty())
		{
			feedback.setString(StringUtils.translate("funmatica.error.schematic.create.no_selections"));
			return null;
		}

		FunmaticaSchematic schematic = new FunmaticaSchematic(null);
		long time = System.currentTimeMillis();

		BlockPos origin = area.getEffectiveOrigin();
		schematic.setSubRegionPositions(boxes, origin);
		schematic.setSubRegionSizes(boxes);

		schematic.takeBlocksFromWorld(world, boxes, info);

		if (info.ignoreEntities == false)
		{
			schematic.takeEntitiesFromWorld(world, boxes, origin);
		}

		schematic.metadata.setAuthor(author);
		schematic.metadata.setName(area.getName());
		schematic.metadata.setTimeCreated(time);
		schematic.metadata.setTimeModified(time);
		schematic.metadata.setRegionCount(boxes.size());
		schematic.metadata.setTotalVolume(PositionUtils.getTotalVolume(boxes));
		schematic.metadata.setEnclosingSize(PositionUtils.getEnclosingAreaSize(boxes));
		schematic.metadata.setTotalBlocks(schematic.totalBlocksReadFromWorld);
		schematic.metadata.setSchematicVersion(SCHEMATIC_VERSION);
		schematic.metadata.setMinecraftDataVersion(MINECRAFT_DATA_VERSION);
		schematic.metadata.setFileType(FileType.FUNMATICA_SCHEMATIC);

		
        







		return schematic;
	}

	







	public static FunmaticaSchematic createEmptySchematic(AreaSelection area, String author)
	{
		List<Box> boxes = PositionUtils.getValidBoxes(area);

		if (boxes.isEmpty())
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, StringUtils.translate("funmatica.error.schematic.create.no_selections"));
			return null;
		}

		FunmaticaSchematic schematic = new FunmaticaSchematic(null);
		schematic.setSubRegionPositions(boxes, area.getEffectiveOrigin());
		schematic.setSubRegionSizes(boxes);
		schematic.metadata.setAuthor(author);
		schematic.metadata.setName(area.getName());
		schematic.metadata.setRegionCount(boxes.size());
		schematic.metadata.setTotalVolume(PositionUtils.getTotalVolume(boxes));
		schematic.metadata.setEnclosingSize(PositionUtils.getEnclosingAreaSize(boxes));
		schematic.metadata.setSchematicVersion(SCHEMATIC_VERSION);
		schematic.metadata.setMinecraftDataVersion(MINECRAFT_DATA_VERSION);
		schematic.metadata.setFileType(FileType.FUNMATICA_SCHEMATIC);

		for (Box box : boxes)
		{
			String regionName = box.getName();
			BlockPos size = box.getSize();
			final int sizeX = Math.abs(size.getX());
			final int sizeY = Math.abs(size.getY());
			final int sizeZ = Math.abs(size.getZ());
			FunmaticaBlockStateContainer container = new FunmaticaBlockStateContainer(sizeX, sizeY, sizeZ);
			schematic.blockContainers.put(regionName, container);
			schematic.tileEntities.put(regionName, new HashMap<>());
			schematic.entities.put(regionName, new ArrayList<>());
			schematic.pendingBlockTicks.put(regionName, new HashMap<>());
			schematic.pendingFluidTicks.put(regionName, new HashMap<>());
		}

		return schematic;
	}

	






	public static FunmaticaSchematic createEmptySchematicFromExisting(@Nonnull FunmaticaSchematic existing, String newAuthor)
	{
		FunmaticaSchematic newSchematic = new FunmaticaSchematic(null, existing.schematicType);

		if (newAuthor.isEmpty() == false)
		{
			newSchematic.metadata.setAuthor(newAuthor);
		}
		else
		{
			newSchematic.metadata.setAuthor(existing.getMetadata().getAuthor());
		}
		newSchematic.metadata.setName(existing.getMetadata().getName());
		newSchematic.metadata.setDescription(existing.getMetadata().getDescription());
		newSchematic.metadata.setTimeCreated(existing.getMetadata().getTimeCreated());
		newSchematic.metadata.setTimeModifiedToNow();
		newSchematic.metadata.setRegionCount(existing.getMetadata().getRegionCount());
		newSchematic.metadata.setTotalVolume(existing.getMetadata().getTotalVolume());
		newSchematic.metadata.setTotalBlocks(existing.getMetadata().getTotalBlocks());
		newSchematic.metadata.setEnclosingSize(existing.getMetadata().getEnclosingSize());
		newSchematic.metadata.setSchematicVersion(existing.getMetadata().getSchematicVersion());
		newSchematic.metadata.setMinecraftDataVersion(existing.getMetadata().getMinecraftDataVersion());
		newSchematic.metadata.setFileType(existing.getMetadata().getFileType());

		return newSchematic;
	}

	public boolean downgradeV7toV6Schematic(FunmaticaSchematic v7Schematic)
	{
		Map<String, Box> areas = v7Schematic.getAreas();

		for (Box box : areas.values())
		{
			String regionName = box.getName();
			BlockPos size = box.getSize();
			final int sizeX = Math.abs(size.getX());
			final int sizeY = Math.abs(size.getY());
			final int sizeZ = Math.abs(size.getZ());
			this.blockContainers.put(regionName, v7Schematic.blockContainers.get(regionName));

			this.tileEntities.put(regionName, this.downgradeTileEntities_to_1_20_4(v7Schematic.tileEntities.get(regionName), MINECRAFT_DATA_VERSION));
			ListData list = this.writeEntitiesToData(v7Schematic.entities.get(regionName));
			list = this.downgradeEntities_to_1_20_4(list, MINECRAFT_DATA_VERSION);
			this.entities.put(regionName, this.readEntitiesFromData(list));

			this.pendingBlockTicks.put(regionName, v7Schematic.pendingBlockTicks.get(regionName));
			this.pendingFluidTicks.put(regionName, v7Schematic.pendingFluidTicks.get(regionName));
			this.subRegionPositions.put(regionName, v7Schematic.subRegionPositions.get(regionName));
			this.subRegionSizes.put(regionName, v7Schematic.subRegionSizes.get(regionName));
		}

		return false;
	}

	public void takeEntityDataFromSchematicaSchematic(SchematicaSchematic schematic, String subRegionName)
	{
		this.tileEntities.put(subRegionName, schematic.getTiles());
		this.entities.put(subRegionName, schematic.getEntities());
	}

	


	public boolean placeToWorld(Level world, SchematicPlacement schematicPlacement, boolean notifyNeighbors)
	{
		return this.placeToWorld(world, schematicPlacement, notifyNeighbors, false);
	}

	


	public boolean placeToWorld(Level world, SchematicPlacement schematicPlacement, boolean notifyNeighbors, boolean ignoreEntities)
	{
		WorldUtils.setShouldPreventBlockUpdates(world, true);

		ImmutableMap<String, SubRegionPlacement> relativePlacements = schematicPlacement.getEnabledRelativeSubRegionPlacements();
		BlockPos origin = schematicPlacement.getOrigin();

		for (String regionName : relativePlacements.keySet())
		{
			SubRegionPlacement placement = relativePlacements.get(regionName);

			if (placement == null)
			{
				continue;
			}

			if (placement.isEnabled())
			{
				BlockPos regionPos = placement.getPos();
				BlockPos regionSize = this.subRegionSizes.get(regionName);
				FunmaticaBlockStateContainer container = this.blockContainers.get(regionName);
				Map<BlockPos, CompoundData> tileMap = this.tileEntities.get(regionName);
				List<EntityInfo> entityList = this.entities.get(regionName);
				Map<BlockPos, ScheduledTick<Block>> scheduledBlockTicks = this.pendingBlockTicks.get(regionName);
				Map<BlockPos, ScheduledTick<Fluid>> scheduledFluidTicks = this.pendingFluidTicks.get(regionName);

				if (regionPos != null && regionSize != null && container != null && tileMap != null)
				{
					this.placeBlocksToWorld(world, origin, regionPos, regionSize, schematicPlacement, placement, container, tileMap, scheduledBlockTicks, scheduledFluidTicks, notifyNeighbors);
				}
				else
				{
					Funmatica.LOGGER.warn("Invalid/missing schematic data in schematic '{}' for sub-region '{}'", this.metadata.getName(), regionName);
				}

				if (ignoreEntities == false && schematicPlacement.ignoreEntities() == false &&
					placement.ignoreEntities() == false && entityList != null)
				{
					this.placeEntitiesToWorld(world, origin, regionPos, regionSize, schematicPlacement, placement, entityList);
				}
				else
				{
					Funmatica.LOGGER.error("[Schem] Unable to place entites to world. (Ignore entities on?)");
				}
			}
		}

		WorldUtils.setShouldPreventBlockUpdates(world, false);

		return true;
	}

	


	private boolean placeBlocksToWorld(Level world, BlockPos origin, BlockPos regionPos, BlockPos regionSize,
	                                   SchematicPlacement schematicPlacement, SubRegionPlacement placement,
	                                   FunmaticaBlockStateContainer container, Map<BlockPos, CompoundData> tileMap,
	                                   @Nullable Map<BlockPos, ScheduledTick<Block>> scheduledBlockTicks,
	                                   @Nullable Map<BlockPos, ScheduledTick<Fluid>> scheduledFluidTicks, boolean notifyNeighbors)
	{
		
		BlockPos posEndRelSub = PositionUtils.getRelativeEndPositionFromAreaSize(regionSize);
		BlockPos posEndRel = posEndRelSub.offset(regionPos);
		BlockPos posMinRel = PositionUtils.getMinCorner(regionPos, posEndRel);

		BlockPos regionPosTransformed = PositionUtils.getTransformedBlockPos(regionPos, schematicPlacement.getMirror(), schematicPlacement.getRotation());
		
		BlockPos regionPosAbs = regionPosTransformed.offset(origin);

        






		final int sizeX = Math.abs(regionSize.getX());
		final int sizeY = Math.abs(regionSize.getY());
		final int sizeZ = Math.abs(regionSize.getZ());
		final BlockState barrier = Blocks.BARRIER.defaultBlockState();
		final boolean ignoreInventories = Configs.Generic.PASTE_IGNORE_INVENTORY.getBooleanValue();
		BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos();
		ReplaceBehavior replace = (ReplaceBehavior) Configs.Generic.PASTE_REPLACE_BEHAVIOR.getOptionListValue();

		final Rotation rotationCombined = schematicPlacement.getRotation().getRotated(placement.getRotation());
		final Mirror mirrorMain = schematicPlacement.getMirror();
		Mirror mirrorSub = placement.getMirror();

		if (mirrorSub != Mirror.NONE &&
			(schematicPlacement.getRotation() == Rotation.CLOCKWISE_90 ||
			 schematicPlacement.getRotation() == Rotation.COUNTERCLOCKWISE_90))
		{
			mirrorSub = mirrorSub == Mirror.FRONT_BACK ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK;
		}

		int bottomY = world.getMinY();
		int topY = world.getMaxY() + 1;
		int tmp = posMinRel.getY() - regionPos.getY() + regionPosTransformed.getY() + origin.getY();
		int startY = 0;
		int endY = sizeY;

		if (tmp < bottomY)
		{
			startY += (bottomY - tmp);
		}

		tmp = posMinRel.getY() - regionPos.getY() + regionPosTransformed.getY() + origin.getY() + (endY - 1);

		if (tmp > topY)
		{
			endY -= (tmp - topY);
		}

		for (int y = startY; y < endY; ++y)
		{
			for (int z = 0; z < sizeZ; ++z)
			{
				for (int x = 0; x < sizeX; ++x)
				{
					BlockState state = container.get(x, y, z);

					if (state.getBlock() == Blocks.STRUCTURE_VOID)
					{
						continue;
					}

					posMutable.set(x, y, z);
					CompoundData teNBT = tileMap.get(posMutable);

					posMutable.set(posMinRel.getX() + x - regionPos.getX(),
					               posMinRel.getY() + y - regionPos.getY(),
					               posMinRel.getZ() + z - regionPos.getZ());

					BlockPos pos = PositionUtils.getTransformedPlacementPosition(posMutable, schematicPlacement, placement);
					pos = pos.offset(regionPosTransformed).offset(origin);

					BlockState stateOld = world.getBlockState(pos);

					if ((replace == ReplaceBehavior.NONE && stateOld.isAir() == false) ||
						(replace == ReplaceBehavior.WITH_NON_AIR && state.isAir()))
					{
						continue;
					}

					if (mirrorMain != Mirror.NONE)
					{
						state = state.mirror(mirrorMain);
					}
					if (mirrorSub != Mirror.NONE)
					{
						state = state.mirror(mirrorSub);
					}
					if (rotationCombined != Rotation.NONE)
					{
						state = state.rotate(rotationCombined);
					}

					if (stateOld == state && state.hasBlockEntity() == false)
					{
						continue;
					}

					BlockEntity teOld = world.getBlockEntity(pos);

					if (teOld != null)
					{
						if (teOld instanceof Container)
						{
							((Container) teOld).clearContent();
						}

						world.setBlock(pos, barrier, 0x14);
					}

					if (world.setBlock(pos, state, 0x12) && teNBT != null)
					{
						BlockEntity te = world.getBlockEntity(pos);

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
								Funmatica.LOGGER.warn("Failed to load TileEntity data for {} @ {}", state, pos);
							}
						}
					}
				}
			}
		}

        















































		return true;
	}

	


	private void placeEntitiesToWorld(Level world, BlockPos origin, BlockPos regionPos, BlockPos regionSize, SchematicPlacement schematicPlacement, SubRegionPlacement placement, List<EntityInfo> entityList)
	{
		BlockPos regionPosRelTransformed = PositionUtils.getTransformedBlockPos(regionPos, schematicPlacement.getMirror(), schematicPlacement.getRotation());
		final int offX = regionPosRelTransformed.getX() + origin.getX();
		final int offY = regionPosRelTransformed.getY() + origin.getY();
		final int offZ = regionPosRelTransformed.getZ() + origin.getZ();

		final Rotation rotationCombined = schematicPlacement.getRotation().getRotated(placement.getRotation());
		final Mirror mirrorMain = schematicPlacement.getMirror();
		Mirror mirrorSub = placement.getMirror();

		if (mirrorSub != Mirror.NONE &&
			(schematicPlacement.getRotation() == Rotation.CLOCKWISE_90 ||
			 schematicPlacement.getRotation() == Rotation.COUNTERCLOCKWISE_90))
		{
			mirrorSub = mirrorSub == Mirror.FRONT_BACK ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK;
		}

		Funmatica.LOGGER.warn("[Schem] placeEntitiesToWorld: entityList size [{}]", entityList.size());

		for (EntityInfo info : entityList)
		{
			Entity entity = EntityUtils.createEntityAndPassengersFromData(info.nbt, world);

			if (entity != null)
			{
				Vec3 pos = info.posVec;
				pos = PositionUtils.getTransformedPosition(pos, schematicPlacement.getMirror(), schematicPlacement.getRotation());
				pos = PositionUtils.getTransformedPosition(pos, placement.getMirror(), placement.getRotation());
				double x = pos.x + offX;
				double y = pos.y + offY;
				double z = pos.z + offZ;

				CompoundData tag = info.nbt().copy();

				
				if (entity instanceof BlockAttachedEntity ba)
				{
					ba.setPos(x, y, z);

					tag.putCodec(NbtKeys.ATTACHED_BLOCK_POS, BlockPos.CODEC, new BlockPos((int) x, (int) y, (int) z));
				}
				else
				{
					entity.setPos(x, y, z);
				}

				if (entity instanceof Leashable l)
				{
					BlockPos lp = tag.getCodec(NbtKeys.LEASH, BlockPos.CODEC).orElse(null);

					if (lp != null && !lp.equals(BlockPos.ZERO))
					{
						final int adjX = lp.getX() + offX;
						final int adjY = lp.getY() + offY;
						final int adjZ = lp.getZ() + offZ;
						BlockPos nlp = new BlockPos(adjX, adjY, adjZ);

						tag.putCodec(NbtKeys.LEASH, BlockPos.CODEC, nlp);
						NbtView view = NbtView.getReader(tag, world.registryAccess());
						l.readLeashData(view.getReader());
					}
				}

				if (entity instanceof Mob m)
				{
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
							m.setHomeTo(nhp, hr);
						}
					}
				}

				Funmatica.LOGGER.warn("[Schem] placeEntitiesToWorld: entity [{}]", entity.getType().getDescription().getString());

				SchematicPlacingUtils.rotateEntity(entity, x, y, z, rotationCombined, mirrorMain, mirrorSub);
				EntityUtils.spawnEntityAndPassengersInWorld(entity, world);
			}
			else
			{
				Funmatica.LOGGER.error("[Schem] placeEntitiesToWorld: entity == null!");
			}
		}
	}

	


	private void takeEntitiesFromWorld(Level world, List<Box> boxes, BlockPos origin)
	{
		for (Box box : boxes)
		{
			AABB bb = PositionUtils.createEnclosingAABB(box.getPos1(), box.getPos2());
			BlockPos regionPosAbs = box.getPos1();
			List<EntityInfo> list = new ArrayList<>();
			List<Entity> entities = world.getEntities((Entity) null, bb, EntityUtils.NOT_PLAYER);

			for (Entity entity : entities)
			{
				if (entity instanceof EnderDragonPart)
				{
					continue;
				}
				NbtView view = NbtView.getWriter(world.registryAccess());

				entity.saveWithoutId(view.getWriter());
				CompoundData tag = view.readData();
				Identifier id = EntityType.getKey(entity.getType());

				if (tag != null && id != null)
				{
					Vec3 posVec = new Vec3(entity.getX() - regionPosAbs.getX(), entity.getY() - regionPosAbs.getY(), entity.getZ() - regionPosAbs.getZ());

					tag.putString("id", id.toString());

					
					
					if (entity instanceof HangingEntity decorationEntity)
					{
						BlockPos p = decorationEntity.blockPosition();
						tag.putInt("TileX", p.getX() - regionPosAbs.getX());
						tag.putInt("TileY", p.getY() - regionPosAbs.getY());
						tag.putInt("TileZ", p.getZ() - regionPosAbs.getZ());
					}

					
					if (entity instanceof BlockAttachedEntity bae)
					{
						BlockPos p = bae.getPos();

						if (p != null)
						{
							BlockPos pAdj = new BlockPos(p.getX() - regionPosAbs.getX(), p.getY() - regionPosAbs.getY(), p.getZ() - regionPosAbs.getZ());
							tag.putCodec(NbtKeys.ATTACHED_BLOCK_POS, BlockPos.CODEC, pAdj);
						}
					}

					
					if (entity instanceof Leashable le)
					{
						Leashable.LeashData ld = le.getLeashData();

						if (ld != null && ld.leashHolder instanceof LeashFenceKnotEntity knot)
						{
							BlockPos kp = knot.getPos();
							BlockPos adjKp = new BlockPos(kp.getX() - regionPosAbs.getX(), kp.getY() - regionPosAbs.getY(), kp.getZ() - regionPosAbs.getZ());
							tag.putCodec(NbtKeys.LEASH, BlockPos.CODEC, adjKp);
						}
					}

					
					if (entity instanceof Mob m)
					{
						BlockPos hp = m.getHomePosition();

						if (hp != null && m.hasHome() && !hp.equals(BlockPos.ZERO))
						{
							BlockPos adjHp = new BlockPos(hp.getX() - regionPosAbs.getX(), hp.getY() - regionPosAbs.getY(), hp.getZ() - regionPosAbs.getZ());
							tag.putCodec(NbtKeys.HOME_POS, BlockPos.CODEC, adjHp);
						}
					}


					DataTypeUtils.putVec3dCodec(tag, posVec, NbtKeys.POS);
					list.add(new EntityInfo(posVec, tag));
				}
			}

			this.entities.put(box.getName(), list);
		}
	}

	


	public void takeEntitiesFromWorldWithinChunk(Level world, int chunkX, int chunkZ,
	                                             ImmutableMap<String, IntBoundingBox> volumes, ImmutableMap<String, Box> boxes,
	                                             Set<UUID> existingEntities, BlockPos origin)
	{
		for (Map.Entry<String, IntBoundingBox> entry : volumes.entrySet())
		{
			String regionName = entry.getKey();
			List<EntityInfo> list = this.entities.get(regionName);
			Box box = boxes.get(regionName);

			if (box == null || list == null)
			{
				continue;
			}

			AABB bb = PositionUtils.createAABBFrom(entry.getValue());
			List<Entity> entities = world.getEntities((Entity) null, bb, EntityUtils.NOT_PLAYER);
			BlockPos regionPosAbs = box.getPos1();

			for (Entity entity : entities)
			{
				if (entity instanceof EnderDragonPart)
				{
					continue;
				}
				UUID uuid = entity.getUUID();
                




				if (existingEntities.contains(uuid) == false)
				{
					CompoundData tag = new CompoundData();

					if (EntityDataManager.getInstance().hasServuxServer() || EntityDataManager.getInstance().hasBackupStatus())
					{
						CompoundData serverTags = EntityDataManager.getInstance().getFromEntityCacheData(entity.getId());

						if (serverTags != null && !serverTags.isEmpty())
						{
							tag.combine(serverTags);
						}
					}
					else
					{
						NbtView view = NbtView.getWriter(world.registryAccess());

						
						if (entity.save(view.getWriter()))
						{
							tag = view.readNbt() != null ? view.readData() : new CompoundData();
							Identifier id = EntityType.getKey(entity.getType());

							if (tag != null && id != null)
							{
								tag.putString("id", id.toString());
								tag.putInt("LastEntityID", entity.getId());
							}
						}
					}










					if (!tag.isEmpty())
					{
						Vec3 posVec = new Vec3(entity.getX() - regionPosAbs.getX(), entity.getY() - regionPosAbs.getY(), entity.getZ() - regionPosAbs.getZ());

						
						
						if (entity instanceof HangingEntity decorationEntity)
						{
							BlockPos p = decorationEntity.blockPosition();
							tag.putInt("TileX", p.getX() - regionPosAbs.getX());
							tag.putInt("TileY", p.getY() - regionPosAbs.getY());
							tag.putInt("TileZ", p.getZ() - regionPosAbs.getZ());
						}

						
						if (entity instanceof BlockAttachedEntity bae)
						{
							BlockPos p = bae.getPos();

							if (p != null)
							{
								BlockPos pAdj = new BlockPos(p.getX() - regionPosAbs.getX(), p.getY() - regionPosAbs.getY(), p.getZ() - regionPosAbs.getZ());
								tag.putCodec(NbtKeys.ATTACHED_BLOCK_POS, BlockPos.CODEC, pAdj);
							}
						}

						
						if (entity instanceof Leashable le)
						{
							Leashable.LeashData ld = le.getLeashData();

							if (ld != null && ld.leashHolder instanceof LeashFenceKnotEntity knot)
							{
								BlockPos kp = knot.getPos();
								BlockPos adjKp = new BlockPos(kp.getX() - regionPosAbs.getX(), kp.getY() - regionPosAbs.getY(), kp.getZ() - regionPosAbs.getZ());
								tag.putCodec(NbtKeys.LEASH, BlockPos.CODEC, adjKp);
							}
						}

						
						if (entity instanceof Mob m)
						{
							BlockPos hp = m.getHomePosition();

							if (hp != null && m.hasHome() && !hp.equals(BlockPos.ZERO))
							{
								BlockPos adjHp = new BlockPos(hp.getX() - regionPosAbs.getX(), hp.getY() - regionPosAbs.getY(), hp.getZ() - regionPosAbs.getZ());
								tag.putCodec(NbtKeys.HOME_POS, BlockPos.CODEC, adjHp);
							}
						}


						DataTypeUtils.putVec3dCodec(tag, posVec, NbtKeys.POS);
						list.add(new EntityInfo(posVec, tag));
						existingEntities.add(uuid);
					}
				}
			}
		}
	}

	


	@SuppressWarnings("unchecked")
	private void takeBlocksFromWorld(Level world, List<Box> boxes, SchematicSaveInfo info)
	{
		BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos(0, 0, 0);

		for (Box box : boxes)
		{
			BlockPos size = box.getSize();
			final int sizeX = Math.abs(size.getX());
			final int sizeY = Math.abs(size.getY());
			final int sizeZ = Math.abs(size.getZ());
			FunmaticaBlockStateContainer container = new FunmaticaBlockStateContainer(sizeX, sizeY, sizeZ);
			Map<BlockPos, CompoundData> tileEntityMap = new HashMap<>();
			Map<BlockPos, ScheduledTick<Block>> blockTickMap = new HashMap<>();
			Map<BlockPos, ScheduledTick<Fluid>> fluidTickMap = new HashMap<>();

			
			
			
			final BlockPos minCorner = PositionUtils.getMinCorner(box.getPos1(), box.getPos2());
			final int startX = minCorner.getX();
			final int startY = minCorner.getY();
			final int startZ = minCorner.getZ();
			final boolean visibleOnly = info.visibleOnly;
			final boolean includeSupport = info.includeSupportBlocks;

			for (int y = 0; y < sizeY; ++y)
			{
				for (int z = 0; z < sizeZ; ++z)
				{
					for (int x = 0; x < sizeX; ++x)
					{
						posMutable.set(x + startX, y + startY, z + startZ);

						if (visibleOnly &&
								isExposed(world, posMutable) == false &&
								(includeSupport == false || isSupport(world, posMutable) == false))
						{
							continue;
						}

						BlockState state = world.getBlockState(posMutable);
						container.set(x, y, z, state);

						if (state.isAir() == false)
						{
							this.totalBlocksReadFromWorld++;
						}

						if (state.hasBlockEntity())
						{
							BlockEntity te = world.getBlockEntity(posMutable);

							if (te != null)
							{
								
								BlockPos pos = new BlockPos(x, y, z);
								CompoundData tag = DataConverterNbt.fromVanillaCompound(te.saveWithFullMetadata(world.registryAccess()));

								DataTypeUtils.writeBlockPosToTag(pos, tag);
								tileEntityMap.put(pos, tag);
							}
						}
					}
				}
			}

			if (world instanceof ServerLevel serverWorld)
			{
				IntBoundingBox tickBox = IntBoundingBox.createProper(
						startX, startY, startZ,
						startX + sizeX, startY + sizeY, startZ + sizeZ);
				long currentTick = world.getGameTime();

				this.getTicksFromScheduler(((IMixinLevelTicks<Block>) serverWorld.getBlockTicks()).funmatica_getChunkTickSchedulers(),
				                           blockTickMap, tickBox, minCorner, currentTick);

				this.getTicksFromScheduler(((IMixinLevelTicks<Fluid>) serverWorld.getFluidTicks()).funmatica_getChunkTickSchedulers(),
				                           fluidTickMap, tickBox, minCorner, currentTick);
			}

			this.blockContainers.put(box.getName(), container);
			this.tileEntities.put(box.getName(), tileEntityMap);
			this.pendingBlockTicks.put(box.getName(), blockTickMap);
			this.pendingFluidTicks.put(box.getName(), fluidTickMap);
		}
	}

	private <T> void getTicksFromScheduler(Long2ObjectMap<LevelChunkTicks<T>> chunkTickSchedulers,
	                                       Map<BlockPos, ScheduledTick<T>> outputMap,
	                                       IntBoundingBox box,
	                                       BlockPos minCorner,
	                                       final long currentTick)
	{
		int minCX = SectionPos.blockToSectionCoord(box.minX());
		int minCZ = SectionPos.blockToSectionCoord(box.minZ());
		int maxCX = SectionPos.blockToSectionCoord(box.maxX());
		int maxCZ = SectionPos.blockToSectionCoord(box.maxZ());

		for (int cx = minCX; cx <= maxCX; ++cx)
		{
			for (int cz = minCZ; cz <= maxCZ; ++cz)
			{
				long cp = ChunkPos.pack(cx, cz);

				LevelChunkTicks<T> chunkTickScheduler = chunkTickSchedulers.get(cp);

				if (chunkTickScheduler != null)
				{
					chunkTickScheduler.getAll()
					                  .filter((t) -> box.contains(t.pos()))
					                  .forEach((t) -> this.addRelativeTickToMap(outputMap, t, minCorner, currentTick));
				}
			}
		}
	}

	private <T> void addRelativeTickToMap(Map<BlockPos, ScheduledTick<T>> outputMap, ScheduledTick<T> tick,
	                                      BlockPos minCorner, long currentTick)
	{
		BlockPos pos = tick.pos();
		BlockPos relativePos = new BlockPos(pos.getX() - minCorner.getX(),
		                                    pos.getY() - minCorner.getY(),
		                                    pos.getZ() - minCorner.getZ());

		ScheduledTick<T> newTick = new ScheduledTick<>(tick.type(), relativePos, tick.triggerTick() - currentTick,
		                                               tick.priority(), tick.subTickOrder());

		outputMap.put(relativePos, newTick);
	}

	public static boolean isExposed(Level world, BlockPos pos)
	{
		for (Direction dir : fi.dy.masa.malilib.util.position.PositionUtils.ALL_DIRECTIONS)
		{
			BlockPos posAdj = pos.relative(dir);
			BlockState stateAdj = world.getBlockState(posAdj);

			if (stateAdj.canOcclude() == false ||
					stateAdj.isFaceSturdy(world, posAdj, dir.getOpposite()) == false)
			{
				return true;
			}
		}

		return false;
	}

	public static boolean isGravityBlock(BlockState state)
	{
		return state.is(BlockTags.SAND) ||
				state.is(BlockTags.CONCRETE_POWDERS) ||
				state.getBlock() == Blocks.GRAVEL ||
				state.getBlock() == Blocks.DRAGON_EGG ||
				state.getBlock() == Blocks.SUSPICIOUS_SAND ||
				state.getBlock() == Blocks.SUSPICIOUS_GRAVEL;
	}

	public static boolean isGravityBlock(Level world, BlockPos pos)
	{
		return isGravityBlock(world.getBlockState(pos));
	}

	public static boolean supportsExposedBlocks(Level world, BlockPos pos)
	{
		BlockPos posUp = pos.relative(Direction.UP);
		BlockState stateUp = world.getBlockState(posUp);

		while (true)
		{
			if (needsSupportNonGravity(stateUp))
			{
				return true;
			}
			else if (isGravityBlock(stateUp))
			{
				if (isExposed(world, posUp))
				{
					return true;
				}
			}
			else
			{
				break;
			}

			posUp = posUp.relative(Direction.UP);

			if (posUp.getY() >= world.getMaxY() + 1)
			{
				break;
			}

			stateUp = world.getBlockState(posUp);
		}

		return false;
	}

	public static boolean needsSupportNonGravity(BlockState state)
	{
		Block block = state.getBlock();

		return block == Blocks.REPEATER ||
				block == Blocks.COMPARATOR ||
				block == Blocks.SNOW ||
				block instanceof CarpetBlock; 
	}

	public static boolean isSupport(Level world, BlockPos pos)
	{
		
		
		
		
		
		BlockPos posUp = pos.relative(Direction.UP);
		BlockState stateUp = world.getBlockState(posUp);

		if (needsSupportNonGravity(stateUp))
		{
			return true;
		}

		return isGravityBlock(stateUp) &&
				(isExposed(world, posUp) || supportsExposedBlocks(world, posUp));
	}

	


	@SuppressWarnings("unchecked")
	public void takeBlocksFromWorldWithinChunk(Level world, ImmutableMap<String, IntBoundingBox> volumes,
	                                           ImmutableMap<String, Box> boxes, SchematicSaveInfo info)
	{
		BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos(0, 0, 0);

		for (Map.Entry<String, IntBoundingBox> volumeEntry : volumes.entrySet())
		{
			String regionName = volumeEntry.getKey();
			IntBoundingBox bb = volumeEntry.getValue();
			Box box = boxes.get(regionName);

			if (box == null)
			{
				Funmatica.LOGGER.error("null Box for sub-region '{}' while trying to save chunk-wise schematic", regionName);
				continue;
			}

			FunmaticaBlockStateContainer container = this.blockContainers.get(regionName);
			Map<BlockPos, CompoundData> tileEntityMap = this.tileEntities.get(regionName);
			Map<BlockPos, ScheduledTick<Block>> blockTickMap = this.pendingBlockTicks.get(regionName);
			Map<BlockPos, ScheduledTick<Fluid>> fluidTickMap = this.pendingFluidTicks.get(regionName);

			if (container == null || tileEntityMap == null || blockTickMap == null || fluidTickMap == null)
			{
				Funmatica.LOGGER.error("null map(s) for sub-region '{}' while trying to save chunk-wise schematic", regionName);
				continue;
			}

			
			
			
			final BlockPos minCorner = PositionUtils.getMinCorner(box.getPos1(), box.getPos2());
			final int offsetX = minCorner.getX();
			final int offsetY = minCorner.getY();
			final int offsetZ = minCorner.getZ();
			
			final int startX = bb.minX() - minCorner.getX();
			final int startY = bb.minY() - minCorner.getY();
			final int startZ = bb.minZ() - minCorner.getZ();
			final int endX = startX + (bb.maxX() - bb.minX());
			final int endY = startY + (bb.maxY() - bb.minY());
			final int endZ = startZ + (bb.maxZ() - bb.minZ());
			final boolean visibleOnly = info.visibleOnly;
			final boolean includeSupport = info.includeSupportBlocks;

			for (int y = startY; y <= endY; ++y)
			{
				for (int z = startZ; z <= endZ; ++z)
				{
					for (int x = startX; x <= endX; ++x)
					{
						posMutable.set(x + offsetX, y + offsetY, z + offsetZ);

						if (visibleOnly &&
								isExposed(world, posMutable) == false &&
								(includeSupport == false || isSupport(world, posMutable) == false))
						{
							continue;
						}

						BlockState state = world.getBlockState(posMutable);
						container.set(x, y, z, state);

						if (state.isAir() == false)
						{
							this.totalBlocksReadFromWorld++;
						}

						if (state.hasBlockEntity())
						{
							BlockEntity te = world.getBlockEntity(posMutable);

							if (EntityDataManager.getInstance().hasServuxServer())
							{
								CompoundData tag = EntityDataManager.getInstance().getFromBlockEntityCacheData(posMutable.immutable());

								if (tag != null && !tag.isEmpty())
								{
									BlockPos pos = new BlockPos(x, y, z);

									DataTypeUtils.writeBlockPosToTag(pos, tag);
									tileEntityMap.put(pos, tag);
								}
								else if (te != null)
								{
									BlockPos pos = new BlockPos(x, y, z);
									tag = DataConverterNbt.fromVanillaCompound(te.saveWithFullMetadata(world.registryAccess()));

									DataTypeUtils.writeBlockPosToTag(pos, tag);
									tileEntityMap.put(pos, tag);
								}
							}
							else if (te != null)
							{
								BlockPos pos = new BlockPos(x, y, z);
								CompoundData tag = DataConverterNbt.fromVanillaCompound(te.saveWithFullMetadata(world.registryAccess()));

								DataTypeUtils.writeBlockPosToTag(pos, tag);
								tileEntityMap.put(pos, tag);
							}

						}
					}
				}
			}

			if (world instanceof ServerLevel serverWorld)
			{
				IntBoundingBox tickBox = IntBoundingBox.createProper(
						offsetX + startX, offsetY + startY, offsetZ + startZ,
						offsetX + endX + 1, offsetY + endY + 1, offsetZ + endZ + 1);

				long currentTick = world.getGameTime();

				this.getTicksFromScheduler(((IMixinLevelTicks<Block>) serverWorld.getBlockTicks()).funmatica_getChunkTickSchedulers(),
				                           blockTickMap, tickBox, minCorner, currentTick);

				this.getTicksFromScheduler(((IMixinLevelTicks<Fluid>) serverWorld.getFluidTicks()).funmatica_getChunkTickSchedulers(),
				                           fluidTickMap, tickBox, minCorner, currentTick);
			}
		}
	}

	private void setSubRegionPositions(List<Box> boxes, BlockPos areaOrigin)
	{
		for (Box box : boxes)
		{
			this.subRegionPositions.put(box.getName(), box.getPos1().subtract(areaOrigin));
		}
	}

	private void setSubRegionSizes(List<Box> boxes)
	{
		for (Box box : boxes)
		{
			this.subRegionSizes.put(box.getName(), box.getSize());
		}
	}

	@Nullable
	public FunmaticaBlockStateContainer getSubRegionContainer(String regionName)
	{
		return this.blockContainers.get(regionName);
	}

	@Nullable
	public Map<BlockPos, CompoundData> getBlockEntityMapForRegion(String regionName)
	{
		return this.tileEntities.get(regionName);
	}

	@Nullable
	public List<EntityInfo> getEntityListForRegion(String regionName)
	{
		return this.entities.get(regionName);
	}

	@Nullable
	public Map<BlockPos, ScheduledTick<Block>> getScheduledBlockTicksForRegion(String regionName)
	{
		return this.pendingBlockTicks.get(regionName);
	}

	@Nullable
	public Map<BlockPos, ScheduledTick<Fluid>> getScheduledFluidTicksForRegion(String regionName)
	{
		return this.pendingFluidTicks.get(regionName);
	}

	public CompoundData writeToData()
	{
		CompoundData nbt = new CompoundData();

		nbt.putInt("MinecraftDataVersion", MINECRAFT_DATA_VERSION);
		nbt.putInt("Version", SCHEMATIC_VERSION);
		nbt.putInt("SubVersion", SCHEMATIC_VERSION_SUB);
		nbt.put("Metadata", this.metadata.writeData());
		nbt.put("Regions", this.writeSubRegionsToData());

		return nbt;
	}

	public CompoundData writeToData_v6()
	{
		CompoundData nbt = new CompoundData();

		nbt.putInt("MinecraftDataVersion", MINECRAFT_DATA_VERSION_1_20_4);
		nbt.putInt("Version", 6);
		nbt.putInt("SubVersion", SCHEMATIC_VERSION_SUB);
		nbt.put("Metadata", this.metadata.writeData());
		nbt.put("Regions", this.writeSubRegionsToData());

		return nbt;
	}

	private CompoundData writeSubRegionsToData()
	{
		CompoundData wrapper = new CompoundData();

		if (this.blockContainers.isEmpty() == false)
		{
			for (String regionName : this.blockContainers.keySet())
			{
				FunmaticaBlockStateContainer blockContainer = this.blockContainers.get(regionName);
				Map<BlockPos, CompoundData> tileMap = this.tileEntities.get(regionName);
				List<EntityInfo> entityList = this.entities.get(regionName);
				Map<BlockPos, ScheduledTick<Block>> pendingBlockTicks = this.pendingBlockTicks.get(regionName);
				Map<BlockPos, ScheduledTick<Fluid>> pendingFluidTicks = this.pendingFluidTicks.get(regionName);

				CompoundData tag = new CompoundData();

				tag.put("BlockStatePalette", blockContainer.getPalette().writeToData());
				tag.put("BlockStates", new LongArrayData(blockContainer.getBackingLongArray()));
				tag.put("TileEntities", this.writeTileEntitiesToData(tileMap));

				if (pendingBlockTicks != null)
				{
					tag.put("PendingBlockTicks", this.writePendingTicksToData(pendingBlockTicks, BuiltInRegistries.BLOCK, "Block"));
				}

				if (pendingFluidTicks != null)
				{
					tag.put("PendingFluidTicks", this.writePendingTicksToData(pendingFluidTicks, BuiltInRegistries.FLUID, "Fluid"));
				}

				
				if (entityList != null)
				{
					tag.put("Entities", this.writeEntitiesToData(entityList));
				}

				BlockPos pos = this.subRegionPositions.get(regionName);

				tag.put("Position", DataTypeUtils.createBlockPosTag(pos));

				pos = this.subRegionSizes.get(regionName);

				tag.put("Size", DataTypeUtils.createBlockPosTag(pos));

				wrapper.put(regionName, tag);
			}
		}

		return wrapper;
	}

	private ListData writeEntitiesToData(List<EntityInfo> entityList)
	{
		ListData tagList = new ListData();

		if (entityList.isEmpty() == false)
		{
			for (EntityInfo info : entityList)
			{
				tagList.add(info.nbt);
			}
		}

		return tagList;
	}

	private <T> ListData writePendingTicksToData(Map<BlockPos, ScheduledTick<T>> tickMap, Registry<T> registry, String tagName)
	{
		ListData tagList = new ListData();

		if (tickMap.isEmpty() == false)
		{
			for (ScheduledTick<T> entry : tickMap.values())
			{
				T target = entry.type();
				Identifier id = registry.getKey(target);

				if (id != null)
				{
					CompoundData tag = new CompoundData();

					tag.putString(tagName, id.toString());
					tag.putInt("Priority", entry.priority().getValue());
					tag.putLong("SubTick", entry.subTickOrder());
					tag.putInt("Time", (int) entry.triggerTick());
					tag.putInt("x", entry.pos().getX());
					tag.putInt("y", entry.pos().getY());
					tag.putInt("z", entry.pos().getZ());

					tagList.add(tag);
				}
			}
		}

		return tagList;
	}

	private ListData writeTileEntitiesToData(Map<BlockPos, CompoundData> tileMap)
	{
		ListData tagList = new ListData();

		if (tileMap.isEmpty() == false)
		{
			for (CompoundData entry : tileMap.values())
			{
				tagList.add(entry);
			}
		}

		return tagList;
	}

	@Deprecated(forRemoval = true)
	@ApiStatus.Experimental
	public void sendTransmitFile(CompoundData nbtIn, final long sessionKey, boolean printMessage)
	{
		if (EntityDataManager.getInstance().hasServuxServer() == false)
		{
			if (printMessage)
			{
				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.message.error.schematic_transmit_not_available");
			}

			Funmatica.LOGGER.error("sendTransmitFile: Cannot transmit a Litematic without having Servux present.");
			return;
		}

		if (printMessage)
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.INFO, "funmatica.message.schematic_transmit_start");
		}

		Path file = this.getFile();
		CompoundData output = new CompoundData();
		final int bufferSize = SchematicBuffer.BUFFER_SIZE;
		long totalBytes;
		int totalSlices;

		try
		{
			totalBytes = Files.size(file);
			totalSlices = (int) ((totalBytes + bufferSize - 1) / bufferSize);
		}
		catch (IOException e)
		{
			Funmatica.LOGGER.error("sendTransmitFile: Unable to read file size; {}", e.getLocalizedMessage());
			return;
		}

		output.putString("Task", "Litematic-TransmitStart");
		output.putCodec("FileType", FileType.CODEC, this.schematicType);
		output.putLong("SliceKey", sessionKey);
		output.putInt("TotalSlices", totalSlices);
		output.putLong("TotalSize", totalBytes);

		if (!nbtIn.isEmpty())
		{
			output.put("PlacementData", nbtIn);
		}

		ServuxFunmaticaHandler.getInstance().encodeClientData(ServuxFunmaticaPacket.ResponseC2SStart(output));

		
		output.putLong("SliceKey", sessionKey);
		byte[] buffer = new byte[bufferSize];
		int currentSlice = 0;

		try (InputStream is = Files.newInputStream(file))
		{
			int bytesRead = 0;
			output.putString("Task", "Litematic-TransmitData");

			while ((bytesRead = is.read(buffer, 0, bufferSize)) != -1)
			{
				output.remove("Slice");
				output.remove("Size");
				output.remove("Data");
				output.putInt("Slice", totalSlices);
				output.putInt("Size", bytesRead);

				byte[] correctedData = new byte[bytesRead];
				System.arraycopy(buffer, 0, correctedData, 0, bytesRead);
				output.putByteArray("Data", correctedData);
				ServuxFunmaticaHandler.getInstance().encodeClientData(ServuxFunmaticaPacket.ResponseC2SStart(output));
				currentSlice++;
			}
		}
		catch (Exception err)
		{
			if (printMessage)
			{
				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.message.error.schematic_transmit_fail");
			}

			output = new CompoundData();
			output.putLong("SliceKey", sessionKey);
			output.putString("Task", "Litematic-TransmitCancel");
			ServuxFunmaticaHandler.getInstance().encodeClientData(ServuxFunmaticaPacket.ResponseC2SStart(output));
			Funmatica.LOGGER.error("sendTransmitFile: Exception reading file; {}", err.getLocalizedMessage());
			return;
		}

		
		output.remove("Slice");
		output.remove("Size");
		output.remove("Data");

		output.putString("Task", "Litematic-TransmitEnd");
		ServuxFunmaticaHandler.getInstance().encodeClientData(ServuxFunmaticaPacket.ResponseC2SStart(output));
		Funmatica.debugLog("sendTransmitFile: Transmitted file '{}', [tS: {}, tB: {}]", file.toAbsolutePath().toString(), totalSlices, totalBytes);

		if (printMessage)
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.INFO, "funmatica.message.schematic_transmit_complete", totalBytes);
		}
	}

	@Deprecated(forRemoval = true)
	@ApiStatus.Experimental
	public static @Nullable Pair<FunmaticaSchematic, CompoundData> receiveFileTransmit(CompoundData nbt)
	{
		SchematicBufferManager manager = DataManager.getSchematicBufferManager();
		String task = nbt.getStringOrDefault("Task", "");
		final long key = nbt.getLongOrDefault("SliceKey", -1L);

		if (task.isEmpty() || key == -1L)
		{
			Funmatica.LOGGER.error("receiveFileTransmit: Invalid sessionKey or Task received.");
			return null;
		}

		switch (task)
		{
			case "Litematic-TransmitStart" ->
			{
				FileType type = nbt.getCodec("FileType", FileType.CODEC).orElse(FileType.FUNMATICA_SCHEMATIC);
				final int totalSlices = nbt.getIntOrDefault("TotalSlices", 1);
				final long totalSize = nbt.getLongOrDefault("TotalSize", -1L);

				manager.createBuffer(totalSlices, totalSize, type, key, nbt.getCompound("PlacementData"));
			}
			case "Litematic-TransmitData" ->
			{
				final int slice = nbt.getIntOrDefault("Slice", -1);
				final int size = nbt.getIntOrDefault("Size", -1);
				final byte[] data = nbt.getByteArrayOrDefault("Data", new byte[0]);

				if (slice < 0 || size < 0 || data.length == 0)
				{
					Funmatica.LOGGER.error("receiveFileTransmit: Invalid Slice Data received for session key [{}]", key);
					return null;
				}

				manager.receiveSlice(key, slice, data, size);
			}
			case "Litematic-TransmitCancel" ->
			{
				Funmatica.LOGGER.warn("receiveFileTransmit: Cancel received for session key [{}]", key);
				manager.cancelBuffer(key);
			}
			case "Litematic-TransmitEnd" ->
			{
				final int totalSlices = nbt.getIntOrDefault("TotalSlices", -1);
				final long totalSize = nbt.getLongOrDefault("TotalSize", -1L);
				Path dir = DataManager.getSchematicTransmitDirectory();
				CompoundData optional = manager.getOptionalData(key);
				FunmaticaSchematic schematic = manager.finishBuffer(key, dir);

				if (schematic == null)
				{
					Funmatica.LOGGER.warn("receiveFileTransmit: Failed to create Schematic for finishing session key [{}]", key);
					return null;
				}

				
				Funmatica.LOGGER.warn("receiveFileTransmit: Received file '{}', [tS: {}, tB: {}]", schematic.getFile().getFileName().toString(), totalSlices, totalSize);
				return Pair.of(schematic, optional);
			}
			default ->
			{
				Funmatica.LOGGER.error("receiveFileTransmit: Invalid sessionKey or Task received.");
			}
		}

		return null;
	}

	private boolean readFromData(CompoundData nbt)
	{
		this.blockContainers.clear();
		this.tileEntities.clear();
		this.entities.clear();
		this.pendingBlockTicks.clear();
		this.subRegionPositions.clear();
		this.subRegionSizes.clear();
		

		if (nbt.contains("Version", Constants.NBT.TAG_INT))
		{
			final int version = nbt.getIntOrDefault("Version", -1);
			final int minecraftDataVersion = nbt.getIntOrDefault("MinecraftDataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());

			if (version >= 1 && version <= SCHEMATIC_VERSION)
			{
				if (minecraftDataVersion - MINECRAFT_DATA_VERSION > 100)
				{
					InfoUtils.showGuiOrInGameMessage(MessageType.WARNING, "funmatica.error.schematic_load.newer_minecraft_version", minecraftDataVersion, MINECRAFT_DATA_VERSION);
				}

				this.metadata.readData(nbt.getCompound("Metadata"));
				this.metadata.setSchematicVersion(version);
				this.metadata.setMinecraftDataVersion(minecraftDataVersion);
				this.metadata.setFileType(FileType.FUNMATICA_SCHEMATIC);
				try
				{
					this.readSubRegionsFromData(nbt.getCompound("Regions"), version, minecraftDataVersion);
				}
				catch (OutOfMemoryError e)
				{
					this.blockContainers.clear();
					this.tileEntities.clear();
					this.entities.clear();
					this.pendingBlockTicks.clear();
					this.subRegionPositions.clear();
					this.subRegionSizes.clear();
					System.gc();

					InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_load.out_of_memory", e.getLocalizedMessage());
					return false;
				}

				return true;
			}
			else
			{
				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_load.unsupported_schematic_version", version);
			}
		}
		else
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_load.no_schematic_version_information");
		}

		return false;
	}

	private void readSubRegionsFromData(CompoundData tag, int version, int minecraftDataVersion)
	{
		for (String regionName : tag.getKeys())
		{
			if (tag.contains(regionName, Constants.NBT.TAG_COMPOUND))
			{
				CompoundData regionTag = tag.getCompound(regionName);


				BlockPos regionPos = DataTypeUtils.readBlockPos(regionTag.getCompound("Position"));
				BlockPos regionSize = DataTypeUtils.readBlockPos(regionTag.getCompound("Size"));
				Map<BlockPos, CompoundData> tiles = null;

				if (regionPos != null && regionSize != null)
				{
					this.subRegionPositions.put(regionName, regionPos);
					this.subRegionSizes.put(regionName, regionSize);

					if (version >= 2)
					{
						tiles = this.readTileEntitiesFromData(regionTag.getList("TileEntities"));
						tiles = this.convertTileEntities_to_1_20_5(tiles, minecraftDataVersion);
						this.tileEntities.put(regionName, tiles);

						ListData entities = regionTag.getList("Entities");
						entities = this.convertEntities_to_1_20_5(entities, minecraftDataVersion);
						this.entities.put(regionName, this.readEntitiesFromData(entities));
					}
					else if (version == 1)
					{
						tiles = this.readTileEntitiesFromData_v1(regionTag.getList("TileEntities"));
						this.tileEntities.put(regionName, tiles);
						this.entities.put(regionName, this.readEntitiesFromData_v1(regionTag.getList("Entities")));
					}

					if (version >= 3)
					{
						ListData list = regionTag.getList("PendingBlockTicks");
						this.pendingBlockTicks.put(regionName, this.readPendingTicksFromData(list, BuiltInRegistries.BLOCK, "Block", Blocks.AIR));
					}

					if (version >= 5)
					{
						ListData list = regionTag.getList("PendingFluidTicks");
						this.pendingFluidTicks.put(regionName, this.readPendingTicksFromData(list, BuiltInRegistries.FLUID, "Fluid", Fluids.EMPTY));
					}

					BaseData blockStates = regionTag.getData("BlockStates").orElse(null);

					
					if (blockStates != null && blockStates.getType() == Constants.NBT.TAG_LONG_ARRAY)
					{
						ListData palette = regionTag.getList("BlockStatePalette");
						long[] blockStateArr = ((LongArrayData) blockStates).getLongArray();

						BlockPos posEndRel = PositionUtils.getRelativeEndPositionFromAreaSize(regionSize).offset(regionPos);
						BlockPos posMin = PositionUtils.getMinCorner(regionPos, posEndRel);
						BlockPos posMax = PositionUtils.getMaxCorner(regionPos, posEndRel);
						BlockPos size = posMax.subtract(posMin).offset(1, 1, 1);

						palette = this.convertBlockStatePalette_1_12_to_1_13_2(palette, version, minecraftDataVersion);
						palette = this.convertBlockStatePalette_to_1_20_5(palette, minecraftDataVersion);

						FunmaticaBlockStateContainer container = FunmaticaBlockStateContainer.createFrom(palette, blockStateArr, size);

						if (minecraftDataVersion < MINECRAFT_DATA_VERSION)
						{
							this.postProcessContainerIfNeeded(palette, container, tiles);
						}

						this.blockContainers.put(regionName, container);
					}
				}
			}
		}
	}

	public static boolean isSizeValid(@Nullable Vec3i size)
	{
		return size != null && size.getX() > 0 && size.getY() > 0 && size.getZ() > 0;
	}

	protected boolean readPaletteFromFunmaticaFormatTag(ListData tagList, IFunmaticaBlockStatePalette palette)
	{
		final int size = tagList.size();
		List<BlockState> list = new ArrayList<>(size);


		for (int id = 0; id < size; ++id)
		{
			CompoundData tag = tagList.getCompoundAt(id);

			BlockState state = DataTypeUtils.readBlockStateFromTag(tag, SchematicWorldHandler.INSTANCE.getRegistryManager());
			list.add(state);
		}

		return palette.setMapping(list);
	}

	public static boolean isValidSpongeSchematic(CompoundData tag)
	{
		
		if (tag.contains("Width", Constants.NBT.TAG_SHORT) &&
			tag.contains("Height", Constants.NBT.TAG_SHORT) &&
			tag.contains("Length", Constants.NBT.TAG_SHORT) &&
			tag.contains("Version", Constants.NBT.TAG_INT) &&
			tag.contains("Palette", Constants.NBT.TAG_COMPOUND) &&
			tag.contains("BlockData", Constants.NBT.TAG_BYTE_ARRAY))
		{
			return isSizeValid(readSizeFromDataSponge(tag));
		}

		return false;
	}

	public static boolean isValidSpongeSchematicv3(CompoundData tag)
	{
		
		if (tag.contains("Schematic", Constants.NBT.TAG_COMPOUND))
		{
			CompoundData nbtV3 = tag.getCompound("Schematic");

			if (nbtV3.contains("Width", Constants.NBT.TAG_SHORT) &&
				nbtV3.contains("Height", Constants.NBT.TAG_SHORT) &&
				nbtV3.contains("Length", Constants.NBT.TAG_SHORT) &&
				nbtV3.contains("Version", Constants.NBT.TAG_INT) &&
				nbtV3.getIntOrDefault("Version", -1) >= 3 &&
				nbtV3.contains("Blocks", Constants.NBT.TAG_COMPOUND) &&
				nbtV3.contains("DataVersion", Constants.NBT.TAG_INT))
			{
				return isSizeValid(readSizeFromDataSponge(nbtV3));
			}
		}

		return false;
	}

	public static Vec3i readSizeFromDataSponge(CompoundData tag)
	{
		return new Vec3i(tag.getIntOrDefault("Width", 0), tag.getIntOrDefault("Height", 0), tag.getIntOrDefault("Length", 0));
	}

	protected boolean readSpongePaletteFromData(CompoundData tag, IFunmaticaBlockStatePalette palette, int minecraftDataVersion)
	{
		final int size = tag.getKeys().size();
		List<BlockState> list = new ArrayList<>(size);
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int i = 0; i < size; ++i)
		{
			list.add(air);
		}

		for (String key : tag.getKeys())
		{
			int id = tag.getIntOrDefault(key, 0);
			
			Optional<BlockState> stateOptional = BlockUtils.getBlockStateFromString(key, minecraftDataVersion);
			BlockState state;

			if (stateOptional.isPresent())
			{
				state = stateOptional.get();
			}
			else
			{
				InfoUtils.showGuiOrInGameMessage(MessageType.WARNING, "Unknown block in the Sponge schematic palette: '" + key + "'");
				state = FunmaticaBlockStateContainer.AIR_BLOCK_STATE;
			}

			if (id < 0 || id >= size)
			{
				String msg = "Invalid ID in the Sponge schematic palette: '" + id + "'";
				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, msg);
				Funmatica.LOGGER.error(msg);
				return false;
			}

			list.set(id, state);
		}

		return palette.setMapping(list);
	}

	protected boolean readSpongeBlocksFromDataMetadataOnly(CompoundData tag, String schematicName, Vec3i size, int minecraftDataVersion, int spongeVersion)
	{
		CompoundData blocksTag = new CompoundData();
		byte[] blockData;

		if (spongeVersion >= 3 && tag.contains("Blocks", Constants.NBT.TAG_COMPOUND))
		{
			blocksTag = tag.getCompound("Blocks");

			if (blocksTag.contains("Palette", Constants.NBT.TAG_COMPOUND) &&
				blocksTag.contains("Data", Constants.NBT.TAG_BYTE_ARRAY))
			{
				blockData = blocksTag.getByteArrayOrDefault("Data", new byte[0]);
				this.totalBlocksReadFromWorld = blockData.length;
			}
			else
			{
				return false;
			}
		}
		else
		{
			if (tag.contains("Palette", Constants.NBT.TAG_COMPOUND) &&
				tag.contains("BlockData", Constants.NBT.TAG_BYTE_ARRAY))
			{
				blockData = tag.getByteArrayOrDefault("BlockData", new byte[0]);
				this.totalBlocksReadFromWorld = blockData.length;
			}
			else
			{
				return false;
			}
		}

		return true;
	}

	protected boolean readSpongeBlocksFromData(CompoundData tag, String schematicName, Vec3i size, int minecraftDataVersion, int spongeVersion)
	{
		CompoundData blocksTag = new CompoundData();
		CompoundData paletteTag;
		byte[] blockData;
		int paletteSize;

		if (spongeVersion >= 3 && tag.contains("Blocks", Constants.NBT.TAG_COMPOUND))
		{
			blocksTag = tag.getCompound("Blocks");

			if (blocksTag.contains("Palette", Constants.NBT.TAG_COMPOUND) &&
				blocksTag.contains("Data", Constants.NBT.TAG_BYTE_ARRAY))
			{
				paletteTag = blocksTag.getCompound("Palette");
				blockData = blocksTag.getByteArrayOrDefault("Data", new byte[0]);
				paletteSize = paletteTag.getKeys().size();
			}
			else
			{
				return false;
			}
		}
		else
		{
			if (tag.contains("Palette", Constants.NBT.TAG_COMPOUND) &&
				tag.contains("BlockData", Constants.NBT.TAG_BYTE_ARRAY))
			{
				paletteTag = tag.getCompound("Palette");
				blockData = tag.getByteArrayOrDefault("BlockData", new byte[0]);
				paletteSize = paletteTag.getKeys().size();
			}
			else
			{
				return false;
			}
		}

		FunmaticaBlockStateContainer container = FunmaticaBlockStateContainer.createContainer(paletteSize, blockData, size);

		if (container == null)
		{
			String msg = "Failed to read blocks from Sponge schematic";
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, msg);
			Funmatica.LOGGER.error(msg);
			return false;
		}

		this.blockContainers.put(schematicName, container);

		if (this.readSpongePaletteFromData(paletteTag, container.getPalette(), minecraftDataVersion) == false)
		{
			return false;
		}

		if (spongeVersion >= 3)
		{
			if (blocksTag.isEmpty() == false)
			{
				
				Map<BlockPos, CompoundData> tileEntities = this.readSpongeBlockEntitiesFromData(blocksTag, spongeVersion);
				tileEntities = this.convertTileEntities_to_1_20_5(tileEntities, minecraftDataVersion);
				this.tileEntities.put(schematicName, tileEntities);
			}
			else
			{
				return false;
			}
		}

		return true;
	}

	protected Map<BlockPos, CompoundData> readSpongeBlockEntitiesFromData(CompoundData tag, int spongeVersion)
	{
		Map<BlockPos, CompoundData> blockEntities = new HashMap<>();
		String tagName = spongeVersion == 1 ? "TileEntities" : "BlockEntities";

		if (tag.containsList(tagName, Constants.NBT.TAG_COMPOUND) == false)
		{
			return blockEntities;
		}

		ListData tagList = tag.getList(tagName);
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData beTag = tagList.getCompoundAt(i);

			BlockPos pos = DataTypeUtils.readBlockPosFromArrayTag(beTag, "Pos");

			if (pos != null && beTag.isEmpty() == false)
			{
				beTag.putString("id", beTag.getStringOrDefault("Id", ""));

				
				beTag.remove("Id");
				beTag.remove("Pos");

				if (spongeVersion == 1)
				{
					beTag.remove("ContentVersion");
				}

				if (spongeVersion >= 3)
				{
					CompoundData beData = beTag.getCompound("Data");
					blockEntities.put(pos, beData);
				}
				else
				{
					blockEntities.put(pos, beTag);
				}
			}
		}

		return blockEntities;
	}

	protected List<EntityInfo> readSpongeEntitiesFromData(CompoundData tag, Vec3i offset, int spongeVersion)
	{
		List<EntityInfo> entities = new ArrayList<>();
		ListData tagList = tag.getList("Entities");
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData entityEntry = tagList.getCompoundAt(i);

			Vec3 pos = DataTypeUtils.getVec3dCodec(entityEntry, "Pos");

			if (pos != null && entityEntry.isEmpty() == false)
			{
				entityEntry.putString("id", entityEntry.getStringOrDefault("Id", ""));

				
				entityEntry.remove("Id");

				if (spongeVersion >= 3)
				{
					CompoundData entityData = entityEntry.getCompound("Data");

					if (entityData.contains("id", Constants.NBT.TAG_STRING) == false)
					{
						entityData.putString("id", entityEntry.getStringOrDefault("id", ""));
					}
					entities.add(new EntityInfo(pos, entityData));

				}
				else
				{
					pos = new Vec3(pos.x - offset.getX(), pos.y - offset.getY(), pos.z - offset.getZ());
					entities.add(new EntityInfo(pos, entityEntry));

				}
			}
		}

		return entities;
	}

	public boolean readFromSpongeSchematicMetadataOnly(String name, CompoundData tag)
	{
		if (isValidSpongeSchematicv3(tag))
		{
			
			CompoundData spongeTag = tag.getCompound("Schematic");
			tag.remove("Schematic");
			tag.combine(spongeTag);
		}
		else if (isValidSpongeSchematic(tag) == false)
		{
			return false;
		}

		final int spongeVersion = tag.getIntOrDefault("Version", -1);
		final int minecraftDataVersion = tag.getIntOrDefault("DataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());
		Vec3i size = readSizeFromDataSponge(tag);

		if (this.readSpongeBlocksFromData(tag, name, size, minecraftDataVersion, spongeVersion) == false)
		{
			return false;
		}

		if (tag.contains("Metadata", Constants.NBT.TAG_COMPOUND))
		{
			CompoundData metadata = tag.getCompound("Metadata");

			this.metadata.setName(metadata.getStringOrDefault("Name", name));
			this.metadata.setAuthor(metadata.getStringOrDefault("Author", "?"));
			this.metadata.setTimeCreated(metadata.getLongOrDefault("Date", System.currentTimeMillis()));
		}
		else
		{
			this.metadata.setAuthor("unknown");
			this.metadata.setName(name);
			this.metadata.setTimeCreated(System.currentTimeMillis());
		}
		if (tag.contains("author", Constants.NBT.TAG_STRING))
		{
			this.metadata.setAuthor(tag.getStringOrDefault("author", "?"));
		}

		this.metadata.setRegionCount(1);
		this.metadata.setTotalVolume(size.getX() * size.getY() * size.getZ());
		this.metadata.setEnclosingSize(size);
		this.metadata.setTimeModified(this.metadata.getTimeCreated());
		this.metadata.setTotalBlocks(this.totalBlocksReadFromWorld);
		this.metadata.setSchematicVersion(spongeVersion);
		this.metadata.setMinecraftDataVersion(minecraftDataVersion);
		this.metadata.setFileType(FileType.SPONGE_SCHEMATIC);

		return true;
	}

	public boolean readFromSpongeSchematic(String name, CompoundData tag)
	{
		if (isValidSpongeSchematicv3(tag))
		{
			
			CompoundData spongeTag = tag.getCompound("Schematic");
			tag.remove("Schematic");
			tag.combine(spongeTag);
		}
		else if (isValidSpongeSchematic(tag) == false)
		{
			return false;
		}

		final int spongeVersion = tag.getIntOrDefault("Version", -1);
		final int minecraftDataVersion = tag.getIntOrDefault("DataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());
		Vec3i size = readSizeFromDataSponge(tag);

		
		
		if (this.readSpongeBlocksFromData(tag, name, size, minecraftDataVersion, spongeVersion) == false)
		{
			return false;
		}


		Vec3i offset = DataTypeUtils.readVec3iFromIntArray(tag, "Offset");

		if (offset == null)
		{
			offset = Vec3i.ZERO;
		}

		if (spongeVersion < 3)
		{
			Map<BlockPos, CompoundData> tileEntities = this.readSpongeBlockEntitiesFromData(tag, spongeVersion);
			tileEntities = this.convertTileEntities_to_1_20_5(tileEntities, minecraftDataVersion);
			this.tileEntities.put(name, tileEntities);
		}

		List<EntityInfo> entities = this.readSpongeEntitiesFromData(tag, offset, spongeVersion);
		entities = this.convertSpongeEntities_to_1_20_5(entities, minecraftDataVersion);
		this.entities.put(name, entities);

		if (tag.contains("Metadata", Constants.NBT.TAG_COMPOUND))
		{
			CompoundData metadata = tag.getCompound("Metadata");

			this.metadata.setName(metadata.getStringOrDefault("Name", name));
			this.metadata.setAuthor(metadata.getStringOrDefault("Author", "?"));
			this.metadata.setTimeCreated(metadata.getLongOrDefault("Date", System.currentTimeMillis()));
		}
		else
		{
			this.metadata.setAuthor("unknown");
			this.metadata.setName(name);
			this.metadata.setTimeCreated(System.currentTimeMillis());
		}
		if (tag.contains("author", Constants.NBT.TAG_STRING))
		{
			this.metadata.setAuthor(tag.getStringOrDefault("author", "?"));
		}

		this.subRegionPositions.put(name, BlockPos.ZERO);
		this.subRegionSizes.put(name, new BlockPos(size.getX(), size.getY(), size.getZ()));
		this.metadata.setRegionCount(1);
		this.metadata.setTotalVolume(size.getX() * size.getY() * size.getZ());
		this.metadata.setEnclosingSize(size);
		this.metadata.setTimeModified(this.metadata.getTimeCreated());
		this.metadata.setTotalBlocks(this.totalBlocksReadFromWorld);
		this.metadata.setSchematicVersion(spongeVersion);
		this.metadata.setMinecraftDataVersion(minecraftDataVersion);
		this.metadata.setFileType(FileType.SPONGE_SCHEMATIC);

		return true;
	}

	public boolean readFromVanillaStructureMetadataOnly(String name, CompoundData tag)
	{

		Vec3i size = DataTypeUtils.readBlockPosFromListTag(tag, "size");

		if ((tag.containsList("palette", Constants.NBT.TAG_COMPOUND) ||
			tag.containsList("palettes", Constants.NBT.TAG_LIST)) &&
			tag.containsList("blocks", Constants.NBT.TAG_COMPOUND) &&
			isSizeValid(size))
		{
			int minecraftDataVersion = tag.getIntOrDefault("DataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());

			if (tag.contains("author", Constants.NBT.TAG_STRING))
			{
				this.getMetadata().setAuthor(tag.getStringOrDefault("author", "?"));
			}

			this.metadata.setName(name);
			this.metadata.setRegionCount(1);
			this.metadata.setTotalVolume(size.getX() * size.getY() * size.getZ());
			this.metadata.setEnclosingSize(size);
			this.metadata.setTimeCreated(System.currentTimeMillis());
			this.metadata.setTimeModified(this.metadata.getTimeCreated());
			this.metadata.setSchematicVersion(0);
			this.metadata.setMinecraftDataVersion(minecraftDataVersion);
			this.metadata.setFileType(FileType.VANILLA_STRUCTURE);

			ListData blockList = tag.getList("blocks");
			this.metadata.setTotalBlocks(blockList.size());

			return true;
		}

		return false;
	}

	public boolean readFromVanillaStructure(String name, CompoundData tag)
	{

		Vec3i size = DataTypeUtils.readBlockPosFromListTag(tag, "size");

		if ((tag.containsList("palette", Constants.NBT.TAG_COMPOUND) || tag.containsList("palettes", Constants.NBT.TAG_LIST)) &&
			tag.containsList("blocks", Constants.NBT.TAG_COMPOUND) &&
			isSizeValid(size))
		{
			ListData paletteTag;

			if (tag.containsList("palette", Constants.NBT.TAG_COMPOUND))
			{
				paletteTag = tag.getList("palette");
			}
			else if (tag.containsList("palettes", Constants.NBT.TAG_LIST))
			{
				ListData palettes = tag.getList("palettes");
				final int pSize = palettes.size();
				Random rand = new Random();
				int seed = rand.nextInt(0, (pSize - 1));

				BaseData list = palettes.get(seed);
				paletteTag = list.getType() == Constants.NBT.TAG_LIST ? (ListData) list : new ListData();
			}
			else
			{
				return false;
			}

			final int minecraftDataVersion = tag.getIntOrDefault("DataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());
			Map<BlockPos, CompoundData> tileMap = new HashMap<>();
			this.tileEntities.put(name, tileMap);

			BlockState air = Blocks.AIR.defaultBlockState();
			int paletteSize = paletteTag.size();
			List<BlockState> list = new ArrayList<>(paletteSize);


			Schema effective = DataFixerMode.getEffectiveSchema(minecraftDataVersion);
			if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION && effective != null)
			{
				Funmatica.LOGGER.info("VanillaStructure: executing Vanilla DataFixer for Block State Palette DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION);
			}
			else if (effective == null)
			{
				Funmatica.LOGGER.warn("readFromVanillaStructure(): Effective Schema has been bypassed.  Not applying Vanilla Data Fixer for Block State Palette DataVersion {}", minecraftDataVersion);
			}

			for (int id = 0; id < paletteSize; ++id)
			{
				CompoundData t = paletteTag.getCompoundAt(id);

				if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION && effective != null)
				{
					
					t = SchematicConversionMaps.updateBlockStates(t, minecraftDataVersion);
				}


				BlockState state = DataTypeUtils.readBlockStateFromTag(t, SchematicWorldHandler.INSTANCE.getRegistryManager());

				list.add(state);
			}

			BlockState zeroState = list.get(0);
			int airId = -1;

			
			
			for (int i = 0; i < paletteSize; ++i)
			{
				if (list.get(i) == air)
				{
					airId = i;
					break;
				}
			}

			if (airId != 0)
			{
				
				if (airId == -1)
				{
					list.add(0, air);
					++paletteSize;
				}
				
				else
				{
					list.set(0, air);
					list.set(airId, zeroState);
				}
			}

			int bits = Math.max(2, Integer.SIZE - Integer.numberOfLeadingZeros(paletteSize - 1));
			FunmaticaBlockStateContainer container = new FunmaticaBlockStateContainer(size.getX(), size.getY(), size.getZ(), bits, null);
			IFunmaticaBlockStatePalette palette = container.getPalette();
			palette.setMapping(list);
			this.blockContainers.put(name, container);

			if (tag.contains("author", Constants.NBT.TAG_STRING))
			{
				this.getMetadata().setAuthor(tag.getStringOrDefault("author", "?"));
			}

			this.subRegionPositions.put(name, BlockPos.ZERO);
			this.subRegionSizes.put(name, new BlockPos(size.getX(), size.getY(), size.getZ()));
			this.metadata.setName(name);
			this.metadata.setRegionCount(1);
			this.metadata.setTotalVolume(size.getX() * size.getY() * size.getZ());
			this.metadata.setEnclosingSize(size);
			this.metadata.setTimeCreated(System.currentTimeMillis());
			this.metadata.setTimeModified(this.metadata.getTimeCreated());
			this.metadata.setSchematicVersion(0);
			this.metadata.setMinecraftDataVersion(minecraftDataVersion);
			this.metadata.setFileType(FileType.VANILLA_STRUCTURE);

			ListData blockList = tag.getList("blocks");
			final int count = blockList.size();
			int totalBlocks = 0;

			for (int i = 0; i < count; ++i)
			{
				CompoundData blockTag = blockList.getCompoundAt(i);

				BlockPos pos = DataTypeUtils.readBlockPosFromListTag(blockTag, "pos");

				if (pos == null)
				{
					InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "Failed to read block position for vanilla structure");
					return false;
				}

				int id = blockTag.getIntOrDefault("state", 0);
				BlockState state;

				
				if (airId == -1)
				{
					state = palette.getBlockState(id + 1);
				}
				else if (airId != 0)
				{
					
					if (id == 0)
					{
						state = zeroState;
					}
					else if (id == airId)
					{
						state = air;
					}
					else
					{
						state = palette.getBlockState(id);
					}
				}
				else
				{
					state = palette.getBlockState(id);
				}

				if (state == null)
				{
					state = air;
				}
				else if (state != air)
				{
					++totalBlocks;
				}

				container.set(pos.getX(), pos.getY(), pos.getZ(), state);

				if (blockTag.contains("nbt", Constants.NBT.TAG_COMPOUND))
				{
					tileMap.put(pos, blockTag.getCompound("nbt"));
				}
			}

			this.metadata.setTotalBlocks(totalBlocks);
			this.entities.put(name, this.readEntitiesFromVanillaStructure(tag, minecraftDataVersion));

			return true;
		}

		return false;
	}

	protected List<EntityInfo> readEntitiesFromVanillaStructure(CompoundData tag, int minecraftDataVersion)
	{
		List<EntityInfo> entities = new ArrayList<>();
		ListData tagList = tag.getList("entities");
		final int size = tagList.size();
		Schema effective = DataFixerMode.getEffectiveSchema(minecraftDataVersion);

		if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION && effective != null)
		{
			Funmatica.LOGGER.info("VanillaStructure: executing Vanilla DataFixer for Entities DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION);
		}
		else if (effective == null)
		{
			Funmatica.LOGGER.warn("readEntitiesFromVanillaStructure(): Effective Schema has been bypassed.  Not applying Vanilla Data Fixer for Entities DataVersion {}", minecraftDataVersion);
		}
		for (int i = 0; i < size; ++i)
		{
			CompoundData entityData = tagList.getCompoundAt(i);
			CompoundData nbtData = entityData.getCompound("nbt");
			if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION && effective != null)
			{
				nbtData = SchematicConversionMaps.updateEntity(nbtData, minecraftDataVersion);
			}

			Vec3 pos = DataTypeUtils.getVec3dCodec(entityData, "pos");

			if (pos != null && !nbtData.isEmpty())
			{
				entities.add(new EntityInfo(pos, nbtData));
			}
		}

		return entities;
	}

	private void postProcessContainerIfNeeded(ListData palette, FunmaticaBlockStateContainer container, @Nullable Map<BlockPos, CompoundData> tiles)
	{
		List<BlockState> states = getStatesFromPaletteData(palette);

		SchematicConverter converter = SchematicConverter.createForFunmatica(this.metadata.minecraftDataVersion);
		Map<BlockState, SchematicConversionFixers.IStateFixer> postProcessingFilter = converter.createPostProcessStateFilter(states);
		if (postProcessingFilter.isEmpty() == false)
		{
			SchematicConverter.postProcessBlocks(container, tiles, postProcessingFilter);
		}
	}

	public static List<BlockState> getStatesFromPaletteData(ListData palette)
	{
		List<BlockState> states = new ArrayList<>();

		final int size = palette.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData tag = palette.getCompoundAt(i);

			BlockState state = DataTypeUtils.readBlockStateFromTag(tag, SchematicWorldHandler.INSTANCE.getRegistryManager());

			if (i > 0 || state != FunmaticaBlockStateContainer.AIR_BLOCK_STATE)
			{
				states.add(state);
			}
		}

		return states;
	}

	private ListData convertBlockStatePalette_1_12_to_1_13_2(ListData oldPalette, int version, int minecraftDataVersion)
	{
		
		
		if (version < SCHEMATIC_VERSION_1_13_2 || (minecraftDataVersion < MINECRAFT_DATA_VERSION_1_13_2 && minecraftDataVersion > 0))
		{
			ListData newPalette = new ListData();
			final int count = oldPalette.size();

			for (int i = 0; i < count; ++i)
			{
				newPalette.add(SchematicConversionMaps.get_1_13_2_StateTagFor_1_12_Tag(oldPalette.getCompoundAt(i)));
			}

			return newPalette;
		}

		return oldPalette;
	}

	private ListData convertBlockStatePalette_to_1_20_5(ListData oldPalette, int minecraftDataVersion)
	{
		if (minecraftDataVersion < Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue())
		{
			minecraftDataVersion = Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue();
		}
		if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION)
		{
			Schema effective = DataFixerMode.getEffectiveSchema(minecraftDataVersion);

			if (effective == null)
			{
				Funmatica.LOGGER.warn("FunmaticaSchematic: Effective Schema has been bypassed.  Not applying Vanilla Data Fixer for Block State Palette DataVersion {}", minecraftDataVersion);
				return oldPalette;
			}

			ListData newPalette = new ListData();
			final int count = oldPalette.size();
			Funmatica.LOGGER.info("FunmaticaSchematic: executing Vanilla DataFixer for Block State Palette DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION);

			for (int i = 0; i < count; ++i)
			{
				newPalette.add(SchematicConversionMaps.updateBlockStates(oldPalette.getCompoundAt(i), minecraftDataVersion));
			}

			return newPalette;
		}

		return oldPalette;
	}

	private Map<BlockPos, CompoundData> convertTileEntities_to_1_20_5(Map<BlockPos, CompoundData> oldTE, int minecraftDataVersion)
	{
		if (minecraftDataVersion < Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue())
		{
			minecraftDataVersion = Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue();
		}
		if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION)
		{
			Schema effective = DataFixerMode.getEffectiveSchema(minecraftDataVersion);

			if (effective == null)
			{
				Funmatica.LOGGER.warn("FunmaticaSchematic: Effective Schema has been bypassed.  Not applying Vanilla Data Fixer for Tile Entities DataVersion {}", minecraftDataVersion);
				return oldTE;
			}

			Map<BlockPos, CompoundData> newTE = new HashMap<>();

			Funmatica.LOGGER.info("FunmaticaSchematic: executing Vanilla DataFixer for Tile Entities DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION);

			for (BlockPos key : oldTE.keySet())
			{
				CompoundData tags = SchematicConversionMaps.updateBlockEntity(SchematicConversionMaps.checkForIdTag(oldTE.get(key), minecraftDataVersion), minecraftDataVersion);
				if (!tags.isEmpty())
				newTE.put(key, tags);
			}

			return newTE;
		}

		return oldTE;
	}

	private ListData convertEntities_to_1_20_5(ListData oldEntitiesList, int minecraftDataVersion)
	{
		if (minecraftDataVersion < Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue())
		{
			minecraftDataVersion = Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue();
		}
		if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION)
		{
			Schema effective = DataFixerMode.getEffectiveSchema(minecraftDataVersion);

			if (effective == null)
			{
				Funmatica.LOGGER.warn("FunmaticaSchematic: Effective Schema has been bypassed.  Not applying Vanilla Data Fixer for Entities DataVersion {}", minecraftDataVersion);
				return oldEntitiesList;
			}

			ListData newEntitiesList = new ListData();
			final int size = oldEntitiesList.size();

			Funmatica.LOGGER.info("FunmaticaSchematic: executing Vanilla DataFixer for Entities DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION);

			for (int i = 0; i < size; i++)
			{
				newEntitiesList.add(SchematicConversionMaps.updateEntity(oldEntitiesList.getCompoundAt(i), minecraftDataVersion));
			}

			return newEntitiesList;
		}

		return oldEntitiesList;
	}

	private List<EntityInfo> convertSpongeEntities_to_1_20_5(List<EntityInfo> oldEntitiesList, int minecraftDataVersion)
	{
		if (minecraftDataVersion < Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue())
		{
			minecraftDataVersion = Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue();
		}

		if (minecraftDataVersion < FunmaticaSchematic.MINECRAFT_DATA_VERSION)
		{
			Schema effective = DataFixerMode.getEffectiveSchema(minecraftDataVersion);

			if (effective == null)
			{
				Funmatica.LOGGER.warn("SpongeSchematic: Effective Schema has been bypassed.  Not applying Vanilla Data Fixer for Entities DataVersion {}", minecraftDataVersion);
				return oldEntitiesList;
			}

			List<EntityInfo> newEntitiesList = new ArrayList<>();

			Funmatica.LOGGER.info("SpongeSchematic: executing Vanilla DataFixer for Entities DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION);

			for (EntityInfo oldEntityInfo : oldEntitiesList)
			{
				newEntitiesList.add(new EntityInfo(oldEntityInfo.posVec, SchematicConversionMaps.updateEntity(oldEntityInfo.nbt, minecraftDataVersion)));
			}

			return newEntitiesList;
		}

		return oldEntitiesList;
	}

	private Map<BlockPos, CompoundData> downgradeTileEntities_to_1_20_4(Map<BlockPos, CompoundData> oldTE, int minecraftDataVersion)
	{
		Map<BlockPos, CompoundData> newTE = new HashMap<>();

		Funmatica.LOGGER.info("FunmaticaSchematic: Downgrade Tile Entities from DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION_1_20_4);

		for (BlockPos key : oldTE.keySet())
		{
			newTE.put(key, SchematicDowngradeConverter.downgradeBlockEntity_to_1_20_4(oldTE.get(key), minecraftDataVersion, Minecraft.getInstance().level.registryAccess()));
		}

		return newTE;
	}

	private ListData downgradeEntities_to_1_20_4(ListData oldEntitiesList, int minecraftDataVersion)
	{
		ListData newEntitiesList = new ListData();
		final int size = oldEntitiesList.size();

		Funmatica.LOGGER.info("FunmaticaSchematic: Downgrade Entities from DataVersion {} -> {}", minecraftDataVersion, FunmaticaSchematic.MINECRAFT_DATA_VERSION_1_20_4);

		for (int i = 0; i < size; i++)
		{
			newEntitiesList.add(SchematicDowngradeConverter.downgradeEntity_to_1_20_4(SchematicConversionMaps.fixEntityTypesFrom1_21_2(oldEntitiesList.getCompoundAt(i), minecraftDataVersion), minecraftDataVersion, Minecraft.getInstance().level.registryAccess()));
		}

		return newEntitiesList;
	}

	private List<EntityInfo> readEntitiesFromData(ListData tagList)
	{
		List<EntityInfo> entityList = new ArrayList<>();
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData entityData = tagList.getCompoundAt(i);

			Vec3 posVec = DataTypeUtils.getVec3dCodec(entityData, "Pos");



			if (posVec != null && entityData.isEmpty() == false)
			{
				entityList.add(new EntityInfo(posVec, entityData));
			}
		}

		return entityList;
	}

	private Map<BlockPos, CompoundData> readTileEntitiesFromData(ListData tagList)
	{
		Map<BlockPos, CompoundData> tileMap = new HashMap<>();
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData tag = tagList.getCompoundAt(i);

			BlockPos pos = DataTypeUtils.readBlockPos(tag);

			if (pos != null && tag.isEmpty() == false)
			{
				tileMap.put(pos, tag);
			}
		}

		return tileMap;
	}

	private <T> Map<BlockPos, ScheduledTick<T>> readPendingTicksFromData(ListData tagList, Registry<T> registry,
	                                                                     String tagName, T emptyValue)
	{
		Map<BlockPos, ScheduledTick<T>> tickMap = new HashMap<>();
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData tag = tagList.getCompoundAt(i);

			if (tag.contains("Time", Constants.NBT.TAG_INT)) 
			{
				T target = null;

				
				try
				{
					Optional<Holder.Reference<T>> opt = registry.get(Identifier.tryParse(tag.getStringOrDefault(tagName, "")));

					
					
					
					
					
					if (opt.isPresent())
					{
						if (opt.get().isBound())
						{
							target = opt.get().value();
						}
						else
						{
							continue;
						}
					}
					else
					{
						continue;
					}
				}
				catch (Exception ignore)
				{
				}

				if (target != null)
				{
					BlockPos pos = new BlockPos(tag.getIntOrDefault("x", 0), tag.getIntOrDefault("y", 0), tag.getIntOrDefault("z", 0));
					TickPriority priority = TickPriority.byValue(tag.getIntOrDefault("Priority", 0));
					
					int scheduledTime = tag.getIntOrDefault("Time", 0);
					long subTick = tag.getLongOrDefault("SubTick", 0L);
					tickMap.put(pos, new ScheduledTick<>(target, pos, scheduledTime, priority, subTick));
				}
			}
		}

		return tickMap;
	}

	private List<EntityInfo> readEntitiesFromData_v1(ListData tagList)
	{
		List<EntityInfo> entityList = new ArrayList<>();
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData tag = tagList.getCompoundAt(i);

			Vec3 posVec = DataTypeUtils.readVec3d(tag);
			CompoundData entityData = tag.getCompound("EntityData");

			if (posVec != null && entityData.isEmpty() == false)
			{
				

				DataTypeUtils.putVec3dCodec(entityData, posVec, "Pos");
				entityList.add(new EntityInfo(posVec, entityData));
			}
		}

		return entityList;
	}

	private Map<BlockPos, CompoundData> readTileEntitiesFromData_v1(ListData tagList)
	{
		Map<BlockPos, CompoundData> tileMap = new HashMap<>();
		final int size = tagList.size();

		for (int i = 0; i < size; ++i)
		{
			CompoundData tag = tagList.getCompoundAt(i);
			CompoundData tileNbt = tag.getCompound("TileNBT");

			

			BlockPos pos = DataTypeUtils.readBlockPos(tag);

			if (pos != null && tileNbt.isEmpty() == false)
			{
				

				DataTypeUtils.writeBlockPos(pos, tileNbt);
				tileMap.put(pos, tileNbt);
			}
		}

		return tileMap;
	}

	public boolean writeToFile(Path dir, String fileNameIn, boolean override)
	{
		return this.writeToFile(dir, fileNameIn, override, false);
	}

	public boolean writeToFile(Path dir, String fileNameIn, boolean override, boolean downgrade)
	{
		
		if (FuntimeUtils.isFuntimeServer())
		{
			return false;
		}

		String fileName = FileNameUtils.generateSimpleUnicodeSafeFileName(fileNameIn);

		if (fileName.endsWith(FILE_EXTENSION) == false)
		{
			fileName = fileName + FILE_EXTENSION;
		}

		Path fileSchematic = dir.resolve(FileNameUtils.generateSafeFileName(fileName)).normalize();

		try
		{
			if (!Files.exists(dir))
			{
				FileUtils.createDirectoriesIfMissing(dir);
			}

			if (!Files.isDirectory(dir))
			{
				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_write_to_file_failed.directory_creation_failed", dir.toAbsolutePath());
				return false;
			}

			if (override == false && Files.exists(fileSchematic))
			{
				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_write_to_file_failed.exists", fileSchematic.toAbsolutePath());
				return false;
			}

			if (downgrade)
			{

				return DataFileUtils.writeCompoundDataToCompressedNbtFile(fileSchematic, this.writeToData_v6());
			}
			else
			{

				return DataFileUtils.writeCompoundDataToCompressedNbtFile(fileSchematic, this.writeToData());
			}
		}
		catch (Throwable e)
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_write_to_file_failed.exception", fileSchematic.toAbsolutePath());
			Funmatica.LOGGER.error(StringUtils.translate("funmatica.error.schematic_write_to_file_failed.exception", fileSchematic.toAbsolutePath()), e);
			Funmatica.LOGGER.error(e.getLocalizedMessage());
		}

		return false;
	}

	public boolean readFromFile()
	{
		return this.readFromFile(this.schematicType);
	}

	private boolean readFromFile(FileType type)
	{
		try
		{

			CompoundData nbt = readDataFromFile(this.schematicFile);

			if (nbt != null)
			{
				if (type == FileType.SPONGE_SCHEMATIC)
				{
					String name = FileUtils.getNameWithoutExtension(this.schematicFile.getFileName().toString()) + " (Converted Sponge)";
					return this.readFromSpongeSchematic(name, nbt);
				}
				else if (type == FileType.VANILLA_STRUCTURE)
				{
					String name = FileUtils.getNameWithoutExtension(this.schematicFile.getFileName().toString()) + " (Converted Structure)";
					return this.readFromVanillaStructure(name, nbt);
				}
				else if (type == FileType.FUNMATICA_SCHEMATIC)
				{
					return this.readFromData(nbt);
				}

				InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_read_from_file_failed.cant_read", this.schematicFile.toAbsolutePath());
			}
		}
		catch (Exception e)
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_read_from_file_failed.exception", this.schematicFile.toAbsolutePath());
			Funmatica.LOGGER.error(e);
		}

		return false;
	}

	public static CompoundData readDataFromFile(Path file)
	{
		if (file == null)
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_read_from_file_failed.no_file");
			return null;
		}

		if (Files.exists(file) == false || Files.isReadable(file) == false)
		{
			InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.error.schematic_read_from_file_failed.cant_read", file.toAbsolutePath());
			return null;
		}



		return DataFileUtils.readCompoundDataFromNbtFile(file);
	}

	public static Path fileFromDirAndName(Path dir, String fileNameIn, FileType schematicType)
	{
		String fileName = FileNameUtils.generateSimpleUnicodeSafeFileName(fileNameIn);

		if (FileNameUtils.doesFileNameContainIllegalCharacters(fileName))
		{
			fileName = FileNameUtils.generateSafeFileName(fileName);
		}

		if (fileName.endsWith(FILE_EXTENSION) == false && schematicType == FileType.FUNMATICA_SCHEMATIC)
		{
			fileName = fileName + FILE_EXTENSION;
		}

		return dir.resolve(fileName).normalize();
	}

	public static void updateMetadataWithFileTime(Path file, SchematicMetadata metadata)
	{
		try
		{
			BasicFileAttributes attr = Files.readAttributes(file, BasicFileAttributes.class);

			metadata.setTimeCreated(attr.creationTime().toMillis());
			metadata.setTimeModified(attr.lastModifiedTime().toMillis());
		}
		catch (Exception err)
		{
			Funmatica.LOGGER.error("getFileCreatedTime(): Exception reading file '{}'; {}", file.getFileName().toString(), err.getLocalizedMessage());
		}
	}

	@Nullable
	public static SchematicMetadata readMetadataFromFile(Path dir, String fileName)
	{
		if (dir == null)
		{
			Funmatica.LOGGER.error("FunmaticaSchematic#readMetadataFromFile(): dir is NULL; please correct this when loading files.");
			return null;
		}

		Path file = dir.resolve(fileName);
		FileType type = FileType.fromFile(file);

		if (type == FileType.INVALID)
		{
			file = fileFromDirAndName(dir, fileName, FileType.FUNMATICA_SCHEMATIC);
			type = FileType.fromFile(file);
		}

		if (type == FileType.INVALID)
		{
			return null;
		}


		CompoundData nbt = readDataFromFile(file);

		if (nbt != null)
		{
			switch (type)
			{
				case FUNMATICA_SCHEMATIC ->
				{
					SchematicMetadata metadata = new SchematicMetadata();

					if (nbt.contains("Version", Constants.NBT.TAG_INT))
					{
						final int version = nbt.getIntOrDefault("Version", -1);

						if (version >= 1 && version <= SCHEMATIC_VERSION)
						{
							metadata.readData(nbt.getCompound("Metadata"));
							metadata.setFileType(type);
							return metadata;
						}
					}
				}
				case SPONGE_SCHEMATIC ->
				{
					FunmaticaSchematic schem = new FunmaticaSchematic(file, type);

					if (schem.readFromSpongeSchematicMetadataOnly(fileName, nbt))
					{
						SchematicMetadata meta = schem.getMetadata();
						updateMetadataWithFileTime(file, meta);
						return meta;
					}
				}
				case VANILLA_STRUCTURE ->
				{
					FunmaticaSchematic schem = new FunmaticaSchematic(file, type);

					if (schem.readFromVanillaStructureMetadataOnly(fileName, nbt))
					{
						SchematicMetadata meta = schem.getMetadata();
						updateMetadataWithFileTime(file, meta);
						return meta;
					}
				}
				case SCHEMATICA_SCHEMATIC ->
				{
					SchematicaSchematic schem = new SchematicaSchematic();

					if (schem.readBlocksFromDataMetadataOnly(file, nbt))
					{
						SchematicMetadata meta = schem.getMetadata();
						updateMetadataWithFileTime(file, meta);
						return meta;
					}
				}
			}
		}

		return null;
	}

	@Nullable
	public static Pair<SchematicSchema, SchematicMetadata> readMetadataAndVersionFromFile(Path dir, String fileName)
	{
		if (dir == null)
		{
			Funmatica.LOGGER.error("FunmaticaSchematic#readMetadataAndVersionFromFile(): dir is NULL; please correct this when loading files.");
			return null;
		}

		Path file = dir.resolve(fileName);
		FileType type = FileType.fromFile(file);

		if (type == FileType.INVALID)
		{
			file = fileFromDirAndName(dir, fileName, FileType.FUNMATICA_SCHEMATIC);
			type = FileType.fromFile(file);
		}

		if (type == FileType.INVALID || type == FileType.TEXT || type == FileType.JSON)
		{
			return null;
		}


		CompoundData nbt = readDataFromFile(file);


		if (nbt != null)
		{
			switch (type)
			{
				case FUNMATICA_SCHEMATIC ->
				{
					SchematicMetadata metadata = new SchematicMetadata();

					if (nbt.contains("Version", Constants.NBT.TAG_INT))
					{
						final int version = nbt.getIntOrDefault("Version", -1);
						final int dataVersion = nbt.getIntOrDefault("MinecraftDataVersion", -1);

						if (version >= 1 && version <= SCHEMATIC_VERSION)
						{
							metadata.readData(nbt.getCompound("Metadata"));
							metadata.setFileType(type);
							return Pair.of(new SchematicSchema(version, dataVersion), metadata);
						}
					}
				}
				case SPONGE_SCHEMATIC ->
				{
					FunmaticaSchematic schem = new FunmaticaSchematic(file, type);

					if (schem.readFromSpongeSchematicMetadataOnly(fileName, nbt))
					{
						SchematicMetadata meta = schem.getMetadata();
						updateMetadataWithFileTime(file, meta);
						return Pair.of(meta.getSchematicSchema(), meta);
					}
				}
				case VANILLA_STRUCTURE ->
				{
					FunmaticaSchematic schem = new FunmaticaSchematic(file, type);

					if (schem.readFromVanillaStructureMetadataOnly(fileName, nbt))
					{
						SchematicMetadata meta = schem.getMetadata();
						updateMetadataWithFileTime(file, meta);
						return Pair.of(meta.getSchematicSchema(), meta);
					}
				}
				case SCHEMATICA_SCHEMATIC ->
				{
					SchematicaSchematic schem = new SchematicaSchematic();

					if (schem.readBlocksFromDataMetadataOnly(file, nbt))
					{
						SchematicMetadata meta = schem.getMetadata();
						updateMetadataWithFileTime(file, meta);
						return Pair.of(meta.getSchematicSchema(), meta);
					}
				}
			}
		}

		return null;
	}

	@Nullable
	public static SchematicSchema readDataVersionFromFile(Path dir, String fileName)
	{
		if (dir == null)
		{
			Funmatica.LOGGER.error("FunmaticaSchematic#readDataVersionFromFile(): dir is NULL; please correct this when loading files.");
			return null;
		}

		Path file = dir.resolve(fileName);
		FileType type = FileType.fromFile(file);

		if (type == FileType.INVALID)
		{
			file = fileFromDirAndName(dir, fileName, FileType.FUNMATICA_SCHEMATIC);
			type = FileType.fromFile(file);
		}

		if (type == FileType.INVALID)
		{
			return null;
		}


		CompoundData nbt = readDataFromFile(file);

		if (nbt != null)
		{
			switch (type)
			{
				case FUNMATICA_SCHEMATIC ->
				{
					if (nbt.contains("Version", Constants.NBT.TAG_INT))
					{
						final int version = nbt.getIntOrDefault("Version", -1);
						final int dataVersion = nbt.getIntOrDefault("MinecraftDataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());

						if (version >= 1)
						{
							return new SchematicSchema(version, dataVersion);
						}
					}
				}
				case SPONGE_SCHEMATIC ->
				{
					CompoundData spongeTag = new CompoundData();

					if (isValidSpongeSchematicv3(nbt))
					{
						spongeTag.combine(nbt.getCompound("Schematic"));
					}
					else if (isValidSpongeSchematic(nbt))
					{
						spongeTag.combine(nbt);
					}

					final int spongeVersion = spongeTag.getIntOrDefault("Version", -1);
					final int minecraftDataVersion = spongeTag.getIntOrDefault("DataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());

					return new SchematicSchema(spongeVersion, minecraftDataVersion);
				}
				case VANILLA_STRUCTURE ->
				{
					int minecraftDataVersion = nbt.getIntOrDefault("DataVersion", Configs.Generic.DATAFIXER_DEFAULT_SCHEMA.getIntegerValue());

					return new SchematicSchema(0, minecraftDataVersion);
				}
			}
		}

		return null;
	}

	@Nullable
	public static FunmaticaSchematic createFromFile(Path dir, String fileName)
	{
		return createFromFile(dir, fileName, FileType.FUNMATICA_SCHEMATIC);
	}

	@Nullable
	public static FunmaticaSchematic createFromFile(Path dir, String fileName, FileType schematicType)
	{
		if (dir == null)
		{
			Funmatica.LOGGER.error("FunmaticaSchematic#createFromFile(): dir is NULL; please correct this when loading files.");
			return null;
		}

		Path file = fileFromDirAndName(dir, fileName, schematicType);
		FunmaticaSchematic schematic = new FunmaticaSchematic(file, schematicType);

		return schematic.readFromFile(schematicType) ? schematic : null;
	}

	public record EntityInfo(Vec3 posVec, CompoundData nbt)
	{
		public EntityInfo(Vec3 posVec, CompoundData nbt)
		{
			this.posVec = posVec;

			if (nbt.contains("SleepingX", Constants.NBT.TAG_INT))
			{
				nbt.putInt("SleepingX", Mth.floor(posVec.x));
			}
			if (nbt.contains("SleepingY", Constants.NBT.TAG_INT))
			{
				nbt.putInt("SleepingY", Mth.floor(posVec.y));
			}
			if (nbt.contains("SleepingZ", Constants.NBT.TAG_INT))
			{
				nbt.putInt("SleepingZ", Mth.floor(posVec.z));
			}

			this.nbt = nbt;
		}

		public Vec3 toVanilla()
		{
			return this.posVec;
		}
	}

	public record SchematicSaveInfo(boolean visibleOnly, boolean includeSupportBlocks, boolean ignoreEntities,
	                                boolean fromSchematicWorld)
	{
		public SchematicSaveInfo(boolean visibleOnly, boolean ignoreEntities)
		{
			this(visibleOnly, false, ignoreEntities, false);
		}
	}

	




	@VisibleForTesting
	@Override
	public String toString()
	{
		CompoundData nbt = new CompoundData();
		CompoundData list = new CompoundData();

		if (this.schematicFile != null)
		{
			nbt.putString("FileName", this.schematicFile.toAbsolutePath().toString());
		}
		if (this.schematicType != null)
		{
			nbt.putString("FileType", this.schematicType.name());
		}

		nbt.putInt("TotalBlocksRead", this.totalBlocksReadFromWorld);

		if (this.blockContainers != null)
		{
			for (String key : this.blockContainers.keySet())
			{
				CompoundData sub = new CompoundData();

				if (this.blockContainers.get(key) != null)
				{
					sub.putCodec("BlockStateContainerSize", Vec3i.CODEC, this.blockContainers.get(key).getSize());
				}
				else
				{
					sub.putCodec("BlockStateContainerSize", Vec3i.CODEC, Vec3i.ZERO);
				}
				if (this.subRegionPositions.get(key) != null)
				{
					sub.putCodec("SubRegionPositions", BlockPos.CODEC, this.subRegionPositions.get(key));
				}
				else
				{
					sub.putCodec("SubRegionPositions", BlockPos.CODEC, BlockPos.ZERO);
				}
				if (this.subRegionSizes.get(key) != null)
				{
					sub.putCodec("SubRegionSizes", BlockPos.CODEC, this.subRegionSizes.get(key));
				}
				else
				{
					sub.putCodec("SubRegionSizes", BlockPos.CODEC, BlockPos.ZERO);
				}

				if (this.tileEntities.get(key) != null)
				{
					sub.putInt("TileEntityCount", this.tileEntities.get(key).size());
				}
				if (this.entities.get(key) != null)
				{
					sub.putInt("EntityCount", this.entities.get(key).size());
				}
				if (this.pendingBlockTicks.get(key) != null)
				{
					sub.putInt("PendingBlockTicks", this.pendingBlockTicks.get(key).size());
				}
				if (this.pendingFluidTicks.get(key) != null)
				{
					sub.putInt("PendingFluidTicks", this.pendingFluidTicks.get(key).size());
				}

				list.put(key, sub);
			}
		}

		nbt.put("Regions", list);
		nbt.put("Metadata", this.metadata.writeDataExtra());

		return "FunmaticaSchematic[" + nbt.toString() + "]";
	}
}
