package fi.dy.masa.funmatica.network;

import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.network.IClientPayloadData;
import fi.dy.masa.malilib.util.data.tag.BaseData;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.data.tag.converter.DataConverterNbt;
import fi.dy.masa.malilib.util.data.tag.util.DataByteBufUtils;
import fi.dy.masa.funmatica.Funmatica;

public class ServuxFunmaticaPacket implements IClientPayloadData
{
	private Type packetType;
	private int entityId;
	private BlockPos pos;
	private CompoundData nbt;
	private ChunkPos chunkPos;
	private FriendlyByteBuf buffer;
	public static final int PROTOCOL_VERSION = 2;

	private ServuxFunmaticaPacket(Type type)
	{
		this.packetType = type;
		this.entityId = -1;
		this.pos = BlockPos.ZERO;
		this.chunkPos = ChunkPos.ZERO;
		this.nbt = new CompoundData();
		this.clearPacket();
	}

	public static ServuxFunmaticaPacket MetadataRequest(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_METADATA_REQUEST);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	public static ServuxFunmaticaPacket MetadataResponse(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_METADATA);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	public static ServuxFunmaticaPacket UnregisterReply(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_UNREGISTER_REPLY);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	
	public static ServuxFunmaticaPacket SimpleEntityResponse(int entityId, @Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_ENTITY_NBT_RESPONSE_SIMPLE);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		packet.entityId = entityId;
		return packet;
	}

	public static ServuxFunmaticaPacket SimpleBlockResponse(BlockPos pos, @Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_BLOCK_NBT_RESPONSE_SIMPLE);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		packet.pos = pos.immutable();
		return packet;
	}

	public static ServuxFunmaticaPacket BlockEntityRequest(BlockPos pos)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_BLOCK_ENTITY_REQUEST);
		packet.pos = pos.immutable();
		return packet;
	}

	public static ServuxFunmaticaPacket EntityRequest(int entityId)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_ENTITY_REQUEST);
		packet.entityId = entityId;
		return packet;
	}

	public static ServuxFunmaticaPacket TaskRequest(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_TASK_REQUEST);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	public static ServuxFunmaticaPacket TaskResponse(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_TASK_RESPONSE);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	public static ServuxFunmaticaPacket TaskStatusSync(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_TASK_STATUS_SYNC);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	public static ServuxFunmaticaPacket TaskCancel(@Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_TASK_CANCEL);
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	public static ServuxFunmaticaPacket BulkNbtRequest(ChunkPos chunkPos, @Nullable CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_BULK_ENTITY_NBT_REQUEST);
		packet.chunkPos = chunkPos;
		if (nbt != null)
		{
			packet.nbt.combine(nbt);
		}
		return packet;
	}

	
	public static ServuxFunmaticaPacket ResponseS2CStart(@Nonnull CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_NBT_RESPONSE_START);
		packet.nbt.combine(nbt);
		return packet;
	}

	public static ServuxFunmaticaPacket ResponseS2CData(@Nonnull FriendlyByteBuf buffer)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_S2C_NBT_RESPONSE_DATA);
		packet.buffer = new FriendlyByteBuf(buffer.copy());
		packet.nbt = new CompoundData();
		return packet;
	}

	public static ServuxFunmaticaPacket ResponseC2SStart(@Nonnull CompoundData nbt)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_NBT_RESPONSE_START);
		packet.nbt.combine(nbt);
		return packet;
	}

	public static ServuxFunmaticaPacket ResponseC2SData(@Nonnull FriendlyByteBuf buffer)
	{
		var packet = new ServuxFunmaticaPacket(Type.PACKET_C2S_NBT_RESPONSE_DATA);
		packet.buffer = new FriendlyByteBuf(buffer.copy());
		packet.nbt = new CompoundData();
		return packet;
	}

	private void clearPacket()
	{
		if (this.buffer != null)
		{
			this.buffer.clear();
			this.buffer = new FriendlyByteBuf(Unpooled.buffer());
		}
	}

	@Override
	public int getVersion()
	{
		return PROTOCOL_VERSION;
	}

	@Override
	public int getPacketType()
	{
		return this.packetType.get();
	}

	@Override
	public int getTotalSize()
	{
		int total = 2;

		if (this.nbt != null && !this.nbt.isEmpty())
		{
			total += this.nbt.sizeInBytes();
		}
		if (this.buffer != null)
		{
			total += this.buffer.readableBytes();
		}

		return total;
	}

	public Type getType()
	{
		return this.packetType;
	}

	public int getEntityId() {return this.entityId;}

	public BlockPos getPos() {return this.pos;}

	public CompoundData getCompound()
	{
		return this.nbt;
	}

	@Deprecated
	private static CompoundData fromVanilla(CompoundTag nbt)
	{
		if (nbt != null && !nbt.isEmpty())
		{
			return DataConverterNbt.fromVanillaCompound(nbt);
		}

		return new CompoundData();
	}

	@Deprecated
	private CompoundTag toVanilla()
	{
		if (this.nbt != null && !this.nbt.isEmpty())
		{
			return DataConverterNbt.toVanillaCompound(this.nbt);
		}

		return new CompoundTag();
	}

	public ChunkPos getChunkPos() {return this.chunkPos;}

	public FriendlyByteBuf getBuffer()
	{
		return this.buffer;
	}

	public boolean hasBuffer() {return this.buffer != null && this.buffer.isReadable();}

	public boolean hasNbt() {return this.nbt != null && !this.nbt.isEmpty();}

	@Override
	public boolean isEmpty()
	{
		return !this.hasBuffer() && !this.hasNbt();
	}

	@Override
	public void toPacket(FriendlyByteBuf output)
	{
		output.writeVarInt(this.packetType.get());

		switch (this.packetType)
		{
			case PACKET_C2S_BLOCK_ENTITY_REQUEST ->
			{
				
				try
				{
					output.writeBlockPos(this.pos);
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing Block Entity Request to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_ENTITY_REQUEST ->
			{
				
				try
				{
					output.writeVarInt(this.entityId);
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing Entity Request to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_BLOCK_NBT_RESPONSE_SIMPLE ->
			{
				try
				{
					output.writeBlockPos(this.pos);

					DataByteBufUtils.toByteBuf(output, this.nbt, "");
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing Block Entity Response to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_ENTITY_NBT_RESPONSE_SIMPLE ->
			{
				try
				{
					output.writeVarInt(this.entityId);

					DataByteBufUtils.toByteBuf(output, this.nbt, "");
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing Entity Response to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_BULK_ENTITY_NBT_REQUEST ->
			{
				try
				{
					output.writeChunkPos(this.chunkPos);

					DataByteBufUtils.toByteBuf(output, this.nbt, "");
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing Bulk Entity Request to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_NBT_RESPONSE_DATA, PACKET_C2S_NBT_RESPONSE_DATA ->
			{
				
				try
				{
					output.writeBytes(this.buffer.copy());
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing buffer data to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_METADATA_REQUEST, PACKET_S2C_METADATA ->
			{
				
				try
				{
					output.writeNbt(this.toVanilla());

				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing Data to packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_UNREGISTER_REPLY, PACKET_C2S_TASK_REQUEST, PACKET_S2C_TASK_RESPONSE, PACKET_S2C_TASK_STATUS_SYNC, PACKET_C2S_TASK_CANCEL ->
			{
				
				try
				{

					DataByteBufUtils.toByteBuf(output, this.nbt, "");
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: error writing NBT to packet: [{}]", e.getLocalizedMessage());
				}
			}
			default -> Funmatica.LOGGER.error("ServuxEntitiesPacket#toPacket: Unknown packet type!");
		}
	}

	@Nullable
	public static ServuxFunmaticaPacket fromPacket(FriendlyByteBuf input)
	{
		int i = input.readVarInt();
		Type type = getType(i);

		if (type == null)
		{
			
			Funmatica.LOGGER.warn("ServuxEntitiesPacket#fromPacket: invalid packet type received");
			return null;
		}
		switch (type)
		{
			case PACKET_C2S_BLOCK_ENTITY_REQUEST ->
			{
				
				try
				{
					return ServuxFunmaticaPacket.BlockEntityRequest(input.readBlockPos());
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Block Entity Request from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_ENTITY_REQUEST ->
			{
				
				try
				{
					return ServuxFunmaticaPacket.EntityRequest(input.readVarInt());
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Entity Request from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_BLOCK_NBT_RESPONSE_SIMPLE ->
			{
				try
				{
					BlockPos pos = input.readBlockPos();
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.SimpleBlockResponse(pos, (CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Block Entity Response from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_ENTITY_NBT_RESPONSE_SIMPLE ->
			{
				try
				{
					final int entityId = input.readVarInt();
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.SimpleEntityResponse(entityId, (CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Entity Response from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_BULK_ENTITY_NBT_REQUEST ->
			{
				try
				{
					ChunkPos pos = input.readChunkPos();
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.BulkNbtRequest(pos, (CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Bulk Entity Request from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_NBT_RESPONSE_DATA ->
			{
				
				try
				{
					return ServuxFunmaticaPacket.ResponseS2CData(new FriendlyByteBuf(input.readBytes(input.readableBytes())));
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading S2C Bulk Response Buffer from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_NBT_RESPONSE_DATA ->
			{
				
				try
				{
					return ServuxFunmaticaPacket.ResponseC2SData(new FriendlyByteBuf(input.readBytes(input.readableBytes())));
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading C2S Bulk Response Buffer from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_METADATA_REQUEST ->
			{
				
				try
				{

                    return ServuxFunmaticaPacket.MetadataRequest(fromVanilla(input.readNbt()));




				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Metadata Request from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_METADATA ->
			{
				
				try
				{

                    return ServuxFunmaticaPacket.MetadataResponse(fromVanilla(input.readNbt()));




				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: error reading Metadata Response from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_UNREGISTER_REPLY ->
			{
				
				try
				{
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.UnregisterReply((CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxFunmaticaPacket#fromPacket: error reading Unregister Reply from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_TASK_REQUEST ->
			{
				
				try
				{
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.TaskRequest((CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxFunmaticaPacket#fromPacket: error reading Task Request from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_TASK_RESPONSE ->
			{
				
				try
				{
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.TaskResponse((CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxFunmaticaPacket#fromPacket: error reading Task Response from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_S2C_TASK_STATUS_SYNC ->
			{
				
				try
				{
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.TaskStatusSync((CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxFunmaticaPacket#fromPacket: error reading Task Status Sync from packet: [{}]", e.getLocalizedMessage());
				}
			}
			case PACKET_C2S_TASK_CANCEL ->
			{
				
				try
				{
					Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(input);

					if (opt.isPresent())
					{
						return ServuxFunmaticaPacket.TaskCancel((CompoundData) opt.get());
					}
				}
				catch (Exception e)
				{
					Funmatica.LOGGER.error("ServuxFunmaticaPacket#fromPacket: error reading Task Cancel from packet: [{}]", e.getLocalizedMessage());
				}
			}
			default -> Funmatica.LOGGER.error("ServuxEntitiesPacket#fromPacket: Unknown packet type!");
		}

		return null;
	}

	@Override
	public void clear()
	{
		if (this.nbt != null && !this.nbt.isEmpty())
		{
			this.nbt = new CompoundData();
		}
		this.clearPacket();
		this.entityId = -1;
		this.pos = BlockPos.ZERO;
		this.packetType = null;
	}

	@Nullable
	public static Type getType(int input)
	{
		for (Type type : Type.values())
		{
			if (type.get() == input)
			{
				return type;
			}
		}

		return null;
	}

	public enum Type
	{
		PACKET_S2C_METADATA(1),
		PACKET_C2S_METADATA_REQUEST(2),
		PACKET_C2S_BLOCK_ENTITY_REQUEST(3),
		PACKET_C2S_ENTITY_REQUEST(4),
		PACKET_S2C_BLOCK_NBT_RESPONSE_SIMPLE(5),
		PACKET_S2C_ENTITY_NBT_RESPONSE_SIMPLE(6),
		PACKET_C2S_BULK_ENTITY_NBT_REQUEST(7),
		PACKET_C2S_UNREGISTER_REPLY(8),
		
		PACKET_S2C_NBT_RESPONSE_START(10),
		PACKET_S2C_NBT_RESPONSE_DATA(11),
		
		PACKET_C2S_NBT_RESPONSE_START(12),
		PACKET_C2S_NBT_RESPONSE_DATA(13),
		
		PACKET_C2S_TASK_REQUEST(14),
		PACKET_S2C_TASK_RESPONSE(15),
		PACKET_S2C_TASK_STATUS_SYNC(16),
		PACKET_C2S_TASK_CANCEL(17),
		;

		private final int type;

		Type(int type)
		{
			this.type = type;
		}

		int get() {return this.type;}
	}

	public record Payload(ServuxFunmaticaPacket data) implements CustomPacketPayload
	{
		public static final CustomPacketPayload.Type<Payload> ID = new CustomPacketPayload.Type<>(ServuxFunmaticaHandler.CHANNEL_ID);
		public static final StreamCodec<FriendlyByteBuf, Payload> CODEC = CustomPacketPayload.codec(Payload::write, Payload::new);

		public Payload(FriendlyByteBuf input)
		{
			this(fromPacket(input));
		}

		private void write(FriendlyByteBuf output)
		{
			data.toPacket(output);
		}

		@Override
		public @Nonnull CustomPacketPayload.Type<? extends CustomPacketPayload> type()
		{
			return ID;
		}
	}
}
