package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

public record PunchCardData(
    boolean processing,
    List<ItemStack> inputs,
    ItemStack output,
    List<FluidStack> fluidInputs,
    List<FluidStack> fluidOutputs,
    List<Integer> inputCounts,
    List<ItemStack> extraOutputs,
    List<Integer> outputCounts,
    boolean allowTagSubstitution,
    List<String> inputTags,
    List<ChemicalAmount> chemicalInputs,
    List<ChemicalAmount> chemicalOutputs
) {
    public static final PunchCardData EMPTY = new PunchCardData(false, List.of(), ItemStack.EMPTY, List.of(), List.of(), List.of(), List.of(), List.of(), false, List.of(), List.of(), List.of());

    public PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output, List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, List<Integer> inputCounts, List<ItemStack> extraOutputs, List<Integer> outputCounts, boolean allowTagSubstitution, List<String> inputTags) {
        this(processing, inputs, output, fluidInputs, fluidOutputs, inputCounts, extraOutputs, outputCounts, allowTagSubstitution, inputTags, List.of(), List.of());
    }

    public PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output, List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, List<Integer> inputCounts, List<ItemStack> extraOutputs, List<Integer> outputCounts, boolean allowTagSubstitution) {
        this(processing, inputs, output, fluidInputs, fluidOutputs, inputCounts, extraOutputs, outputCounts, allowTagSubstitution, resolveDefaultTags(inputs, allowTagSubstitution), List.of(), List.of());
    }

    public PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output) {
        this(processing, inputs, output, List.of(), List.of(), List.of(), List.of(), List.of(), false);
    }

    public PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output, List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs) {
        this(processing, inputs, output, fluidInputs, fluidOutputs, List.of(), List.of(), List.of(), false);
    }

    public PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output, List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, List<Integer> inputCounts, List<ItemStack> extraOutputs, List<Integer> outputCounts) {
        this(processing, inputs, output, fluidInputs, fluidOutputs, inputCounts, extraOutputs, outputCounts, false);
    }

    public static final Codec<PunchCardData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.fieldOf("processing").forGetter(PunchCardData::processing),
        ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(PunchCardData::inputs),
        ItemStack.OPTIONAL_CODEC.fieldOf("output").forGetter(PunchCardData::output),
        FluidStack.OPTIONAL_CODEC.listOf().optionalFieldOf("fluid_inputs", List.of()).forGetter(PunchCardData::fluidInputs),
        FluidStack.OPTIONAL_CODEC.listOf().optionalFieldOf("fluid_outputs", List.of()).forGetter(PunchCardData::fluidOutputs),
        Codec.INT.listOf().optionalFieldOf("input_counts", List.of()).forGetter(PunchCardData::inputCounts),
        ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("extra_outputs", List.of()).forGetter(PunchCardData::extraOutputs),
        Codec.INT.listOf().optionalFieldOf("output_counts", List.of()).forGetter(PunchCardData::outputCounts),
        Codec.BOOL.optionalFieldOf("allow_tag_substitution", false).forGetter(PunchCardData::allowTagSubstitution),
        Codec.STRING.listOf().optionalFieldOf("input_tags", List.of()).forGetter(PunchCardData::inputTags),
        ChemicalAmount.CODEC.listOf().optionalFieldOf("chemical_inputs", List.of()).forGetter(PunchCardData::chemicalInputs),
        ChemicalAmount.CODEC.listOf().optionalFieldOf("chemical_outputs", List.of()).forGetter(PunchCardData::chemicalOutputs)
    ).apply(instance, PunchCardData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PunchCardData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, PunchCardData::processing,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::inputs,
        ItemStack.OPTIONAL_STREAM_CODEC, PunchCardData::output,
        FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::fluidInputs,
        FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::fluidOutputs,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), PunchCardData::inputCounts,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::extraOutputs,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), PunchCardData::outputCounts,
        ByteBufCodecs.BOOL, PunchCardData::allowTagSubstitution,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PunchCardData::inputTags,
        ChemicalAmount.STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::chemicalInputs,
        ChemicalAmount.STREAM_CODEC.apply(ByteBufCodecs.list()), PunchCardData::chemicalOutputs,
        PunchCardData::new
    );

    private static final java.util.Set<String> BROAD_C_PARENTS = java.util.Set.of(
        "ingots", "nuggets", "dusts", "gems", "ores", "raw_materials",
        "storage_blocks", "rods", "plates", "gears", "wires", "dyes", "crops", "seeds", "foods", "drinks", "tools", "armors", "weapons"
    );

    public static List<String> getCandidateTags(ItemStack stack) {
        if (stack.isEmpty()) return List.of();
        var raw = stack.tags().filter(PunchCardData::isSubstitutableTag).toList();
        if (raw.isEmpty()) return List.of();
        List<String> ordered = new ArrayList<>(raw.size());
        // 1. Specific top-level c: tags (e.g., c:obsidians, c:glass_blocks, c:chests)
        for (var t : raw) {
            String p = t.location().getPath();
            if (t.location().getNamespace().equals("c") && !p.contains("/") && !BROAD_C_PARENTS.contains(p)) {
                ordered.add(t.location().toString());
            }
        }
        // 2. Typed c: sub-tags (e.g., c:ingots/iron, c:dyes/red, c:storage_blocks/iron, c:obsidians/normal)
        for (var t : raw) {
            String id = t.location().toString();
            if (t.location().getNamespace().equals("c") && t.location().getPath().contains("/") && !ordered.contains(id)) {
                ordered.add(id);
            }
        }
        // 3. Vanilla minecraft: tags (e.g., minecraft:planks, minecraft:logs)
        for (var t : raw) {
            String id = t.location().toString();
            if (t.location().getNamespace().equals("minecraft") && !ordered.contains(id)) {
                ordered.add(id);
            }
        }
        // 4. Any remaining tags (broad c: parents or mod-specific tags)
        for (var t : raw) {
            String id = t.location().toString();
            if (!ordered.contains(id)) {
                ordered.add(id);
            }
        }
        return ordered;
    }
    public static String resolvePrimaryTag(ItemStack stack) {
        List<String> tags = getCandidateTags(stack);
        return tags.isEmpty() ? "" : tags.get(0);
    }

    public static List<String> resolveDefaultTags(List<ItemStack> inputs, boolean allowTagSubst) {
        if (!allowTagSubst) return List.of();
        List<String> list = new ArrayList<>(inputs.size());
        for (ItemStack s : inputs) list.add(resolvePrimaryTag(s));
        return list;
    }

    public String getInputTag(int index) {
        if (!allowTagSubstitution || index < 0 || index >= inputs.size() || inputs.get(index).isEmpty()) return "";
        if (index < inputTags.size() && !inputTags.get(index).isEmpty()) return inputTags.get(index);
        return resolvePrimaryTag(inputs.get(index));
    }

    public static boolean isSubstitutableTag(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag) {
        String ns = tag.location().getNamespace();
        String path = tag.location().getPath();
        if (path.startsWith("enchantable/") || path.contains("hidden_from") || path.equals("piglin_loved")
            || path.equals("beacon_payment_items") || path.equals("trim_materials") || path.equals("breaks_decorated_pots")
            || path.equals("villager_plantable_seeds") || path.equals("fox_food") || path.equals("camel_food")) {
            return false;
        }
        return ns.equals("c") || ns.equals("minecraft") || ns.equals("forge");
    }

    public static boolean matchesIngredient(ItemStack template, ItemStack candidate, boolean allowTagSubst) {
        return matchesIngredient(template, candidate, allowTagSubst, "");
    }
    public static boolean matchesIngredient(ItemStack template, ItemStack candidate, boolean allowTagSubst, String specificTagId) {
        if (template.isEmpty() || candidate.isEmpty()) return false;
        if (ItemStack.isSameItemSameComponents(template, candidate)) return true;
        if (!allowTagSubst) return false;
        if (specificTagId != null && !specificTagId.isEmpty()) return candidate.tags().anyMatch(t -> t.location().toString().equals(specificTagId));
        var templateTags = template.tags().filter(PunchCardData::isSubstitutableTag).toList();
        for (var tag : templateTags) if (candidate.is(tag)) return true;
        return false;
    }
    public boolean isEncoded() {
        return !output.isEmpty() || !fluidOutputs.isEmpty() || !chemicalOutputs.isEmpty() || extraOutputs.stream().anyMatch(s -> !s.isEmpty());
    }

    public int getInputCount(int index) {
        if (index < 0 || index >= inputs.size() || inputs.get(index).isEmpty()) return 0;
        if (index < inputCounts.size() && inputCounts.get(index) > 0) return inputCounts.get(index);
        return inputs.get(index).getCount();
    }

    public List<ItemStack> allOutputs() {
        List<ItemStack> all = new ArrayList<>();
        if (!output.isEmpty()) {
            int cnt = (!outputCounts.isEmpty() && outputCounts.get(0) > 0) ? outputCounts.get(0) : output.getCount();
            all.add(output.copyWithCount(cnt));
        }
        for (int i = 0; i < extraOutputs.size(); i++) {
            ItemStack ex = extraOutputs.get(i);
            if (ex.isEmpty()) continue;
            int cnt = (i + 1 < outputCounts.size() && outputCounts.get(i + 1) > 0) ? outputCounts.get(i + 1) : ex.getCount();
            all.add(ex.copyWithCount(cnt));
        }
        return all;
    }

    public boolean hasFluidIngredients() { return fluidInputs.stream().anyMatch(s -> !s.isEmpty()); }
    public boolean hasFluidOutputs() { return fluidOutputs.stream().anyMatch(s -> !s.isEmpty()); }
    public boolean hasChemicalIngredients() { return chemicalInputs.stream().anyMatch(s -> !s.isEmpty()); }
    public boolean hasChemicalOutputs() { return chemicalOutputs.stream().anyMatch(s -> !s.isEmpty()); }

    public record TaggedIngredient(ItemStack template, int count, String tagId) {}

    public ArrayList<TaggedIngredient> condensedTaggedInputs() {
        ArrayList<TaggedIngredient> condensed = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack in = inputs.get(i);
            if (in.isEmpty()) continue;
            int amt = getInputCount(i);
            String tag = getInputTag(i);
            boolean merged = false;
            for (int j = 0; j < condensed.size(); j++) {
                TaggedIngredient ex = condensed.get(j);
                boolean same = allowTagSubstitution && !tag.isEmpty()
                    ? tag.equals(ex.tagId())
                    : (!allowTagSubstitution || ex.tagId().isEmpty()) && ItemStack.isSameItemSameComponents(ex.template(), in);
                if (same) {
                    condensed.set(j, new TaggedIngredient(ex.template(), ex.count() + amt, ex.tagId()));
                    merged = true;
                    break;
                }
            }
            if (!merged) condensed.add(new TaggedIngredient(in.copyWithCount(1), amt, tag));
        }
        return condensed;
    }

    public ArrayList<ItemStack> condensedInputs() {
        ArrayList<ItemStack> condensed = new ArrayList<>();
        for (TaggedIngredient ti : condensedTaggedInputs()) {
            condensed.add(ti.template().copyWithCount(ti.count()));
        }
        return condensed;
    }

    public ArrayList<ItemStack> condensedOutputs() {
        ArrayList<ItemStack> condensed = new ArrayList<>();
        for (ItemStack out : allOutputs()) {
            if (out.isEmpty()) continue;
            boolean merged = false;
            for (ItemStack existing : condensed) {
                if (ItemStack.isSameItemSameComponents(existing, out)) { existing.grow(out.getCount()); merged = true; break; }
            }
            if (!merged) condensed.add(out.copy());
        }
        return condensed;
    }

    public ArrayList<FluidStack> condensedFluidInputs() { return condenseFluids(fluidInputs); }
    public ArrayList<FluidStack> condensedFluidOutputs() { return condenseFluids(fluidOutputs); }

    private static ArrayList<FluidStack> condenseFluids(List<FluidStack> list) {
        ArrayList<FluidStack> condensed = new ArrayList<>();
        for (FluidStack fs : list) {
            if (fs.isEmpty()) continue;
            boolean merged = false;
            for (FluidStack existing : condensed) {
                if (FluidStack.isSameFluidSameComponents(existing, fs)) { existing.grow(fs.getAmount()); merged = true; break; }
            }
            if (!merged) condensed.add(fs.copy());
        }
        return condensed;
    }

    public ArrayList<ChemicalAmount> condensedChemicalInputs() { return condenseChemicals(chemicalInputs); }
    public ArrayList<ChemicalAmount> condensedChemicalOutputs() { return condenseChemicals(chemicalOutputs); }

    private static ArrayList<ChemicalAmount> condenseChemicals(List<ChemicalAmount> list) {
        ArrayList<ChemicalAmount> condensed = new ArrayList<>();
        for (ChemicalAmount ca : list) {
            if (ca == null || ca.isEmpty()) continue;
            boolean merged = false;
            for (int i = 0; i < condensed.size(); i++) {
                ChemicalAmount ex = condensed.get(i);
                if (ex.chemicalId().equals(ca.chemicalId())) {
                    condensed.set(i, new ChemicalAmount(ex.chemicalId(), ex.amount() + ca.amount()));
                    merged = true;
                    break;
                }
            }
            if (!merged) condensed.add(ca.copy());
        }
        return condensed;
    }
}
