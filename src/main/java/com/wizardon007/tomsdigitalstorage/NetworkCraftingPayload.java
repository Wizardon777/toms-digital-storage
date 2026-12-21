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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public record NetworkCraftingPayload(
    int action,
    ItemStack targetOutput,
    FluidStack targetFluid,
    int requestedAmount,
    List<CraftablePatternData> patterns,
    List<ActiveJobData> activeJobs
) implements CustomPacketPayload {

    public static final int ACTION_REQUEST_SYNC = 0;
    public static final int ACTION_START_CRAFT = 1;
    public static final int ACTION_SYNC_RESPONSE = 2;
    public static final int ACTION_CANCEL_JOB = 3;
    public static final int ACTION_CANCEL_ALL = 4;

    public record ActiveJobData(ItemStack output, FluidStack fluidOutput, int totalItems, int batchesRemaining, int statusCode, int progressPermille) {
        public static final StreamCodec<RegistryFriendlyByteBuf, ActiveJobData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, ActiveJobData::output,
            FluidStack.OPTIONAL_STREAM_CODEC, ActiveJobData::fluidOutput,
            ByteBufCodecs.VAR_INT, ActiveJobData::totalItems,
            ByteBufCodecs.VAR_INT, ActiveJobData::batchesRemaining,
            ByteBufCodecs.VAR_INT, ActiveJobData::statusCode,
            ByteBufCodecs.VAR_INT, ActiveJobData::progressPermille,
            ActiveJobData::new
        );
    }

    public record MatterRequirementData(
        String matterId,
        String matterName,
        int colorRgb,
        long requiredPerItem,
        long availableInNetwork
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MatterRequirementData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, MatterRequirementData::matterId,
            ByteBufCodecs.STRING_UTF8, MatterRequirementData::matterName,
            ByteBufCodecs.INT, MatterRequirementData::colorRgb,
            ByteBufCodecs.VAR_LONG, MatterRequirementData::requiredPerItem,
            ByteBufCodecs.VAR_LONG, MatterRequirementData::availableInNetwork,
            MatterRequirementData::new
        );
    }

    public record CraftablePatternData(
        ItemStack output,
        List<ItemStack> inputs,
        FluidStack fluidOutput,
        List<FluidStack> fluidInputs,
        ChemicalAmount chemicalOutput,
        List<ChemicalAmount> chemicalInputs,
        List<MatterRequirementData> matterRequirements,
        boolean processing,
        boolean allowTagSubstitution
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, CraftablePatternData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, CraftablePatternData::output,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CraftablePatternData::inputs,
            FluidStack.OPTIONAL_STREAM_CODEC, CraftablePatternData::fluidOutput,
            FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CraftablePatternData::fluidInputs,
            ChemicalAmount.STREAM_CODEC, CraftablePatternData::chemicalOutput,
            ChemicalAmount.STREAM_CODEC.apply(ByteBufCodecs.list()), CraftablePatternData::chemicalInputs,
            MatterRequirementData.STREAM_CODEC.apply(ByteBufCodecs.list()), CraftablePatternData::matterRequirements,
            ByteBufCodecs.BOOL, CraftablePatternData::processing,
            ByteBufCodecs.BOOL, CraftablePatternData::allowTagSubstitution,
            CraftablePatternData::new
        );

        public CraftablePatternData(ItemStack output, List<ItemStack> inputs, FluidStack fluidOutput, List<FluidStack> fluidInputs, ChemicalAmount chemicalOutput, List<ChemicalAmount> chemicalInputs, boolean processing, boolean allowTagSubstitution) { this(output, inputs, fluidOutput, fluidInputs, chemicalOutput, chemicalInputs, List.of(), processing, allowTagSubstitution); }
        public CraftablePatternData(ItemStack output, List<ItemStack> inputs, FluidStack fluidOutput, List<FluidStack> fluidInputs, boolean processing, boolean allowTagSubstitution) { this(output, inputs, fluidOutput, fluidInputs, ChemicalAmount.EMPTY, List.of(), List.of(), processing, allowTagSubstitution); }
        public CraftablePatternData(ItemStack output, List<ItemStack> inputs, FluidStack fluidOutput, List<FluidStack> fluidInputs, boolean processing) { this(output, inputs, fluidOutput, fluidInputs, ChemicalAmount.EMPTY, List.of(), List.of(), processing, false); }
        public boolean isReplicationPattern() { return !output.isEmpty() && !matterRequirements.isEmpty(); }
        public boolean isChemicalPattern() { return output.isEmpty() && fluidOutput.isEmpty() && !chemicalOutput.isEmpty(); }
        public boolean isFluidPattern() {
            return output.isEmpty() && !fluidOutput.isEmpty();
        }
    }

    public static final Type<NetworkCraftingPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "network_crafting"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkCraftingPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, NetworkCraftingPayload::action,
        ItemStack.OPTIONAL_STREAM_CODEC, NetworkCraftingPayload::targetOutput,
        FluidStack.OPTIONAL_STREAM_CODEC, NetworkCraftingPayload::targetFluid,
        ByteBufCodecs.VAR_INT, NetworkCraftingPayload::requestedAmount,
        CraftablePatternData.STREAM_CODEC.apply(ByteBufCodecs.list(256)), NetworkCraftingPayload::patterns,
        ActiveJobData.STREAM_CODEC.apply(ByteBufCodecs.list(256)), NetworkCraftingPayload::activeJobs,
        NetworkCraftingPayload::new
    );

    public static void requestSync() {
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_REQUEST_SYNC, ItemStack.EMPTY, FluidStack.EMPTY, 0, List.of(), List.of()));
    }

    public static void requestCraft(ItemStack output, int amount) {
        if (output.isEmpty() || amount <= 0) return;
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_START_CRAFT, output.copyWithCount(1), FluidStack.EMPTY, amount, List.of(), List.of()));
    }

    public static void requestFluidCraft(FluidStack fluidOutput, int batches) { if (!fluidOutput.isEmpty() && batches > 0) ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_START_CRAFT, ItemStack.EMPTY, fluidOutput.copyWithAmount(1), batches, List.of(), List.of())); }
    public static void requestChemicalCraft(ChemicalAmount cOut, int batches) { if (cOut != null && !cOut.isEmpty() && batches > 0) ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_START_CRAFT, ItemStack.EMPTY, FluidStack.EMPTY, batches, List.of(new CraftablePatternData(ItemStack.EMPTY, List.of(), FluidStack.EMPTY, List.of(), cOut.copyWithAmount(1L), List.of(), true, false)), List.of())); }

    public static void requestCancelJob(ItemStack output) {
        if (output.isEmpty()) return;
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_CANCEL_JOB, output.copyWithCount(1), FluidStack.EMPTY, 0, List.of(), List.of()));
    }

    public static void requestCancelFluidJob(FluidStack fluidOutput) {
        if (fluidOutput.isEmpty()) return;
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_CANCEL_JOB, ItemStack.EMPTY, fluidOutput.copyWithAmount(1), 0, List.of(), List.of()));
    }
    public static void requestCancelAll() {
        ClientPacketDistributor.sendToServer(new NetworkCraftingPayload(ACTION_CANCEL_ALL, ItemStack.EMPTY, FluidStack.EMPTY, 0, List.of(), List.of()));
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

            StorageTerminalBlockEntity terminal = getTerminal(menu);
            if (terminal == null || !(terminal.getLevel() instanceof ServerLevel terminalLevel)) return;
            BlockPos terminalPos = terminal.getBlockPos();

            List<ProcessorBlockEntity> processors = getConnectedProcessors(terminalLevel, terminalPos);

            ChemicalAmount targetChem = (!payload.patterns.isEmpty() && payload.patterns.get(0).isChemicalPattern()) ? payload.patterns.get(0).chemicalOutput() : ChemicalAmount.EMPTY;
            if (payload.action == ACTION_START_CRAFT && payload.requestedAmount > 0 && (!payload.targetOutput.isEmpty() || !payload.targetFluid.isEmpty() || !targetChem.isEmpty())) {
                ServerLevel craftLevel = (!processors.isEmpty() && processors.get(0).getLevel() instanceof ServerLevel pl) ? pl : terminalLevel;
                boolean hasProcPattern = !payload.targetOutput.isEmpty() && collectPatterns(processors).stream()
                    .anyMatch(pt -> !pt.output().isEmpty() && ItemStack.isSameItemSameComponents(pt.output(), payload.targetOutput));
                if (hasProcPattern || payload.targetOutput.isEmpty()) {
                    dispatchCraftJob(craftLevel, player, processors, payload.targetOutput, payload.targetFluid, targetChem, payload.requestedAmount);
                } else if (!ReplicationHelper.tryDispatchReplication(terminalLevel, terminalPos, player, payload.targetOutput, payload.requestedAmount)) {
                    dispatchCraftJob(craftLevel, player, processors, payload.targetOutput, payload.targetFluid, targetChem, payload.requestedAmount);
                }
            } else if (payload.action == ACTION_CANCEL_JOB && (!payload.targetOutput.isEmpty() || !payload.targetFluid.isEmpty())) {
                boolean cancelled = false;
                for (ProcessorBlockEntity proc : processors) {
                    cancelled = !payload.targetOutput.isEmpty()
                        ? proc.cancelMatchingJob(payload.targetOutput)
                        : proc.cancelMatchingFluidJob(payload.targetFluid);
                    if (cancelled) break;
                }
                if (!cancelled && !payload.targetOutput.isEmpty()) {
                    ReplicationHelper.cancelMatchingJob(terminalLevel, terminalPos, payload.targetOutput);
                }
            } else if (payload.action == ACTION_CANCEL_ALL) {
                for (ProcessorBlockEntity proc : processors) {
                    proc.clearAllJobs();
                }
                ReplicationHelper.cancelAllJobs(terminalLevel, terminalPos);
            }

            List<CraftablePatternData> snapshot = collectPatterns(processors);
            for (CraftablePatternData repPat : ReplicationHelper.collectPatterns(terminalLevel, terminalPos)) {
                boolean exists = snapshot.stream().anyMatch(ex -> !ex.output().isEmpty() && ItemStack.isSameItemSameComponents(ex.output(), repPat.output()));
                if (!exists) snapshot.add(repPat);
            }
            List<ActiveJobData> jobSnapshot = collectActiveJobs(processors);
            jobSnapshot.addAll(ReplicationHelper.collectActiveJobs(terminalLevel, terminalPos));
            player.connection.send(new NetworkCraftingPayload(ACTION_SYNC_RESPONSE, ItemStack.EMPTY, FluidStack.EMPTY, 0, snapshot, jobSnapshot));
        });
    }

    public static void handleClient(NetworkCraftingPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (payload.action == ACTION_SYNC_RESPONSE) {
                TomsTerminalCraftingOverlay.updateNetworkData(payload.patterns, payload.activeJobs);
            }
        });
    }

    private static StorageTerminalBlockEntity getTerminal(StorageTerminalMenu menu) {
        try {
            var field = StorageTerminalMenu.class.getDeclaredField("te");
            field.setAccessible(true);
            if (field.get(menu) instanceof StorageTerminalBlockEntity te) return te;
        } catch (ReflectiveOperationException ignored) {}
        return null;
    }

    private static List<ProcessorBlockEntity> getConnectedProcessors(ServerLevel serverLevel, BlockPos origin) {
        List<ProcessorBlockEntity> list = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(serverLevel, origin, (lvl, be) -> {
            if (be instanceof ProcessorBlockEntity proc && proc.isOnline()) list.add(proc);
        });
        return list;
    }

    private static List<ActiveJobData> collectActiveJobs(List<ProcessorBlockEntity> processors) {
        List<ActiveJobData> merged = new ArrayList<>();
        List<Integer> initTotals = new ArrayList<>();
        List<Long> doneUnits = new ArrayList<>();
        for (ProcessorBlockEntity proc : processors) {
            for (ProcessorBlockEntity.ActiveJobSnapshot snap : proc.getActiveJobSnapshots()) {
                boolean isFluid = snap.output().isEmpty() && !snap.fluidOutput().isEmpty();
                int perBatch = isFluid ? Math.max(1, snap.fluidOutput().getAmount()) : Math.max(1, snap.output().getCount());
                int units = perBatch * snap.batchesRemaining();
                int initTotal = Math.max(units, snap.initialTotal());
                long done = Math.max(0L, (long) (initTotal - units)) + ((long) perBatch * snap.currentBatchPermille()) / 1000L;
                int permille = initTotal > 0 ? (int) Math.min(1000L, (done * 1000L) / initTotal) : 0;
                boolean found = false;
                for (int i = 0; i < merged.size(); i++) {
                    ActiveJobData ex = merged.get(i);
                    boolean sameItem = !isFluid && !ex.output().isEmpty() && ItemStack.isSameItemSameComponents(ex.output(), snap.output());
                    boolean sameFluid = isFluid && ex.output().isEmpty() && !ex.fluidOutput().isEmpty() && FluidStack.isSameFluidSameComponents(ex.fluidOutput(), snap.fluidOutput());
                    if (sameItem || sameFluid) {
                        int st = (ex.statusCode() == ProcessorBlockEntity.STATUS_CRAFTING || snap.statusCode() == ProcessorBlockEntity.STATUS_CRAFTING) ? ProcessorBlockEntity.STATUS_CRAFTING : Math.max(ex.statusCode(), snap.statusCode());
                        int nInit = initTotals.get(i) + initTotal;
                        long nDone = doneUnits.get(i) + done;
                        initTotals.set(i, nInit);
                        doneUnits.set(i, nDone);
                        merged.set(i, new ActiveJobData(ex.output(), ex.fluidOutput(), ex.totalItems() + units, ex.batchesRemaining() + snap.batchesRemaining(), st, nInit > 0 ? (int) Math.min(1000L, (nDone * 1000L) / nInit) : 0));
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    merged.add(new ActiveJobData(snap.output().isEmpty() ? ItemStack.EMPTY : snap.output().copyWithCount(1), snap.fluidOutput().isEmpty() ? FluidStack.EMPTY : snap.fluidOutput().copyWithAmount(1), units, snap.batchesRemaining(), snap.statusCode(), permille));
                    initTotals.add(initTotal);
                    doneUnits.add(done);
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
if (!card.isEncoded()) continue;
boolean hasItemOut = !card.output().isEmpty();
FluidStack primaryFluidOut = FluidStack.EMPTY;
for (FluidStack fo : card.fluidOutputs()) {
if (!fo.isEmpty()) { primaryFluidOut = fo.copy(); break; }
}
ChemicalAmount primaryChemOut = ChemicalAmount.EMPTY;
            for (ChemicalAmount co : card.chemicalOutputs()) { if (!co.isEmpty()) { primaryChemOut = co.copy(); break; } }
            if (!hasItemOut && primaryFluidOut.isEmpty() && primaryChemOut.isEmpty()) continue;
boolean exists = false;
for (CraftablePatternData existing : result) {
if (hasItemOut && !existing.output().isEmpty() && ItemStack.isSameItemSameComponents(existing.output(), card.output())) {
if (card.allowTagSubstitution() && !existing.allowTagSubstitution()) result.remove(existing); else { exists = true; }
break;
}
if (!hasItemOut && primaryFluidOut.isEmpty() && !primaryChemOut.isEmpty() && existing.isChemicalPattern() && existing.chemicalOutput().chemicalId().equals(primaryChemOut.chemicalId())) { exists = true; break; }
                if (!hasItemOut && !primaryFluidOut.isEmpty() && existing.output().isEmpty() && !existing.fluidOutput().isEmpty()
&& FluidStack.isSameFluidSameComponents(existing.fluidOutput(), primaryFluidOut)) {
exists = true;
break;
}
}
if (!exists) {
List<ItemStack> nonEmptyInputs = new ArrayList<>();
for (ItemStack in : card.inputs()) {
if (!in.isEmpty()) nonEmptyInputs.add(in.copy());
}
List<FluidStack> nonEmptyFluidInputs = new ArrayList<>();
for (FluidStack fi : card.fluidInputs()) {
if (!fi.isEmpty()) nonEmptyFluidInputs.add(fi.copy());
}
result.add(new CraftablePatternData(
hasItemOut ? card.output().copy() : ItemStack.EMPTY,
nonEmptyInputs,
primaryFluidOut,
nonEmptyFluidInputs,
primaryChemOut,
card.condensedChemicalInputs(),
card.processing(),
card.allowTagSubstitution()
));
}
}
}
return result;
}
private static ProcessorBlockEntity findBestProcessorFor(List<ProcessorBlockEntity> processors, CraftablePatternData pattern) {
ProcessorBlockEntity bestProc = null;
int lowestQueue = Integer.MAX_VALUE;
for (ProcessorBlockEntity proc : processors) {
if (!proc.isEnabled()) continue;
if (findCardOnProcessor(proc, pattern) != null) {
int q = proc.getQueuedBatchCount();
if (q < lowestQueue) {
lowestQueue = q;
bestProc = proc;
}
}
}
return bestProc;
}
private static PunchCardData findCardOnProcessor(ProcessorBlockEntity proc, CraftablePatternData pattern) {
PunchCardData fallback = null;
for (PunchCardData card : proc.getEncodedCards()) {
if (!card.isEncoded()) continue;
if (!pattern.output().isEmpty() && ItemStack.isSameItemSameComponents(card.output(), pattern.output())) {
if (card.allowTagSubstitution() == pattern.allowTagSubstitution()) return card;
if (fallback == null) fallback = card;
}
if (pattern.isChemicalPattern() && card.output().isEmpty() && card.fluidOutputs().isEmpty()) { for (ChemicalAmount co : card.chemicalOutputs()) if (!co.isEmpty() && co.chemicalId().equals(pattern.chemicalOutput().chemicalId())) { if (card.allowTagSubstitution() == pattern.allowTagSubstitution()) return card; if (fallback == null) fallback = card; } }
if (pattern.isFluidPattern() && card.output().isEmpty()) {
for (FluidStack fo : card.fluidOutputs()) {
if (!fo.isEmpty() && FluidStack.isSameFluidSameComponents(fo, pattern.fluidOutput())) {
if (card.allowTagSubstitution() == pattern.allowTagSubstitution()) return card;
if (fallback == null) fallback = card;
}
}
}
}
return fallback;
}
private static void dispatchCraftJob(ServerLevel serverLevel, ServerPlayer player, List<ProcessorBlockEntity> processors,
ItemStack target, FluidStack targetFluid, ChemicalAmount targetChem, int requestedAmount) {
List<CraftablePatternData> allPatterns = collectPatterns(processors);
CraftablePatternData rootPattern = null;
for (CraftablePatternData p : allPatterns) {
if (!target.isEmpty() && !p.output().isEmpty() && ItemStack.isSameItemSameComponents(p.output(), target)) {
rootPattern = p;
break;
}
if (target.isEmpty() && targetFluid.isEmpty() && !targetChem.isEmpty() && p.isChemicalPattern() && p.chemicalOutput().chemicalId().equals(targetChem.chemicalId())) { rootPattern = p; break; }
if (target.isEmpty() && !targetFluid.isEmpty() && p.isFluidPattern()
&& FluidStack.isSameFluidSameComponents(p.fluidOutput(), targetFluid)) {
rootPattern = p;
break;
}
}
Component targetName = !target.isEmpty() ? target.getHoverName() : (!targetFluid.isEmpty() ? targetFluid.getHoverName() : targetChem.getDisplayName());
if (rootPattern == null || processors.isEmpty()) {
player.sendSystemMessage(
Component.literal("[Digital Storage] No enabled Processor found with a Punch Card for ")
.append(targetName)
.withStyle(ChatFormatting.RED)
);
return;
}
if (rootPattern.isFluidPattern() || rootPattern.isChemicalPattern()) {
int batches = Math.max(1, requestedAmount);
int totalMb = (int) Math.min(Integer.MAX_VALUE, (rootPattern.isChemicalPattern() ? rootPattern.chemicalOutput().amount() : rootPattern.fluidOutput().getAmount()) * batches);
ProcessorBlockEntity probeProc = processors.get(0);
CraftingPlanHelper.CraftPlan plan = CraftingPlanHelper.computePlan(
rootPattern,
batches,
allPatterns,
(stack, allowSubst) -> probeProc.countAvailableInNetwork(serverLevel, stack, allowSubst)
);
if (!plan.canCraft()) {
player.sendSystemMessage(
Component.literal("[Digital Storage] Missing base ingredients to craft ")
.append(Component.literal(totalMb + " mB ").withStyle(ChatFormatting.WHITE))
.append(rootPattern.isChemicalPattern() ? rootPattern.chemicalOutput().getDisplayName() : rootPattern.fluidOutput().getHoverName())
.withStyle(ChatFormatting.RED)
);
return;
}
int subCraftCount = 0;
for (CraftingPlanHelper.CraftStep step : plan.steps()) {
ProcessorBlockEntity proc = findBestProcessorFor(processors, step.pattern());
PunchCardData card = proc != null ? findCardOnProcessor(proc, step.pattern()) : null;
if (proc == null || card == null) return;
if (step.isSubCraft()) {
proc.queueCraft(card, step.batches());
subCraftCount++;
} else {
proc.queueCraft(card, step.batches(), player.getUUID(), totalMb);
}
}
Component msg = Component.literal("[Digital Storage] Queued ")
.append(Component.literal(totalMb + " mB ").withStyle(ChatFormatting.AQUA))
.append(rootPattern.isChemicalPattern() ? rootPattern.chemicalOutput().getDisplayName() : rootPattern.fluidOutput().getHoverName())
.append(Component.literal(" (" + batches + " batch" + (batches == 1 ? "" : "es") + ")").withStyle(ChatFormatting.GRAY));
if (subCraftCount > 0) {
msg = msg.copy().append(Component.literal(" + " + subCraftCount + " sub-craft" + (subCraftCount == 1 ? "" : "s")).withStyle(ChatFormatting.YELLOW));
}
player.sendSystemMessage(msg.copy().withStyle(ChatFormatting.GREEN), true);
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
(stack, allowSubst) -> probeProc.countAvailableInNetwork(serverLevel, stack, allowSubst)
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
ProcessorBlockEntity proc = findBestProcessorFor(processors, step.pattern());
PunchCardData card = proc != null ? findCardOnProcessor(proc, step.pattern()) : null;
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
