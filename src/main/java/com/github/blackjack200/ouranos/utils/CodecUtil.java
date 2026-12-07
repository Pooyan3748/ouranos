package com.github.blackjack200.ouranos.utils;

import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.cloudburstmc.protocol.bedrock.data.EncodingSettings;

public class CodecUtil {
    public static BedrockCodec rebuildCodec(BedrockCodec codec) {
        BedrockCodecHelper helper = codec.createHelper();
        // CLIENT-scale limits, not MAX_VALUE: translated chunk/item payloads legitimately
        // exceed SERVER defaults (sub-1.19 clients receive large old-format chunk data),
        // but unbounded caps let a malicious peer force multi-GB allocations (OOM/DoS).
        helper.setEncodingSettings(EncodingSettings.CLIENT.toBuilder()
                .maxListSize(65536)
                .maxInventoryActionsOrRequests(1024)
                .build());
        return codec.toBuilder().helper(() -> helper).build();
    }
}
