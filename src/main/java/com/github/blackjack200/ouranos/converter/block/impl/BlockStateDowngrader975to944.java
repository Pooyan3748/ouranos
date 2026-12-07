package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader975to944 {
    public BlockEntry downgradeState(BlockEntry entry) {
        final String name = entry.name();

        // 1.26.20 introduced the cinnabar (red mineral) and sulfur (yellow mineral) block families
        // (covering full, polished, chiseled, brick, slab, stairs, wall and double_slab variants).
        // Downgrade each shape onto the closest sandstone-family block that shares the same state
        // schema (stairs/slab/wall carry identical keys), so the rawState can be preserved.
        final boolean cinnabar = name.contains("cinnabar");
        final boolean sulfur = name.contains("sulfur");
        if (cinnabar || sulfur) {
            final String base = cinnabar ? "red_sandstone" : "sandstone";
            final String block = name.substring("minecraft:".length());
            String target;

            if (block.endsWith("_stairs")) {
                target = base + "_stairs";
            } else if (block.endsWith("_wall")) {
                target = base + "_wall";
            } else if (block.endsWith("_double_slab")) {
                target = base + "_double_slab";
            } else if (block.endsWith("_slab")) {
                target = base + "_slab";
            } else if (block.equals("potent_sulfur")) {
                // Potent sulfur carries a sulfur-only "potent_sulfur_state" property that no
                // target block has; collapse to a plain block with no state.
                return BlockEntryUtil.build("minecraft:gold_block", NbtMap.EMPTY);
            } else {
                target = base;
            }

            return BlockEntryUtil.build("minecraft:" + target, entry.rawState());
        }
        if (name.equals("minecraft:golden_dandelion")) {
            return BlockEntryUtil.build("minecraft:dandelion", NbtMap.EMPTY);
        }

        return entry;
    }
}
