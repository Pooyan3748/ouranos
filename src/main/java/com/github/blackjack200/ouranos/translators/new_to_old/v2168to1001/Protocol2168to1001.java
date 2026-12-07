package com.github.blackjack200.ouranos.translators.new_to_old.v2168to1001;

import com.github.blackjack200.ouranos.base.ProtocolToProtocol;
import com.github.blackjack200.ouranos.base.WrappedBedrockPacket;
import org.cloudburstmc.protocol.bedrock.data.LevelEventType;
import org.cloudburstmc.protocol.bedrock.data.ParticleType;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataMap;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.packet.AddEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.AddItemEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.AddPlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelEventGenericPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelSoundEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityDataPacket;

import java.util.EnumMap;

// Step from 2168 (1.26.40) down to 1001 (1.26.30). Only values 2168 added to shared enum and
// metadata tables need a step here: each codec writes packets through its own TypeMap, so a
// constant introduced at 2168 has no id below it and throws at encode time. Plain id
// renumbering between the two is handled by each codec's own table.
public class Protocol2168to1001 extends ProtocolToProtocol {
    /**
     * Particles introduced at 2168; the 1001 LEVEL_EVENTS table ends before them.
     */
    private static final ParticleType[] NEW_PARTICLES = {
            ParticleType.ORANGE_POPLAR_LEAVES,
            ParticleType.RED_POPLAR_LEAVES,
            ParticleType.YELLOW_POPLAR_LEAVES
    };

    /**
     * Sounds introduced at 2168. Codecs from 975 up write the sound name as a string so the
     * renumbering is invisible there, but every earlier codec in the chain writes the numeric
     * id and throws on these.
     */
    private static final SoundEvent[] NEW_SOUNDS = {
            SoundEvent.MOUNT,
            SoundEvent.DISMOUNT,
            SoundEvent.STRAW_BED_BREAK_LEAVE
    };

    @Override
    protected void registerProtocol() {
        // One lost sound beats a codec that throws while encoding the packet.
        this.registerClientbound(LevelSoundEventPacket.class, wrapped -> {
            final SoundEvent sound = ((LevelSoundEventPacket) wrapped.getPacket()).getSound();
            for (final SoundEvent newSound : NEW_SOUNDS) {
                if (sound == newSound) {
                    wrapped.cancel();
                    return;
                }
            }
        });

        this.registerClientbound(LevelEventPacket.class, wrapped -> {
            if (isNewParticle(((LevelEventPacket) wrapped.getPacket()).getType())) {
                wrapped.cancel();
            }
        });
        this.registerClientbound(LevelEventGenericPacket.class, wrapped -> {
            if (isNewParticle(((LevelEventGenericPacket) wrapped.getPacket()).getType())) {
                wrapped.cancel();
            }
        });

        // Entity metadata is stateful: strip the unrepresentable entries rather than dropping the
        // whole packet, so the entity keeps its position and health.
        this.registerClientbound(SetEntityDataPacket.class, wrapped ->
                stripUnrepresentableMetadata(((SetEntityDataPacket) wrapped.getPacket()).getMetadata()));
        this.registerClientbound(AddPlayerPacket.class, wrapped ->
                stripUnrepresentableMetadata(((AddPlayerPacket) wrapped.getPacket()).getMetadata()));
        this.registerClientbound(AddEntityPacket.class, wrapped ->
                stripUnrepresentableMetadata(((AddEntityPacket) wrapped.getPacket()).getMetadata()));
        this.registerClientbound(AddItemEntityPacket.class, wrapped ->
                stripUnrepresentableMetadata(((AddItemEntityPacket) wrapped.getPacket()).getMetadata()));
    }

    private static void stripUnrepresentableMetadata(final EntityDataMap metadata) {
        if (metadata == null) {
            return;
        }

        // Entity flag 130 is new at 2168; the 1001 table ends at 129 and the serializer resolves
        // every present flag through it before choosing a chunk, so it throws.
        removeNewFlag(metadata, EntityDataTypes.FLAGS);
        removeNewFlag(metadata, EntityDataTypes.FLAGS_2);

        // The only genuinely new EntityDataType at 2168; 1001 has no definition for it and the
        // helper dereferences the null the type map returns.
        metadata.remove(EntityDataTypes.UNKNOWN_HORSE_INT_25);

        final ParticleType particle = metadata.get(EntityDataTypes.AREA_EFFECT_CLOUD_PARTICLE);
        if (isNewParticle(particle)) {
            metadata.remove(EntityDataTypes.AREA_EFFECT_CLOUD_PARTICLE);
        }
    }

    private static boolean isNewParticle(final LevelEventType type) {
        for (final ParticleType newParticle : NEW_PARTICLES) {
            if (type == newParticle) {
                return true;
            }
        }
        return false;
    }

    private static void removeNewFlag(final EntityDataMap metadata,
                                      final EntityDataType<EnumMap<EntityFlag, Boolean>> type) {
        final EnumMap<EntityFlag, Boolean> flags = metadata.get(type);
        if (flags != null) {
            flags.remove(EntityFlag.NOT_PICKABLE_FROM_INSIDE);
        }
    }
}