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
    List<String> inputTags
) {
    public static final PunchCardData EMPTY = new PunchCardData(false, List.of(), ItemStack.EMPTY, List.of(), List.of(), List.of(), List.of(), List.of(), false, List.of());

    public PunchCardData(boolean processing, List<ItemStack> inputs, ItemStack output, List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, List<Integer> inputCounts, List<ItemStack> extraOutputs, List<Integer> outputCounts, boolean allowTagSubstitution) {
        this(processing, inputs, output, fluidInputs, fluidOutputs, inputCounts, extraOutputs, outputCounts, allowTagSubstitution, resolveDefaultTags(inputs, allowTagSubstitution));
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
        Codec.STRING.listOf().optionalFieldOf("input_tags", List.of()).forGetter(PunchCardData::inputTags)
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
        PunchCardData::new
    );

    public static String resolvePrimaryTag(ItemStack stack) {
        if (stack.isEmpty()) return "";
        var tags = stack.tags().filter(PunchCardData::isSubstitutableTag).toList();
        if (tags.isEmpty()) return "";
        for (var t : tags) {
            if (t.location().getNamespace().equals("c") && t.location().getPath().contains("/")) return t.location().toString();
        }
        for (var t : tags) {
            if (t.location().getNamespace().equals("minecraft")) return t.location().toString();
        }
        return tags.get(0).location().toString();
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
        if (template.isEmpty() || candidate.isEmpty()) return false;
        if (ItemStack.isSameItemSameComponents(template, candidate)) return true;
        if (!allowTagSubst) return false;
        var templateTags = template.tags().filter(PunchCardData::isSubstitutableTag).toList();
        if (templateTags.isEmpty()) return false;
        for (var tag : templateTags) {
            if (candidate.is(tag)) return true;
        }
        return false;
    }
    public boolean isEncoded() {
        return !output.isEmpty() || !fluidOutputs.isEmpty() || extraOutputs.stream().anyMatch(s -> !s.isEmpty());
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

    public ArrayList<ItemStack> condensedInputs() {
        ArrayList<ItemStack> condensed = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack in = inputs.get(i);
            if (in.isEmpty()) continue;
            int amt = getInputCount(i);
            boolean merged = false;
            for (ItemStack existing : condensed) {
                if (matchesIngredient(existing, in, allowTagSubstitution)) { existing.grow(amt); merged = true; break; }
            }
            if (!merged) condensed.add(in.copyWithCount(amt));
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
}
