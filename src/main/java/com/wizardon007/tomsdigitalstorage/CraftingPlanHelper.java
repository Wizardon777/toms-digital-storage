package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

public final class CraftingPlanHelper {
    private CraftingPlanHelper() {}

    public record CraftStep(
        NetworkCraftingPayload.CraftablePatternData pattern,
        int batches,
        long totalOutput,
        boolean isSubCraft
    ) {}

    public record RawRequirement(
        ItemStack stack,
        long needed,
        long available
    ) {
        public boolean isMissing() {
            return available < needed;
        }
    }

    public record CraftPlan(
        List<CraftStep> steps,
        List<RawRequirement> rawRequirements,
        boolean canCraft
    ) {}

    private static final class PoolEntry {
        final ItemStack template;
        long available;

        PoolEntry(ItemStack template, long available) {
            this.template = template.copyWithCount(1);
            this.available = available;
        }
    }

    public static List<ItemStack> condenseInputs(List<ItemStack> inputs) { return condenseInputs(inputs, false); }
    public static List<ItemStack> condenseInputs(List<ItemStack> inputs, boolean allowTagSubst) {
        List<ItemStack> condensed = new ArrayList<>();
        for (ItemStack raw : inputs) {
            if (raw.isEmpty()) continue;
            boolean merged = false;
            for (ItemStack existing : condensed) {
                if (PunchCardData.matchesIngredient(existing, raw, allowTagSubst)) {
                    existing.grow(raw.getCount());
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                condensed.add(raw.copy());
            }
        }
        return condensed;
    }

    @FunctionalInterface
    public interface StockLookup {
        long count(ItemStack stack, boolean allowTagSubstitution);
    }

    public static CraftPlan computePlan(
        NetworkCraftingPayload.CraftablePatternData rootPattern,
        int rootBatches,
        List<NetworkCraftingPayload.CraftablePatternData> allPatterns,
        ToLongFunction<ItemStack> initialStockLookup
    ) {
        return computePlan(rootPattern, rootBatches, allPatterns, (stack, ignored) -> initialStockLookup.applyAsLong(stack));
    }

    public static CraftPlan computePlan(
        NetworkCraftingPayload.CraftablePatternData rootPattern,
        int rootBatches,
        List<NetworkCraftingPayload.CraftablePatternData> allPatterns,
        StockLookup initialStockLookup
    ) {
        List<PoolEntry> virtualPool = new ArrayList<>();
        List<CraftStep> orderedSteps = new ArrayList<>();
        List<RawRequirement> rawReqs = new ArrayList<>();
        List<ItemStack> visiting = new ArrayList<>();

        planNode(rootPattern, rootBatches, false, allPatterns, initialStockLookup, virtualPool, orderedSteps, rawReqs, visiting);

        boolean possible = true;
        for (RawRequirement req : rawReqs) {
            if (req.isMissing()) {
                possible = false;
                break;
            }
        }
        return new CraftPlan(orderedSteps, rawReqs, possible);
    }

    private static PoolEntry getPoolEntry(ItemStack target, List<PoolEntry> pool, StockLookup initialLookup, boolean allowTagSubst) {
        for (PoolEntry entry : pool) {
            if (PunchCardData.matchesIngredient(entry.template, target, allowTagSubst)) {
                return entry;
            }
        }
        long initial = Math.max(0L, initialLookup.count(target, allowTagSubst));
        PoolEntry created = new PoolEntry(target, initial);
        pool.add(created);
        return created;
    }

    private static boolean isVisiting(ItemStack target, List<ItemStack> visiting) {
        for (ItemStack v : visiting) {
            if (ItemStack.isSameItemSameComponents(v, target)) {
                return true;
            }
        }
        return false;
    }

    private static NetworkCraftingPayload.CraftablePatternData findPatternFor(
        ItemStack target,
        List<NetworkCraftingPayload.CraftablePatternData> allPatterns,
        boolean allowTagSubst
    ) {
        for (NetworkCraftingPayload.CraftablePatternData p : allPatterns) {
            if (!p.output().isEmpty() && ItemStack.isSameItemSameComponents(p.output(), target)) {
                return p;
            }
        }
        if (allowTagSubst) {
            for (NetworkCraftingPayload.CraftablePatternData p : allPatterns) {
                if (!p.output().isEmpty() && PunchCardData.matchesIngredient(target, p.output(), true)) {
                    return p;
                }
            }
        }
        return null;
    }

    private static void addRawRequirement(List<RawRequirement> rawReqs, ItemStack item, long needed, long initialAvailable, boolean allowTagSubst) {
        for (int i = 0; i < rawReqs.size(); i++) {
            RawRequirement existing = rawReqs.get(i);
            if (ItemStack.isSameItemSameComponents(existing.stack(), item)
                || (allowTagSubst && PunchCardData.matchesIngredient(existing.stack(), item, true))) {
                rawReqs.set(i, new RawRequirement(existing.stack(), existing.needed() + needed, Math.max(existing.available(), initialAvailable)));
                return;
            }
        }
        rawReqs.add(new RawRequirement(item.copyWithCount(1), needed, initialAvailable));
    }

    private static void recordCraftStep(
        List<CraftStep> steps,
        NetworkCraftingPayload.CraftablePatternData pattern,
        int batches,
        long totalOutput,
        boolean isSubCraft
    ) {
        if (isSubCraft) {
            for (int i = 0; i < steps.size(); i++) {
                CraftStep existing = steps.get(i);
                if (existing.isSubCraft() && ItemStack.isSameItemSameComponents(existing.pattern().output(), pattern.output())) {
                    steps.set(i, new CraftStep(pattern, existing.batches() + batches, existing.totalOutput() + totalOutput, true));
                    return;
                }
            }
        }
        steps.add(new CraftStep(pattern, batches, totalOutput, isSubCraft));
    }

    private static void planNode(
        NetworkCraftingPayload.CraftablePatternData pattern,
        int batches,
        boolean isSubCraft,
        List<NetworkCraftingPayload.CraftablePatternData> allPatterns,
        StockLookup initialLookup,
        List<PoolEntry> virtualPool,
        List<CraftStep> orderedSteps,
        List<RawRequirement> rawReqs,
        List<ItemStack> visiting
    ) {
        if (pattern == null || batches <= 0) return;
        ItemStack outTemplate = pattern.output().copyWithCount(1);
        visiting.add(outTemplate);

        for (ItemStack req : condenseInputs(pattern.inputs(), pattern.allowTagSubstitution())) {
            long needed = (long) req.getCount() * batches;
            PoolEntry poolEntry = getPoolEntry(req, virtualPool, initialLookup, pattern.allowTagSubstitution());

            long usedFromStock = Math.min(poolEntry.available, needed);
            if (usedFromStock > 0) {
                poolEntry.available -= usedFromStock;
                long initialTotal = Math.max(0L, initialLookup.count(req, pattern.allowTagSubstitution()));
                if (initialTotal > 0) {
                    addRawRequirement(rawReqs, req, usedFromStock, initialTotal, pattern.allowTagSubstitution());
                }
            }

            long deficit = needed - usedFromStock;
            if (deficit > 0) {
                NetworkCraftingPayload.CraftablePatternData subPattern =
                    !isVisiting(req, visiting) ? findPatternFor(req, allPatterns, pattern.allowTagSubstitution()) : null;

                if (subPattern != null) {
                    int subYield = Math.max(1, subPattern.output().getCount());
                    int subBatches = (int) Math.ceil((double) deficit / subYield);
                    long produced = (long) subBatches * subYield;

                    planNode(subPattern, subBatches, true, allPatterns, initialLookup, virtualPool, orderedSteps, rawReqs, visiting);

                    long surplus = produced - deficit;
                    if (surplus > 0) {
                        poolEntry.available += surplus;
                    }
                } else {
                    long initialTotal = Math.max(0L, initialLookup.count(req, pattern.allowTagSubstitution()));
                    addRawRequirement(rawReqs, req, deficit, initialTotal, pattern.allowTagSubstitution());
                }
            }
        }

        visiting.remove(visiting.size() - 1);
        long totalOut = (long) Math.max(1, pattern.output().getCount()) * batches;
        recordCraftStep(orderedSteps, pattern, batches, totalOut, isSubCraft);
    }
}
