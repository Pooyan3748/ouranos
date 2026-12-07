package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader2168to1001 {
    public BlockEntry downgradeState(BlockEntry entry) {
        final String name = entry.name();

        // 1.26.40 added the poplar wood family, a full wood set with the same state schemas as
        // the existing dark_oak set. Map each variant onto its dark_oak counterpart, preserving
        // state where schemas match and collapsing shelf/wall (no wood wall/shelf exist pre-1.26).
        if (name.contains("poplar")) {
            return downgradePoplar(entry);
        }

        if (name.equals("minecraft:straw_bed")) {
            return downgradeStrawBed(entry);
        }

        return entry;
    }

    private static BlockEntry downgradePoplar(BlockEntry entry) {
        final String name = entry.name();
        String block = name.substring("minecraft:".length());
        String target;

        if (block.startsWith("orange_poplar_leaves") || block.startsWith("red_poplar_leaves")
                || block.startsWith("yellow_poplar_leaves")) {
            target = "dark_oak_leaves";
            return BlockEntryUtil.build("minecraft:" + target, entry.rawState());
        }

        if (block.startsWith("stripped_poplar_")) {
            String suffix = block.substring("stripped_poplar_".length());
            target = "stripped_dark_oak_" + suffix;
            return BlockEntryUtil.build("minecraft:" + target, entry.rawState());
        }

        String suffix = block.substring("poplar".length());
        suffix = suffix.startsWith("_") ? suffix.substring(1) : suffix;
        switch (suffix) {
            case "log" -> target = "dark_oak_log";
            case "wood" -> target = "dark_oak_wood";
            case "planks" -> target = "dark_oak_planks";
            case "sapling" -> target = "dark_oak_sapling";
            case "button" -> target = "dark_oak_button";
            case "pressure_plate" -> target = "dark_oak_pressure_plate";
            case "fence" -> target = "dark_oak_fence";
            case "fence_gate" -> target = "dark_oak_fence_gate";
            case "trapdoor" -> target = "dark_oak_trapdoor";
            case "door" -> target = "dark_oak_door";
            case "stairs" -> target = "dark_oak_stairs";
            case "slab" -> target = "dark_oak_slab";
            case "double_slab" -> target = "dark_oak_double_slab";
            case "standing_sign" -> target = "darkoak_standing_sign";
            case "wall_sign" -> target = "darkoak_wall_sign";
            case "hanging_sign" -> target = "dark_oak_hanging_sign";
            // Shelf carries shelf-only states (powered_shelf_type/powered_bit) that don't exist
            // on any dark_oak target; map to a plain block with no state.
            case "shelf" -> {
                return BlockEntryUtil.build("minecraft:dark_oak_planks", NbtMap.EMPTY);
            }
            default -> target = "dark_oak_planks";
        }

        return BlockEntryUtil.build("minecraft:" + target, entry.rawState());
    }

    private static BlockEntry downgradeStrawBed(BlockEntry entry) {
        // The raw state is the wrapped {name, states, version} form; operate on the inner
        // "states" compound. Bed in the target versions uses an int "direction" (south=0,
        // west=1, north=2, east=3) instead of straw_bed's "minecraft:cardinal_direction" string.
        final NbtMapBuilder builder = entry.rawState().getCompound("states").toBuilder();
        final String dir = entry.rawState().getCompound("states").getString("minecraft:cardinal_direction");
        builder.putInt("direction", switch (dir == null ? "" : dir) {
            case "west" -> 1;
            case "north" -> 2;
            case "east" -> 3;
            default -> 0;
        });
        builder.remove("minecraft:cardinal_direction");
        return BlockEntryUtil.build("minecraft:bed", builder.build());
    }
}
