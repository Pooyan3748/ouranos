package com.github.blackjack200.ouranos.translators.new_to_old.v1001to944;

import com.github.blackjack200.ouranos.base.ProtocolToProtocol;
import com.github.blackjack200.ouranos.base.WrappedBedrockPacket;
import org.cloudburstmc.protocol.bedrock.data.inventory.EnchantData;
import org.cloudburstmc.protocol.bedrock.data.inventory.EnchantOptionData;
import org.cloudburstmc.protocol.bedrock.packet.DebugDrawerPacket;
import org.cloudburstmc.protocol.bedrock.packet.EntityEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.GraphicsParameterOverridePacket;
import org.cloudburstmc.protocol.bedrock.packet.LocatorBarPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlaySoundPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerEnchantOptionsPacket;
import org.cloudburstmc.protocol.bedrock.packet.StartGamePacket;

// Step from 1001 (1.26.30) down to 944 (1.26.13). Every field added in this window is absent
// from the older serializers, which simply never write it; the work here is the handful of
// cases where silently not writing the field would still produce a malformed or misleading
// packet, plus the packets 944 has no id for at all.
public class Protocol1001to944 extends ProtocolToProtocol {
    @Override
    protected void registerProtocol() {
        // v1001 appends serverEditorConnectionPolicy, allowAnonymousBlockDropsInEditorWorlds and
        // loggingChat to the level settings. Resetting them keeps the strip explicit instead of
        // relying on the v944 serializer happening to skip the fields.
        this.registerClientbound(StartGamePacket.class, wrapped -> {
            final StartGamePacket packet = (StartGamePacket) wrapped.getPacket();
            packet.setServerEditorConnectionPolicy(0);
            packet.setAllowAnonymousBlockDropsInEditorWorlds(false);
            packet.setLoggingChat(false);
        });

        // The v766 serializer used by our oldest clients reads the enchant type as a byte while
        // v975+ read a uint. A type above 255 would be truncated into a different enchant, so the
        // packet is dropped rather than corrupting the enchanting table for that client.
        this.registerClientbound(PlayerEnchantOptionsPacket.class, wrapped -> {
            final PlayerEnchantOptionsPacket packet = (PlayerEnchantOptionsPacket) wrapped.getPacket();
            for (final EnchantOptionData option : packet.getOptions()) {
                if (hasUnencodableType(option)) {
                    wrapped.cancel();
                    return;
                }
            }
        });

        // v975 replaced the v944 textureId int with a texturePath String + iconSize Vec2f, and
        // there is no id -> path map to reverse it. Locator-bar waypoints cannot be expressed
        // below 975.
        this.registerClientbound(LocatorBarPacket.class, WrappedBedrockPacket::cancel);

        // The CYLINDER/PYRAMID/ELLIPSOID/CONE shapes added at v975 have no id in any older codec.
        // Debug-only packet, so dropping beats risking a corrupt payload.
        this.registerClientbound(DebugDrawerPacket.class, WrappedBedrockPacket::cancel);
    }

    private static boolean hasUnencodableType(final EnchantOptionData option) {
        return exceedsByte(option.getEnchants0())
                || exceedsByte(option.getEnchants1())
                || exceedsByte(option.getEnchants2());
    }

    private static boolean exceedsByte(final Iterable<EnchantData> enchants) {
        for (final EnchantData enchant : enchants) {
            if (enchant.getType() > 255) {
                return true;
            }
        }
        return false;
    }
}