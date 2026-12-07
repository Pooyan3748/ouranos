package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader786to776 {
    public BlockEntry downgradeState(BlockEntry entry) {
        return switch (entry.name()) {
            // v776 pink_petals carries growth + minecraft:cardinal_direction; the leaf_litter /
            // wildflowers raw states have the identical schema, but direction strings must be
            // converted to the v776-era int "direction" (south=0, west=1, north=2, east=3).
            case "minecraft:leaf_litter", "minecraft:wildflowers" -> {
                final NbtMapBuilder fixed = entry.rawState().toBuilder();
                final String dir = entry.rawState().getString("minecraft:cardinal_direction");
                if (dir != null) {
                    fixed.remove("minecraft:cardinal_direction");
                    fixed.putInt("direction", switch (dir) {
                        case "west" -> 1;
                        case "north" -> 2;
                        case "east" -> 3;
                        default -> 0;
                    });
                }
                yield BlockEntryUtil.build("minecraft:pink_petals", fixed.build());
            }
            case "minecraft:firefly_bush" -> BlockEntryUtil.build("minecraft:tall_grass", NbtMap.builder().putBoolean("upper_block_bit", true).build());
            case "minecraft:bush" -> BlockEntryUtil.build("minecraft:sweet_berry_bush", NbtMap.builder().putInt("growth", 0).build());
            case "minecraft:tall_dry_grass", "minecraft:short_dry_grass" -> BlockEntryUtil.build("minecraft:dead_fire_coral_fan", NbtMap.builder().putInt("coral_fan_direction", 0).build());
            case "minecraft:cactus_flower" -> BlockEntryUtil.build("minecraft:brain_coral_fan", NbtMap.builder().putInt("coral_fan_direction", 0).build());
            default -> entry;
        };
    }
}
