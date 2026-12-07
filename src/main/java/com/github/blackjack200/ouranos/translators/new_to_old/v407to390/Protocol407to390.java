package com.github.blackjack200.ouranos.translators.new_to_old.v407to390;

import com.github.blackjack200.ouranos.base.ProtocolToProtocol;
import com.github.blackjack200.ouranos.session.OuranosSession;
import com.github.blackjack200.ouranos.translators.new_to_old.v407to390.storage.ClientAuthInventoryStorage;
import org.cloudburstmc.protocol.bedrock.data.inventory.*;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequest;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequestSlotData;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ItemStackRequestAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.PlaceAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.SwapAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.TakeAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackResponse;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.response.ItemStackResponseStatus;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryActionData;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventorySource;
import org.cloudburstmc.protocol.bedrock.packet.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.DestroyAction;

public class Protocol407to390 extends ProtocolToProtocol {
    @Override
    public void init(OuranosSession session) {
        session.put(new ClientAuthInventoryStorage(session));
    }

    @Override
    protected void registerProtocol() {
        this.registerClientbound(CreativeContentPacket.class, wrapped -> {
            final CreativeContentPacket packet = (CreativeContentPacket) wrapped.getPacket();

            final InventoryContentPacket newPacket = new InventoryContentPacket();
            newPacket.setContainerId(ContainerId.CREATIVE);
            newPacket.setContents(packet.getContents().stream().map(CreativeItemData::getItem).filter(i -> i.getDefinition().getVersion().equals(ItemVersion.LEGACY)).collect(Collectors.toList()));
            wrapped.setPacket(newPacket);
        });

        this.registerClientbound(InventoryContentPacket.class, wrapped -> {
            final InventoryContentPacket packet = (InventoryContentPacket) wrapped.getPacket();
            if (wrapped.session().isServerAuthoritativeInventories()) {
                wrapped.session().get(ClientAuthInventoryStorage.class).getInventories().put(packet.getContainerId(), new ArrayList<>(packet.getContents()));
            }
        });

        this.registerClientbound(InventorySlotPacket.class, wrapped -> {
            final InventorySlotPacket packet = (InventorySlotPacket) wrapped.getPacket();
            final OuranosSession session = wrapped.session();
            final ClientAuthInventoryStorage storage = session.get(ClientAuthInventoryStorage.class);
            if (session.isServerAuthoritativeInventories()) {
                storage.getInventories().putIfAbsent(packet.getContainerId(), new ArrayList<>());
                final List<ItemData> inv = storage.getInventories().get(packet.getContainerId());
                while (inv.size() <= packet.getSlot()) {
                    inv.add(ItemData.AIR);
                }
                inv.set(packet.getSlot(), packet.getItem());
            }
        });

        this.registerClientbound(MobEquipmentPacket.class, wrapped -> {
            final MobEquipmentPacket packet = (MobEquipmentPacket) wrapped.getPacket();
            final OuranosSession session = wrapped.session();
            final ClientAuthInventoryStorage storage = session.get(ClientAuthInventoryStorage.class);
            if (session.isServerAuthoritativeInventories()) {
                storage.getInventories().putIfAbsent(packet.getContainerId(), new ArrayList<>());
                final List<ItemData> inv = storage.getInventories().get(packet.getContainerId());
                while (inv.size() < packet.getInventorySlot()) {
                    inv.add(ItemData.AIR);
                }
                inv.set(packet.getInventorySlot(), packet.getItem());
            }
        });

        this.registerClientbound(ItemStackResponsePacket.class, wrapped -> {
            final ItemStackResponsePacket packet = (ItemStackResponsePacket) wrapped.getPacket();
            final OuranosSession session = wrapped.session();
            final ClientAuthInventoryStorage storage = session.get(ClientAuthInventoryStorage.class);
            if (!session.isServerAuthoritativeInventories()) { // Not possible but check for it anyway.
                return;
            }

            for (final ItemStackResponse entry : packet.getEntries()) {
                var xa = storage.getStackResponses().get(entry.getRequestId());
                storage.getStackResponses().remove(entry.getRequestId());
                if (entry.getResult() == ItemStackResponseStatus.OK) {
                    if (xa != null) {
                        xa.accept(entry.getContainers());
                    }
                    for (var slot : entry.getContainers()) {
                        var id = parseContainerId(slot.getContainerName().getContainer());
                        var container = storage.getInventories().get(id);
                        if (container != null) {
                            for (var item : slot.getItems()) {
                                container.set(item.getSlot(), container.get(item.getSlot()).toBuilder().count(item.getCount()).damage(item.getDurabilityCorrection()).usingNetId(true).netId(item.getStackNetworkId()).build());
                            }
                        }
                    }
                } else {
                    storage.getInventories().forEach((containerId, contents) -> {
                        var pp = new InventoryContentPacket();
                        pp.setContainerId(containerId);
                        pp.setContents(contents);
                        session.sendUpstreamPacket(pp);
                    });
                    wrapped.cancel();
                }
            }
        });

        this.registerServerbound(InventoryTransactionPacket.class, wrapped -> {
            final ClientAuthInventoryStorage storage = wrapped.session().get(ClientAuthInventoryStorage.class);

            final InventoryTransactionPacket packet = (InventoryTransactionPacket) wrapped.getPacket();
            final List<InventoryActionData> actions = packet.getActions();

            if (actions.size() == 1) {
                // Single-action transactions: drop, destroy, or simple pick-up.
                // Convert to the appropriate ItemStackRequestAction.
                final InventoryActionData a = actions.get(0);
                final ContainerSlotType slotType = parseContainerId(a.getSource().getContainerId());

                if (a.getSource().getType() == InventorySource.Type.WORLD_INTERACTION) {
                    // World interaction (break block): convert to DestroyAction
                    final ItemStackRequestPacket stackPacket = new ItemStackRequestPacket();
                    stackPacket.getRequests().add(new ItemStackRequest(0, new ItemStackRequestAction[]{
                            new DestroyAction(
                                    1,
                                    new ItemStackRequestSlotData(slotType, a.getSlot(), a.getFromItem().getNetId(), new FullContainerName(slotType, 0))
                            )
                    }, new String[]{}));
                    wrapped.setPacket(stackPacket);
                }
                // Other single-action cases: pass through as-is for now.
                return;
            }

            if (actions.size() != 2) {
                // Multi-action transactions (3+) are rare; pass through.
                return;
            }

            var a = actions.get(0);
            var b = actions.get(1);

            final ItemStackRequestPacket stackPacket = new ItemStackRequestPacket();
            final ContainerSlotType slotType = parseContainerId(a.getSource().getContainerId());
            final ContainerSlotType otherSlotType = parseContainerId(b.getSource().getContainerId());

            if (a.getSource().getType() == InventorySource.Type.CONTAINER && b.getSource().getType() == InventorySource.Type.CONTAINER) {
                return;
            }

            // Null-check inventory access — if container not yet cached, skip.
            var sourceInv = storage.getInventories().get(a.getSource().getContainerId());
            var destInv = storage.getInventories().get(b.getSource().getContainerId());
            if (sourceInv == null || destInv == null) {
                return;
            }
            if (a.getSlot() >= sourceInv.size() || b.getSlot() >= destInv.size()) {
                return;
            }

            var source = sourceInv.get(a.getSlot());
            var destination = destInv.get(b.getSlot());
            if (source == null || destination == null) {
                return;
            }

            if (!source.isNull()) {
                var count = Math.abs(source.getCount() - a.getToItem().getCount());
                if (destination.isNull()) {
                    stackPacket.getRequests().add(new ItemStackRequest(0, new ItemStackRequestAction[]{
                            new TakeAction(
                                    count,
                                    new ItemStackRequestSlotData(slotType, a.getSlot(), source.getNetId(), new FullContainerName(slotType, 0)),
                                    new ItemStackRequestSlotData(otherSlotType, b.getSlot(), destination.getNetId(), new FullContainerName(otherSlotType, 0))
                            )
                    }, new String[]{}));
                    storage.getStackResponses().put(0, (slots) -> {
                        var src = storage.getInventories().get(a.getSource().getContainerId());
                        var dst = storage.getInventories().get(b.getSource().getContainerId());
                        if (src != null && a.getSlot() < src.size()) {
                            src.set(a.getSlot(), source.toBuilder().count(source.getCount() - count).build());
                        }
                        if (dst != null && b.getSlot() < dst.size()) {
                            dst.set(b.getSlot(), source.toBuilder().count(count).build());
                        }
                    });
                } else {
                    stackPacket.getRequests().add(new ItemStackRequest(1, new ItemStackRequestAction[]{
                            new PlaceAction(
                                    count,
                                    new ItemStackRequestSlotData(slotType, a.getSlot(), source.getNetId(), new FullContainerName(slotType, 0)),
                                    new ItemStackRequestSlotData(otherSlotType, b.getSlot(), destination.getNetId(), new FullContainerName(otherSlotType, 0))
                            )
                    }, new String[]{}));
                    storage.getStackResponses().put(1, (slots) -> {
                        var src = storage.getInventories().get(a.getSource().getContainerId());
                        var dst = storage.getInventories().get(b.getSource().getContainerId());
                        if (src != null && a.getSlot() < src.size()) {
                            src.set(a.getSlot(), source.toBuilder().count(source.getCount() - count).build());
                        }
                        if (dst != null && b.getSlot() < dst.size()) {
                            dst.set(b.getSlot(), destination.toBuilder().count(destination.getCount() + count).build());
                        }
                    });
                }
            } else {
                stackPacket.getRequests().add(new ItemStackRequest(2, new ItemStackRequestAction[]{
                        new SwapAction(
                                new ItemStackRequestSlotData(slotType, a.getSlot(), source.getNetId(), new FullContainerName(slotType, 0)),
                                new ItemStackRequestSlotData(otherSlotType, b.getSlot(), destination.getNetId(), new FullContainerName(otherSlotType, 0))
                        )
                }, new String[]{}));
                storage.getStackResponses().put(2, (slots) -> {
                    var src = storage.getInventories().get(a.getSource().getContainerId());
                    var dst = storage.getInventories().get(b.getSource().getContainerId());
                    if (src != null && a.getSlot() < src.size()) {
                        src.set(a.getSlot(), destination);
                    }
                    if (dst != null && b.getSlot() < dst.size()) {
                        dst.set(b.getSlot(), source);
                    }
                });
            }

            wrapped.setPacket(stackPacket);
        });
    }

    private static ContainerSlotType parseContainerId(int containerId) {
        return switch (containerId) {
            case ContainerId.INVENTORY -> ContainerSlotType.INVENTORY;
            case ContainerId.HOTBAR -> ContainerSlotType.HOTBAR;
            case ContainerId.ARMOR -> ContainerSlotType.ARMOR;
            case ContainerId.OFFHAND -> ContainerSlotType.OFFHAND;
            case ContainerId.UI -> ContainerSlotType.CURSOR;
            case ContainerId.BEACON -> ContainerSlotType.BEACON_PAYMENT;
            case ContainerId.ENCHANT_INPUT -> ContainerSlotType.ENCHANTING_INPUT;
            case ContainerId.ENCHANT_OUTPUT -> ContainerSlotType.ENCHANTING_MATERIAL;
            case ContainerId.ENCHANT_MATERIAL -> ContainerSlotType.ENCHANTING_MATERIAL;
            case ContainerId.ANVIL_RESULT -> ContainerSlotType.ANVIL_RESULT;
            case ContainerId.ANVIL_MATERIAL -> ContainerSlotType.ANVIL_MATERIAL;
            case ContainerId.ANVIL_OUTPUT -> ContainerSlotType.ANVIL_INPUT;
            case ContainerId.CRAFTING_ADD_INGREDIENT, ContainerId.CRAFTING_REMOVE_INGREDIENT,
                 ContainerId.CRAFTING_USE_INGREDIENT -> ContainerSlotType.CRAFTING_INPUT;
            case ContainerId.CRAFTING_RESULT -> ContainerSlotType.CRAFTING_OUTPUT;
            case ContainerId.TRADING_INPUT_1 -> ContainerSlotType.TRADE_INGREDIENT_1;
            case ContainerId.TRADING_INPUT_2 -> ContainerSlotType.TRADE_INGREDIENT_2;
            case ContainerId.TRADING_USE_INPUTS -> ContainerSlotType.TRADE_INGREDIENT_1;
            case ContainerId.TRADING_OUTPUT -> ContainerSlotType.TRADE_RESULT;
            default -> ContainerSlotType.UNKNOWN;
        };
    }

    private static int parseContainerId(ContainerSlotType containerId) {
        return switch (containerId) {
            case UNKNOWN -> ContainerId.NONE;
            case INVENTORY, HOTBAR, HOTBAR_AND_INVENTORY -> ContainerId.INVENTORY;
            case ARMOR -> ContainerId.ARMOR;
            case OFFHAND -> ContainerId.OFFHAND;
            case CURSOR -> ContainerId.UI;
            case BEACON_PAYMENT -> ContainerId.BEACON;
            case ENCHANTING_INPUT -> ContainerId.ENCHANT_INPUT;
            case ENCHANTING_MATERIAL -> ContainerId.ENCHANT_OUTPUT;
            case ANVIL_INPUT -> ContainerId.ANVIL_OUTPUT;
            case ANVIL_MATERIAL -> ContainerId.ANVIL_MATERIAL;
            case ANVIL_RESULT -> ContainerId.ANVIL_RESULT;
            case CRAFTING_INPUT -> ContainerId.CRAFTING_ADD_INGREDIENT;
            case CRAFTING_OUTPUT -> ContainerId.CRAFTING_RESULT;
            case TRADE_INGREDIENT_1, TRADE_INGREDIENT_2 -> ContainerId.TRADING_USE_INPUTS;
            case TRADE_RESULT -> ContainerId.TRADING_OUTPUT;
            default -> ContainerId.NONE;
        };
    }
}
