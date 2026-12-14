package fi.dy.masa.funmatica.network;

import java.util.Optional;
import javax.annotation.Nullable;
import io.netty.buffer.ByteBuf;
import org.jspecify.annotations.NonNull;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import fi.dy.masa.malilib.gui.Message;
import fi.dy.masa.malilib.network.IClientPayloadData;
import fi.dy.masa.malilib.network.IPluginClientPlayHandler;
import fi.dy.masa.malilib.network.PacketSplitter;
import fi.dy.masa.malilib.network.status.NetworkState;
import fi.dy.masa.malilib.network.status.NetworkStateTracker;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.data.tag.BaseData;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.data.tag.util.DataByteBufUtils;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.data.EntityDataManager;

@Environment(EnvType.CLIENT)
public abstract class ServuxFunmaticaHandler<T extends CustomPacketPayload> implements IPluginClientPlayHandler<T>
{
    private final static ServuxFunmaticaHandler<ServuxFunmaticaPacket.Payload> INSTANCE = new ServuxFunmaticaHandler<>()
    {
        @Override
        public void receive(ServuxFunmaticaPacket.@NonNull Payload payload, ClientPlayNetworking.@NonNull Context context)
        {
            ServuxFunmaticaHandler.INSTANCE.receivePlayPayload(payload, context);
        }
    };
    public static ServuxFunmaticaHandler<ServuxFunmaticaPacket.Payload> getInstance() { return INSTANCE; }

    public static final Identifier CHANNEL_ID = Identifier.fromNamespaceAndPath("servux", "litematics");
    private final NetworkStateTracker tracker = new NetworkStateTracker("litematic_data");

    private boolean servuxRegistered;
    private boolean payloadRegistered = false;
    private long readingSessionKey = -1;

    @Override
    public Identifier getPayloadChannel() { return CHANNEL_ID; }

    @Override
    public boolean isPlayRegistered(Identifier channel)
    {
        if (channel.equals(CHANNEL_ID))
        {
            return this.payloadRegistered;
        }

        return false;
    }

    @Override
    public void setPlayRegistered(Identifier channel)
    {
        if (channel.equals(CHANNEL_ID))
        {
            this.payloadRegistered = true;
        }
    }

    @Override
    public <P extends IClientPayloadData> void decodeClientData(Identifier channel, P data)
    {
        if (!channel.equals(CHANNEL_ID))
        {
            return;
        }
        if (!EntityDataManager.getInstance().isEnabled() || !this.checkFailures())
        {
            return;
        }

        if (data instanceof ServuxFunmaticaPacket packet)
        {
            switch (packet.getType())
            {
                case PACKET_S2C_METADATA ->
                {
                    if (EntityDataManager.getInstance().receiveServuxMetadata(packet.getCompound()))
                    {
                        this.servuxRegistered = true;
                    }
                }
                







                case PACKET_S2C_TASK_STATUS_SYNC ->
                {
                    if (this.servuxRegistered)
                    {
                        EntityDataManager.getInstance().receiveServuxTaskStatusSync(packet.getCompound());
                    }
                }
                case PACKET_S2C_BLOCK_NBT_RESPONSE_SIMPLE ->
                {
                    if (this.servuxRegistered)
                    {
                        EntityDataManager.getInstance().handleBlockEntityData(packet.getPos(), packet.getCompound());
                    }
                }
                case PACKET_S2C_ENTITY_NBT_RESPONSE_SIMPLE ->
                {
                    if (this.servuxRegistered)
                    {
                        EntityDataManager.getInstance().handleEntityData(packet.getEntityId(), packet.getCompound());
                    }
                }
                case PACKET_S2C_NBT_RESPONSE_DATA ->
                {
                    if (!this.servuxRegistered)
                    {
                        return;
                    }
                    if (this.readingSessionKey == -1)
                    {
                        this.readingSessionKey = RandomSource.create(Util.getMillis()).nextLong();
                    }

                    Funmatica.debugLog("ServuxFunmaticaHandler#decodeClientData(): received Litematic Data Packet Slice of size {} (in bytes) // reading session key [{}]", packet.getTotalSize(), this.readingSessionKey);
                    FriendlyByteBuf fullPacket = PacketSplitter.receive(this, this.readingSessionKey, packet.getBuffer());

                    if (fullPacket != null)
                    {
                        try
                        {
                            final int packetSize = fullPacket.readableBytes();
                            this.readingSessionKey = -1;
                            Optional<BaseData> opt = DataByteBufUtils.fromByteBuf(fullPacket);

	                        opt.ifPresent(baseData -> this.handleBulkData((CompoundData) baseData, packetSize));
                        }
                        catch (Exception e)
                        {
                            Funmatica.LOGGER.error("ServuxFunmaticaHandler#decodeClientData(): Entity Data: error reading fullBuffer [{}]", e.getLocalizedMessage());
                        }
                    }
                }
                default ->
                        Funmatica.LOGGER.warn("ServuxFunmaticaHandler#decodeClientData(): received unhandled packetType {} of size {} bytes.", packet.getPacketType(), packet.getTotalSize());
            }
        }
    }

    private void handleBulkData(@Nullable CompoundData data, final int packetSize)
    {
        if (data == null || data.isEmpty())
        {
            return;
        }

        String task = data.getStringOrDefault("Task", "BulkEntityReply");
        Funmatica.debugLog("handleBulkData: received task: {} [Bytes: {} / {}]", task, packetSize, data.sizeInBytes());

        






















        EntityDataManager.getInstance().handleBulkEntityData(-1, data);
    }

    @Override
    public void reset(Identifier channel)
    {
        if (channel.equals(CHANNEL_ID) && this.servuxRegistered)
        {
            this.servuxRegistered = false;
            this.tracker().reset();
            this.readingSessionKey = -1;
        }
    }

    @Override
    public void receivePlayPayload(T payload, ClientPlayNetworking.Context ctx)
    {
        if (payload.type().id().equals(CHANNEL_ID))
        {
            ServuxFunmaticaHandler.INSTANCE.decodeClientData(CHANNEL_ID, ((ServuxFunmaticaPacket.Payload) payload).data());
        }
    }

    @Override
    public void encodeWithSplitter(FriendlyByteBuf buffer, ClientPacketListener handler)
    {
        
        ServuxFunmaticaHandler.INSTANCE.sendPlayPayload(new ServuxFunmaticaPacket.Payload(ServuxFunmaticaPacket.ResponseC2SData(buffer)));
    }

    @Override
    public <P extends IClientPayloadData> void encodeClientData(P data)
    {
        if (!EntityDataManager.getInstance().isEnabled() || !this.checkFailures())
        {
            return;
        }
        if (data instanceof ServuxFunmaticaPacket packet)
        {
            
            if (packet.getType().equals(ServuxFunmaticaPacket.Type.PACKET_C2S_NBT_RESPONSE_START))
            {
                final int maxSize = PacketSplitter.DEFAULT_MAX_RECEIVE_SIZE_S2C - 4096;

                try
                {


                    ByteBuf buffer = DataByteBufUtils.toByteBuf(packet.getCompound(), "");

                    if (buffer.readableBytes() > maxSize)
                    {


                        InfoUtils.showGuiOrInGameMessage(Message.MessageType.ERROR, "funmatica.message.error.placement_paste_too_large_for_servux");
                    }
                    else
                    {
                        PacketSplitter.send(this, new FriendlyByteBuf(buffer), Minecraft.getInstance().getConnection());
                        
                    }
                }
                catch (Exception e)
                {
                    Funmatica.LOGGER.error("ServuxFunmaticaHandler#encodeServerData(): Exception encoding packet for PacketSplitter; {}", e.getLocalizedMessage());
                }
            }
            else if (!ServuxFunmaticaHandler.INSTANCE.sendPlayPayload(new ServuxFunmaticaPacket.Payload(packet)))
            {
                this.tickFailures();
            }
        }
    }

    @Override
    public boolean checkFailures()
    {
        return !(this.tracker().failureCount() > this.maxFailures());
    }

    @Override
    public NetworkStateTracker tracker()
    {
        return this.tracker;
    }

    @Override
    public void tickFailures()
    {
        int count = this.tracker().failureCount();

        if (count > this.maxFailures())
        {
            Funmatica.LOGGER.warn("ServuxFunmaticaHandler$tickFailures(): encountered [{}] sendPayload failures, cancelling any Servux join attempt(s)", this.maxFailures());
            this.servuxRegistered = false;
            this.tracker().lock();
            ServuxFunmaticaHandler.INSTANCE.unregisterPlayReceiver();
            EntityDataManager.getInstance().onPacketFailure();
        }
        else
        {
            this.tracker().tickState(NetworkState.GENERAL_ERROR);
        }
    }
}
