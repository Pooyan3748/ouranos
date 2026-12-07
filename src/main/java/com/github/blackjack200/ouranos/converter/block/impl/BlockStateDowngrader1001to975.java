package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader1001to975 {
    public BlockEntry downgradeState(BlockEntry entry) {
        // 1.26.30 added the sulfur_spike stalactite/stalagmite block. It shares the exact
        // dripstone_thickness/hanging state schema with pointed_dripstone, so keep the raw state.
        if (entry.name().equals("minecraft:sulfur_spike")) {
            return BlockEntryUtil.build("minecraft:pointed_dripstone", entry.rawState());
        }

        return entry;
    }
}
