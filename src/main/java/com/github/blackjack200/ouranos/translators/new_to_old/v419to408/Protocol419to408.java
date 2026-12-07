package com.github.blackjack200.ouranos.translators.new_to_old.v419to408;

import com.github.blackjack200.ouranos.base.ProtocolToProtocol;
import com.github.blackjack200.ouranos.converter.BlockStateDictionary;
import com.github.blackjack200.ouranos.data.LegacyBlockIdToStringIdMap;
import com.github.blackjack200.ouranos.session.OuranosSession;
import com.github.blackjack200.ouranos.translators.new_to_old.v419to408.tracker.EntityTracker_v419;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtList;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackResponse;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackResponseStatus;
import org.cloudburstmc.protocol.bedrock.packet.*;

import java.util.List;
import java.util.Objects;

public class Protocol419to408 extends ProtocolToProtocol {
    @Override
    public void init(OuranosSession session) {
        session.put(new EntityTracker_v419(session));
    }

    @Override
    protected void registerProtocol() {
        this.registerClientbound(ItemStackResponsePacket.class, wrapped -> {
            final ItemStackResponsePacket packet = (ItemStackResponsePacket) wrapped.getPacket();

            packet.getEntries().replaceAll(entry -> new ItemStackResponse(entry.getResult().equals(ItemStackResponseStatus.OK), entry.getRequestId(), entry.getContainers()));
        });

        this.registerClientbound(StartGamePacket.class, wrapped -> {
            final StartGamePacket packet = (StartGamePacket) wrapped.getPacket();

            final List<NbtMap> states = BlockStateDictionary.getInstance(wrapped.getOutput()).getKnownStates().stream().map((e) -> {
                short legacyId = (short) (Objects.requireNonNullElse(LegacyBlockIdToStringIdMap.getInstance().fromString(wrapped.getOutput(), e.name()), 255) & 0xfffffff);
                return NbtMap.builder().putCompound("block", e.rawState()).putShort("id", legacyId).build();
            }).toList();
            packet.setBlockPalette(new NbtList<>(NbtType.COMPOUND, states));
        });

        this.registerServerbound(PlayerAuthInputPacket.class, wrapped -> {
            final PlayerAuthInputPacket packet = (PlayerAuthInputPacket) wrapped.getPacket();
            packet.setDelta(Vector3f.ZERO);
        });
        
        // Entity position translation part
        this.registerClientbound(RemoveEntityPacket.class, wrapped -> {
            final RemoveEntityPacket packet = (RemoveEntityPacket) wrapped.getPacket();
            wrapped.session().get(EntityTracker_v419.class).remove(packet.getUniqueEntityId());
        });
        this.registerClientbound(AddPaintingPacket.class, wrapped -> {
            final AddPaintingPacket packet = (AddPaintingPacket) wrapped.getPacket();
            wrapped.session().get(EntityTracker_v419.class).cache(packet.getRuntimeEntityId(), packet.getUniqueEntityId(), packet.getPosition(), Vector3f.ZERO);
        });
        this.registerClientbound(AddItemEntityPacket.class, wrapped -> {
            final AddItemEntityPacket packet = (AddItemEntityPacket) wrapped.getPacket();
            wrapped.session().get(EntityTracker_v419.class).cache(packet.getRuntimeEntityId(), packet.getUniqueEntityId(), packet.getPosition(), Vector3f.ZERO);
        });
        this.registerClientbound(AddPlayerPacket.class, wrapped -> {
            final AddPlayerPacket packet = (AddPlayerPacket) wrapped.getPacket();
            wrapped.session().get(EntityTracker_v419.class).cache(packet.getRuntimeEntityId(), packet.getUniqueEntityId(), packet.getPosition(), packet.getRotation());
        });
        this.registerClientbound(AddEntityPacket.class, wrapped -> {
            final AddEntityPacket packet = (AddEntityPacket) wrapped.getPacket();
            // AddEntityPacket only carries (pitch, yaw); headYaw defaults to yaw.
            wrapped.session().get(EntityTracker_v419.class).cache(packet.getRuntimeEntityId(), packet.getUniqueEntityId(), packet.getPosition(), Vector3f.from(packet.getRotation().getX(), packet.getRotation().getY(), packet.getRotation().getY()));
        });
        this.registerClientbound(MovePlayerPacket.class, wrapped -> {
            final MovePlayerPacket packet = (MovePlayerPacket) wrapped.getPacket();
            wrapped.session().get(EntityTracker_v419.class).moveAbsolute(packet.getRuntimeEntityId(), packet.getPosition(), packet.getRotation());
        });
        this.registerClientbound(MoveEntityAbsolutePacket.class, wrapped -> {
            final MoveEntityAbsolutePacket packet = (MoveEntityAbsolutePacket) wrapped.getPacket();
            wrapped.session().get(EntityTracker_v419.class).moveAbsolute(packet.getRuntimeEntityId(), packet.getPosition(), packet.getRotation());
        });

        // v408 codecs have no MoveEntityDeltaPacket (introduced in v419), so the packet
        // cannot be re-encoded downstream. Convert to the absolute movement packet
        // that pre-419 clients speak, otherwise every delta packet is dropped.
        this.registerClientbound(MoveEntityDeltaPacket.class, wrapped -> {
            final EntityTracker_v419 entityTracker = wrapped.session().get(EntityTracker_v419.class);
            final MoveEntityDeltaPacket packet = (MoveEntityDeltaPacket) wrapped.getPacket();

            final EntityTracker_v419.EntityCache entity = entityTracker.getEntity(packet.getRuntimeEntityId());
            if (entity == null) {
                wrapped.cancel();
                return;
            }

            final MoveEntityAbsolutePacket absolute = new MoveEntityAbsolutePacket();
            absolute.setRuntimeEntityId(packet.getRuntimeEntityId());

            float posX = entity.getPosition().getX();
            float posY = entity.getPosition().getY();
            float posZ = entity.getPosition().getZ();
            if (packet.getFlags().contains(MoveEntityDeltaPacket.Flag.HAS_X)) {
                posX = packet.getX();
            }
            if (packet.getFlags().contains(MoveEntityDeltaPacket.Flag.HAS_Y)) {
                posY = packet.getY();
            }
            if (packet.getFlags().contains(MoveEntityDeltaPacket.Flag.HAS_Z)) {
                posZ = packet.getZ();
            }

            float pitch = entity.getRotation().getX();
            float yaw = entity.getRotation().getY();
            float headYaw = entity.getRotation().getZ();
            if (packet.getFlags().contains(MoveEntityDeltaPacket.Flag.HAS_PITCH)) {
                pitch = packet.getPitch();
            }
            if (packet.getFlags().contains(MoveEntityDeltaPacket.Flag.HAS_YAW)) {
                yaw = packet.getYaw();
            }
            if (packet.getFlags().contains(MoveEntityDeltaPacket.Flag.HAS_HEAD_YAW)) {
                headYaw = packet.getHeadYaw();
            }

            absolute.setPosition(Vector3f.from(posX, posY, posZ));
            absolute.setRotation(Vector3f.from(pitch, yaw, headYaw));
            absolute.setOnGround(packet.getFlags().contains(MoveEntityDeltaPacket.Flag.ON_GROUND));
            absolute.setTeleported(packet.getFlags().contains(MoveEntityDeltaPacket.Flag.TELEPORTING));
            absolute.setForceMove(packet.getFlags().contains(MoveEntityDeltaPacket.Flag.FORCE_MOVE_LOCAL_ENTITY));

            entityTracker.moveRelative(entity, packet);
            wrapped.setPacket(absolute);
        });
    }
}
