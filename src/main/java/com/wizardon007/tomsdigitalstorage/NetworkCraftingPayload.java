package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.menu.StorageTerminalMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public record NetworkCraftingPayload(
    int action,
    ItemStack targetOutput,
    int requestedAmount,
    List<CraftablePatternData> patterns,
    List<ActiveJobData> activeJobs
) implements CustomPacketPayload {

    public static final int ACTION_REQUEST_SYNC = 0;
    public static final int ACTION_START_CRAFT = 1;
    public static final int ACTION_SYNC_RESPONSE = 2;
    public static final int ACTION_CANCEL_JOB = 3;
    public static final int ACTION_CANCEL_ALL = 4;

    public record ActiveJobData(ItemStack output, int totalItems, int batchesRemaining, int statusCode) {
        public static final StreamCodec<RegistryFriendlyByteBuf, ActiveJobData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, ActiveJobData::output,
            ByteBufCodecs.VAR_INT, ActiveJobData::totalItems,
            ByteBufCodecs.VAR_INT, ActiveJobData::batchesRemaining,
            ByteBufCodecs.VAR_INT, ActiveJobData::statusCode,
            ActiveJobData::new
        );
    }

    public record CraftablePatternData(ItemStack output, List<ItemStack> inputs, boolean processing) {
        public static final StreamCodec<RegistryFriendlyByteBuf, CraftablePatternData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, CraftablePatternData::output,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CraftablePatternData::inputs,
            ByteBufCodecs.BOOL, CraftablePatternData::processing,
            CraftablePatternData::new
        );
    }

    public static final Type<NetworkCraftingPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "network_crafting"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkCraftingPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, NetworkCraftingPayload::action,
        ItemStack.OPTIONAL_STREAM_CODEC, NetworkCraftingPayload::targetOutput,
        ByteBufCodecs.VAR_INT, NetworkCraftingPayload::requestedAmount,
        CraftablePatternData.STREAM_CODEC.apply(ByteBufCodecs.list(256)), NetworkCraftingPayload::patterns,
        ActiveJobData.STREAM_CODEC.apply(ByteBufCodecs.list(256)), NetworkCraftingPayload::activeJobs,
        NetworkCraftingPayload::new
    );

    public static void requestSync() {
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_REQUEST_SYNC, ItemStack.EMPTY, 0, List.of(), List.of()));
    }

    public static void requestCraft(ItemStack output, int amount) {
        if (output.isEmpty() || amount <= 0) return;
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_START_CRAFT, output.copyWithCount(1), amount, List.of(), List.of()));
    }

    public static void requestCancelJob(ItemStack output) {
        if (output.isEmpty()) return;
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_CANCEL_JOB, output.copyWithCount(1), 0, List.of(), List.of()));
    }

    public static void requestCancelAll() {
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_CANCEL_ALL, ItemStack.EMPTY, 0, List.of(), List.of()));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(NetworkCraftingPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof StorageTerminalMenu menu)) return;
            if (!(player.level() instanceof ServerLevel serverLevel)) return;

            BlockPos terminalPos = getTerminalPos(menu);
            if (terminalPos == null) return;

            List<ProcessorBlockEntity> processors = getConnectedProcessors(serverLevel, terminalPos);

            if (payload.action == ACTION_START_CRAFT && !payload.targetOutput.isEmpty() && payload.requestedAmount > 0) {
                dispatchCraftJob(serverLevel, player, processors, payload.targetOutput, payload.requestedAmount);
            } else if (payload.action == ACTION_CANCEL_JOB && !payload.targetOutput.isEmpty()) {
                for (ProcessorBlockEntity proc : processors) {
                    if (proc.cancelMatchingJob(payload.targetOutput)) {
                        break;
                    }
                }
            } else if (payload.action == ACTION_CANCEL_ALL) {
                for (ProcessorBlockEntity proc : processors) {
                    proc.clearAllJobs();
                }
            }

            List<CraftablePatternData> snapshot = collectPatterns(processors);
            List<ActiveJobData> jobSnapshot = collectActiveJobs(processors);
            player.connection.send(new NetworkCraftingPayload(ACTION_SYNC_RESPONSE, ItemStack.EMPTY, 0, snapshot, jobSnapshot));
        });
    }

    public static void handleClient(NetworkCraftingPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (payload.action == ACTION_SYNC_RESPONSE) {
                TomsTerminalCraftingOverlay.updateNetworkData(payload.patterns, payload.activeJobs);
            }
        });
    }

    private static BlockPos getTerminalPos(StorageTerminalMenu menu) {
        try {
            var field = StorageTerminalMenu.class.getDeclaredField("te");
            field.setAccessible(true);
            if (field.get(menu) instanceof StorageTerminalBlockEntity te) {
                return te.getBlockPos();
            }
        } catch (ReflectiveOperationException ignored) {}
        return null;
    }

    private static List<ProcessorBlockEntity> getConnectedProcessors(ServerLevel serverLevel, BlockPos origin) {
        List<ProcessorBlockEntity> list = new ArrayList<>();
        for (BlockPos pos : StorageNetworkHelper.getAllConnectedPositions(serverLevel, origin)) {
            if (serverLevel.getBlockEntity(pos) instanceof ProcessorBlockEntity proc && proc.isOnline()) {
                list.add(proc);
            }
        }
        return list;
    }

    private static List<ActiveJobData> collectActiveJobs(List<ProcessorBlockEntity> processors) {
        List<ActiveJobData> merged = new ArrayList<>();
        for (ProcessorBlockEntity proc : processors) {
            for (ProcessorBlockEntity.ActiveJobSnapshot snap : proc.getActiveJobSnapshots()) {
                int items = Math.max(1, snap.output().getCount()) * snap.batchesRemaining();
                boolean found = false;
                for (int i = 0; i < merged.size(); i++) {
                    ActiveJobData existing = merged.get(i);
                    if (ItemStack.isSameItemSameComponents(existing.output(), snap.output())) {
                        int combinedStatus = (existing.statusCode() == ProcessorBlockEntity.STATUS_CRAFTING || snap.statusCode() == ProcessorBlockEntity.STATUS_CRAFTING)
                            ? ProcessorBlockEntity.STATUS_CRAFTING
                            : Math.max(existing.statusCode(), snap.statusCode());
                        merged.set(i, new ActiveJobData(
                            existing.output(),
                            existing.totalItems() + items,
                            existing.batchesRemaining() + snap.batchesRemaining(),
                            combinedStatus
                        ));
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    merged.add(new ActiveJobData(snap.output().copyWithCount(1), items, snap.batchesRemaining(), snap.statusCode()));
                }
            }
        }
        return merged;
    }

    private static List<CraftablePatternData> collectPatterns(List<ProcessorBlockEntity> processors) {
        List<CraftablePatternData> result = new ArrayList<>();
        for (ProcessorBlockEntity proc : processors) {
            if (!proc.isEnabled()) continue;
            for (PunchCardData card : proc.getEncodedCards()) {
                if (!card.isEncoded() || card.output().isEmpty()) continue;
                boolean exists = false;
                for (CraftablePatternData existing : result) {
                    if (ItemStack.isSameItemSameComponents(existing.output(), card.output())) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    List<ItemStack> nonEmptyInputs = new ArrayList<>();
                    for (ItemStack in : card.inputs()) {
                        if (!in.isEmpty()) nonEmptyInputs.add(in.copy());
                    }
                    result.add(new CraftablePatternData(card.output().copy(), nonEmptyInputs, card.processing()));
                }
            }
        }
        return result;
    }

    private static ProcessorBlockEntity findBestProcessorFor(List<ProcessorBlockEntity> processors, ItemStack output) {
        ProcessorBlockEntity bestProc = null;
        int lowestQueue = Integer.MAX_VALUE;
        for (ProcessorBlockEntity proc : processors) {
            if (!proc.isEnabled()) continue;
            for (PunchCardData card : proc.getEncodedCards()) {
                if (card.isEncoded() && ItemStack.isSameItemSameComponents(card.output(), output)) {
                    int q = proc.getQueuedBatchCount();
                    if (q < lowestQueue) {
                        lowestQueue = q;
                        bestProc = proc;
                    }
                }
            }
        }
        return bestProc;
    }

    private static PunchCardData findCardOnProcessor(ProcessorBlockEntity proc, ItemStack output) {
        for (PunchCardData card : proc.getEncodedCards()) {
            if (card.isEncoded() && ItemStack.isSameItemSameComponents(card.output(), output)) {
                return card;
            }
        }
        return null;
    }

    private static void dispatchCraftJob(ServerLevel serverLevel, ServerPlayer player, List<ProcessorBlockEntity> processors, ItemStack target, int requestedAmount) {
        List<CraftablePatternData> allPatterns = collectPatterns(processors);
        CraftablePatternData rootPattern = null;
        for (CraftablePatternData p : allPatterns) {
            if (ItemStack.isSameItemSameComponents(p.output(), target)) {
                rootPattern = p;
                break;
            }
        }

        if (rootPattern == null || processors.isEmpty()) {
            player.sendSystemMessage(
                Component.literal("[Digital Storage] No enabled Processor found with a Punch Card for ")
                    .append(target.getHoverName())
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }

        int yieldPerBatch = Math.max(1, rootPattern.output().getCount());
        int batches = (int) Math.ceil((double) requestedAmount / yieldPerBatch);
        int totalOutput = batches * yieldPerBatch;

        ProcessorBlockEntity probeProc = processors.get(0);
        CraftingPlanHelper.CraftPlan plan = CraftingPlanHelper.computePlan(
            rootPattern,
            batches,
            allPatterns,
            stack -> probeProc.countAvailableInNetwork(serverLevel, stack)
        );

        if (!plan.canCraft()) {
            player.sendSystemMessage(
                Component.literal("[Digital Storage] Missing base ingredients to craft ")
                    .append(Component.literal(totalOutput + "x ").withStyle(ChatFormatting.WHITE))
                    .append(rootPattern.output().getHoverName())
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }

        int subCraftCount = 0;
        for (CraftingPlanHelper.CraftStep step : plan.steps()) {
            ProcessorBlockEntity proc = findBestProcessorFor(processors, step.pattern().output());
            PunchCardData card = proc != null ? findCardOnProcessor(proc, step.pattern().output()) : null;
            if (proc == null || card == null) {
                player.sendSystemMessage(
                    Component.literal("[Digital Storage] Missing enabled Processor for sub-craft: ")
                        .append(step.pattern().output().getHoverName())
                        .withStyle(ChatFormatting.RED)
                );
                return;
            }
            if (step.isSubCraft()) {
                proc.queueCraft(card, step.batches());
            } else {
                proc.queueCraft(card, step.batches(), player.getUUID(), totalOutput);
            }
            if (step.isSubCraft()) subCraftCount++;
        }

        Component msg = Component.literal("[Digital Storage] Queued ")
            .append(Component.literal(totalOutput + "x ").withStyle(ChatFormatting.AQUA))
            .append(rootPattern.output().getHoverName())
            .append(Component.literal(" (" + batches + " batch" + (batches == 1 ? "" : "es") + ")").withStyle(ChatFormatting.GRAY));
        if (subCraftCount > 0) {
            msg = msg.copy().append(
                Component.literal(" + " + subCraftCount + " sub-craft" + (subCraftCount == 1 ? "" : "s")).withStyle(ChatFormatting.YELLOW)
            );
        }
        player.sendSystemMessage(msg.copy().withStyle(ChatFormatting.GREEN), true);
    }
}
