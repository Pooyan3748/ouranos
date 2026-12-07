package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader766to748 {
    public BlockEntry downgradeState(BlockEntry entry) {
        if (entry.name().equals("minecraft:resin_bricks")) {
            // Bare resin_bricks (stateless) must reach the dedicated switch case below
            // (brick_block); the prefix branch is only for resin_brick_* shape variants.
            // Fall through to the switch by doing nothing here.
        } else if (entry.name().startsWith("minecraft:resin_brick")) {
            return BlockEntryUtil.build(entry.name().replace("resin_brick", "brick"), entry.rawState());
        } else if (entry.name().equals("minecraft:chiseled_resin_brick")) {
            return BlockEntryUtil.build("minecraft:brick_block", NbtMap.EMPTY);
        }

        return switch (entry.name()) {
            case "minecraft:creaking_heart" -> {
                // The v766 dictionary's vault LATEST hashes are computed from the wrapped
                // canonical form (name + states compound + version int), so emit the exact
                // v766 canonical wrapper: ominous as BOOLEAN false (matches Allay-upgraded
                // form), vault_state mapped from creaking_heart_state, cardinal south.
                // Verified by hash probe: this hashes to the v766 vault LATEST hash.
                final NbtMapBuilder states = NbtMap.builder();
                states.putBoolean("ominous", false);
                states.putString("vault_state", switch (entry.rawState().getString("creaking_heart_state")) {
                    case "dormant" -> "active";
                    case "awake" -> "unlocking";
                    default -> "inactive";
                });
                states.putString("minecraft:cardinal_direction", "south");
                final NbtMapBuilder wrapper = NbtMap.builder();
                wrapper.putString("name", "minecraft:vault");
                wrapper.putCompound("states", states.build());
                wrapper.putInt("version", 18163713);

                yield BlockEntryUtil.build("minecraft:vault", wrapper.build());
            }
            case "minecraft:resin_bricks" -> {
                // resin_bricks (stateless) does not exist in v766; the closest surviving
                // stateless block is brick_block (verified present in v766 canonical data,
                // hash probe confirms the wrapper hashes to its v766 LATEST hash).
                // NOTE: the pre-existing resin_brick* prefix branch above also rewrites
                // resin_brick_* variants; this case only handles the bare resin_bricks.
                // Use a distinct local name so the switch dispatch stays intact.
                final NbtMapBuilder bricksWrapper = NbtMap.builder();
                bricksWrapper.putString("name", "minecraft:brick_block");
                bricksWrapper.putCompound("states", NbtMap.EMPTY);
                bricksWrapper.putInt("version", 18163713);

                yield BlockEntryUtil.build("minecraft:brick_block", bricksWrapper.build());
            }
            case "minecraft:closed_eyeblossom", "minecraft:open_eyeblossom" -> BlockEntryUtil.build("minecraft:white_tulip", NbtMap.EMPTY);
            // Yep, air looks the best xD, what did you say? not practical? then you can cry about it for using an old version LOL.
            case "minecraft:pale_hanging_moss" -> BlockEntryUtil.build("minecraft:air", NbtMap.EMPTY);
            case "minecraft:pale_moss_block" -> BlockEntryUtil.build("minecraft:dead_tube_coral_block", NbtMap.EMPTY);
            case "minecraft:pale_oak_leaves" -> BlockEntryUtil.build("minecraft:mangrove_leaves", entry.rawState());
            case "minecraft:pale_oak_log" -> BlockEntryUtil.build("minecraft:mangrove_log", entry.rawState());
            case "minecraft:stripped_pale_oak_log" -> BlockEntryUtil.build("minecraft:stripped_birch_log", entry.rawState());
            case "minecraft:pale_oak_wood" -> BlockEntryUtil.build("minecraft:birch_wood", entry.rawState());
            case "minecraft:stripped_pale_oak_wood" -> BlockEntryUtil.build("minecraft:stripped_birch_wood", entry.rawState());
            case "minecraft:resin_clump" -> BlockEntryUtil.build("minecraft:pink_petals", NbtMap.builder().putString("minecraft:cardinal_direction", "south").putInt("growth", 2).build());
            case "minecraft:resin_block" -> BlockEntryUtil.build("minecraft:copper_block", NbtMap.EMPTY);
            case "minecraft:pale_moss_carpet" -> BlockEntryUtil.build("minecraft:white_carpet", NbtMap.EMPTY);
            default -> entry;
        };
    }
}
