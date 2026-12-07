package com.github.blackjack200.ouranos.translators.new_to_old.v560to577;

import com.github.blackjack200.ouranos.base.ProtocolToProtocol;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.packet.LevelEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelSoundEventPacket;

import static org.cloudburstmc.protocol.bedrock.data.SoundEvent.*;

public class Protocol560to577 extends ProtocolToProtocol {
    @Override
    protected void registerProtocol() {
        this.registerClientbound(LevelSoundEventPacket.class, wrapped -> {
            final LevelSoundEventPacket packet = (LevelSoundEventPacket) wrapped.getPacket();
            final SoundEvent sound = packet.getSound();
            // Pre-560 codecs have no ids for these sounds and old clients predict them
            // locally from block interactions. Only DOOR_OPEN has an old LevelEvent
            // equivalent (SOUND_DOOR_OPEN); the rest must not be re-sent.
            if (sound == DOOR_OPEN) {
                final LevelEventPacket levelEvent = new LevelEventPacket();
                levelEvent.setType(LevelEvent.SOUND_DOOR_OPEN);
                levelEvent.setPosition(packet.getPosition());
                wrapped.setPacket(levelEvent);
            } else if (sound == DOOR_CLOSE || sound == TRAPDOOR_OPEN || sound == TRAPDOOR_CLOSE || sound == FENCE_GATE_OPEN || sound == FENCE_GATE_CLOSE) {
                wrapped.cancel();
            }
        });
    }
}
