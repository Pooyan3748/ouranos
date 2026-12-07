package com.github.blackjack200.ouranos.utils;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.util.ReferenceCounted;
import org.cloudburstmc.protocol.bedrock.data.SubChunkData;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientCacheMissResponsePacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.ResourcePackChunkDataPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.UnknownPacket;

// Netty ownership rules for translated packets: decoded payloads are retained
// slices pinning the io buffer they were read from, so a packet object must be
// released once nobody needs it, and a result packet that outlives its io
// buffer must own independent copies instead.
public final class PacketBuffers {
    private PacketBuffers() {
    }

    // Drop a dead intermediate packet (already re-encoded elsewhere).
    public static void release(BedrockPacket packet) {
        if (packet instanceof ReferenceCounted rc && rc.refCnt() > 0) {
            rc.release(rc.refCnt());
        }
    }

    // Copy payloads so the io buffer they were decoded from can be freed.
    public static void detach(BedrockPacket packet) {
        if (packet instanceof LevelChunkPacket chunk) {
            if (chunk.getData() != null) {
                chunk.setData(detachedCopy(chunk.getData()));
            }
        } else if (packet instanceof SubChunkPacket sub) {
            for (SubChunkData s : sub.getSubChunks()) {
                if (s.getData() != null) {
                    s.setData(detachedCopy(s.getData()));
                }
                if (s.getHeightMapData() != null) {
                    s.setHeightMapData(detachedCopy(s.getHeightMapData()));
                }
                if (s.getRenderHeightMapData() != null) {
                    s.setRenderHeightMapData(detachedCopy(s.getRenderHeightMapData()));
                }
            }
        } else if (packet instanceof ResourcePackChunkDataPacket rp) {
            if (rp.getData() != null) {
                rp.setData(detachedCopy(rp.getData()));
            }
        } else if (packet instanceof ClientCacheMissResponsePacket miss) {
            for (var entry : miss.getBlobs().long2ObjectEntrySet()) {
                if (entry.getValue() != null) {
                    entry.setValue(detachedCopy(entry.getValue()));
                }
            }
        } else if (packet instanceof UnknownPacket unknown) {
            if (unknown.getPayload() != null) {
                unknown.setPayload(detachedCopy(unknown.getPayload()));
            }
        }
    }

    // Independent copy; the old slice is dropped so it stops pinning its parent.
    private static ByteBuf detachedCopy(ByteBuf old) {
        ByteBuf fresh = Unpooled.copiedBuffer(old);
        if (old.refCnt() > 0) {
            old.release();
        }
        return fresh;
    }
}
