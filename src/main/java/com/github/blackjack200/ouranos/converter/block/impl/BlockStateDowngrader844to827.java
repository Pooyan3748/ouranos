package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader844to827 {
    public BlockEntry downgradeState(BlockEntry entry) {
        if (entry.name().endsWith("_shelf")) {
            // Shelves carry 3 shelf-only states (cardinal_direction/powered_bit/
            // powered_shelf_type) that no wood block has. Downgrade to the same-tree
            // wood block (or oak wood for bamboo/crimson/warped, which have no same-tree
            // wood in v827) with a FRESH canonical 1-state pillar_axis wrapper, keeping
            // the axis only if the shelf states already carry a pillar_axis value.
            final String wood = entry.name().replace("shelf", "wood");
            final String target = switch (wood) {
                case "minecraft:bamboo_wood", "minecraft:crimson_wood", "minecraft:warped_wood" ->
                        "minecraft:oak_wood";
                default -> wood;
            };
            final NbtMap shelfStates = entry.rawState().containsKey("states")
                    ? entry.rawState().getCompound("states") : NbtMap.EMPTY;
            final String axis = shelfStates.containsKey("pillar_axis")
                    ? shelfStates.getString("pillar_axis") : "y";
            final NbtMapBuilder woodStates = NbtMap.builder();
            woodStates.putString("pillar_axis", axis == null ? "y" : axis);
            return BlockEntryUtil.build(target,
                    NbtMap.builder().putString("name", target)
                            .putCompound("states", woodStates.build()).putInt("version", 18163713).build());
        } else if (entry.name().endsWith("copper_golem_statue")
                || entry.name().endsWith("exposed_copper_golem_statue")
                || entry.name().endsWith("oxidized_copper_golem_statue")
                || entry.name().endsWith("weathered_copper_golem_statue")
                || entry.name().endsWith("waxed_copper_golem_statue")
                || entry.name().endsWith("waxed_exposed_copper_golem_statue")
                || entry.name().endsWith("waxed_oxidized_copper_golem_statue")
                || entry.name().endsWith("waxed_weathered_copper_golem_statue")) {
            // v827 has no golem statues at all. The closest surviving stateless block that
            // shares the oxidation-tier name root is the base oxidation block itself
            // (e.g. copper_golem_statue -> copper_block); verified present in v827.
            // NOTE: NbtMap.EMPTY as the whole rawState does NOT resolve (hash input needs
            // the wrapped {name, states, version} form), so emit the exact v827 canonical
            // wrapper: name + empty states compound + version 18168865.
            String golem = entry.name().substring(0, entry.name().length() - "_golem_statue".length());
            final String target = switch (golem) {
                case "minecraft:copper" -> "minecraft:copper_block";
                case "minecraft:exposed_copper" -> "minecraft:exposed_copper";
                case "minecraft:oxidized_copper" -> "minecraft:oxidized_copper";
                case "minecraft:weathered_copper" -> "minecraft:weathered_copper";
                case "minecraft:waxed_copper" -> "minecraft:waxed_copper";
                case "minecraft:waxed_exposed_copper" -> "minecraft:waxed_exposed_copper";
                case "minecraft:waxed_oxidized_copper" -> "minecraft:waxed_oxidized_copper";
                case "minecraft:waxed_weathered_copper" -> "minecraft:waxed_weathered_copper";
                default -> "minecraft:iron_block";
            };
            return BlockEntryUtil.build(target,
                    NbtMap.builder().putString("name", target)
                            .putCompound("states", NbtMap.EMPTY).putInt("version", 18168865).build());
        } else if (entry.name().endsWith("_golem_statue")) {
            return BlockEntryUtil.build(entry.name().replace("_golem_statue", ""), NbtMap.EMPTY);
        } else if (entry.name().endsWith("lightning_rod")) {
            // v827 lightning_rod is 1-state (facing_direction only). v844+ adds powered_bit.
            // The v766 dictionary's LATEST hash for the rod is computed from the ALLAY-
            // UPGRADED form (which re-adds powered_bit=false), so emit exactly that form:
            // keep facing_direction, force powered_bit=false. Verified by hash probe:
            // this hashes to the v766 latest hash 1504023697.
            final NbtMap states = entry.rawState().containsKey("states")
                    ? entry.rawState().getCompound("states") : NbtMap.EMPTY;
            final int facing = states.containsKey("facing_direction") ? states.getInt("facing_direction") : 0;
            final NbtMapBuilder fixed = NbtMap.builder();
            fixed.putInt("facing_direction", facing);
            fixed.putBoolean("powered_bit", false);
            return BlockEntryUtil.build("minecraft:lightning_rod",
                    NbtMap.builder().putString("name", "minecraft:lightning_rod")
                            .putCompound("states", fixed.build()).putInt("version", 1504023697).build());
        } else if (entry.name().endsWith("copper_bars")) {
            // v827 iron_bars is stateless (states={}, version=18168865), so collapse the
            // 4-state connection schema to the exact v827 canonical wrapper.
            return BlockEntryUtil.build("minecraft:iron_bars",
                    NbtMap.builder().putString("name", "minecraft:iron_bars")
                            .putCompound("states", NbtMap.EMPTY).putInt("version", 18168865).build());
        } else if (entry.name().equals("minecraft:copper_torch")) {
            return BlockEntryUtil.build("minecraft:torch", entry.rawState());
        } else if (entry.name().endsWith("copper_lantern")) {
            return BlockEntryUtil.build("minecraft:lantern", entry.rawState());
        } else if (entry.name().equals("minecraft:iron_chain")) {
            // Allay renames chain->iron_chain when computing LATEST hashes, and the hash
            // input uses the passed name (computeBlockStateHash puts the ARGUMENT name into
            // the hashed map), so iron_chain+states hashes to the v766 iron_chain LATEST
            // hash and resolves. Just rename; entry.rawState() is the iron_chain wrapper.
            return BlockEntryUtil.build("minecraft:iron_chain", entry.rawState());
        } else if (entry.name().endsWith("copper_chain")) {
            // Copper chains don't exist in v827; the closest surviving block that shares the
            // 1-state pillar_axis schema is iron_chain (see above), so rename to it.
            return BlockEntryUtil.build("minecraft:iron_chain", entry.rawState());
        } else if (entry.name().endsWith("copper_chest")) {
            return BlockEntryUtil.build("minecraft:chest", entry.rawState());
        } else if (entry.name().endsWith("copper_door") || entry.name().endsWith("exposed_copper_door")
                || entry.name().endsWith("oxidized_copper_door") || entry.name().endsWith("weathered_copper_door")
                || entry.name().endsWith("waxed_copper_door") || entry.name().endsWith("waxed_exposed_copper_door")
                || entry.name().endsWith("waxed_oxidized_copper_door") || entry.name().endsWith("waxed_weathered_copper_door")) {
            // Oxidized copper door, waxed copper door and friends are 1.26.10+ variants that don't
            // exist in v827. Only the unoxidized/unwaxed copper_door survives further downgrade
            // (v776to766 style int-direction targets need a door that exists there).
            return BlockEntryUtil.build("minecraft:copper_door", entry.rawState());
        }

        return entry;
    }
}
