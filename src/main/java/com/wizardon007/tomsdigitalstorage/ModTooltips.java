package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class ModTooltips {
    private ModTooltips() {}

    private static final Map<String, List<Component>> SHIFT_INFO = Map.ofEntries(
        Map.entry("network_energizer", List.of(
            gray("Connects to your storage network and stores up to 1,000,000 FE."),
            gray("Supplies power to Processors equipped with an Induction Card.")
        )),
        Map.entry("induction_card", List.of(
            gray("Install in a Processor Induction Card slot."),
            gray("Transfers FE from connected Network Energizers directly"),
            gray("into the adjacent machine the Processor faces.")
        )),
        Map.entry("disk_drive", List.of(
            gray("Holds up to 8 Item, Fluid, or Chemical Storage Disks."),
            gray("Supports drive priority, filtering, and void overflow.")
        )),
        Map.entry("disk_manager", List.of(
            gray("Transfers, copies, or wipes data between Storage Disks."),
            gray("Accepts up to 4 Overclock Upgrades (up to 16x speed).")
        )),
        Map.entry("disk_workbench", List.of(
            gray("Configure whitelist/blacklist filters, rename disks,"),
            gray("and toggle void overflow on any Storage Disk.")
        )),
        Map.entry("processor", List.of(
            gray("Autocrafts & processes recipes from encoded Punch Cards."),
            gray("Holds 8 cards; supports Overclock & Parallel Upgrades.")
        )),
        Map.entry("advanced_processor", List.of(
            gray("High-capacity Processor holding up to 16 Punch Cards."),
            gray("Supports Overclock & Parallel Upgrades for fast batching.")
        )),
        Map.entry("stock_keeper", List.of(
            gray("Automatically maintains target stock levels for items,"),
            gray("fluids, and chemicals using connected Processors.")
        )),
        Map.entry("wireless_connector", List.of(
            gray("Connects this network to a remote storage terminal across any distance or dimension."),
            gray("Insert a bound Advanced Wireless Terminal; both chunks must be loaded.")
        )),
        Map.entry("chunk_loader", List.of(
            gray("Keeps its chunk force-loaded while connected to storage."),
            gray("Requires an active, lit Beacon directly adjacent to power it.")
        )),
        Map.entry("fluid_inventory_connector", List.of(
            gray("Exposes adjacent fluid tanks to your storage network."),
            gray("Connect via Inventory Cables or directly to a Terminal.")
        )),
        Map.entry("fluid_inventory_cable_connector", List.of(
            gray("Cable-mounted connector that links adjacent fluid tanks"),
            gray("into your Tom's Storage cable network.")
        )),
        Map.entry("fluid_inventory_hopper", List.of(
            gray("Imports or exports fluids between tanks and Fluid Disks."),
            gray("Supports bucket/tank filters and up to 4 Overclock Upgrades.")
        )),
        Map.entry("advanced_inventory_hopper", List.of(
            gray("High-speed filtered item importer/exporter for your network."),
            gray("Accepts Overclock Upgrades and an Auto-Pickup Upgrade (5x5x5).")
        )),
        Map.entry("processing_hopper", List.of(
            gray("Instantaneously imports items, fluids & chemicals from"),
            Component.literal("adjacent machines ")
                .append(Component.literal("ONLY").withStyle(ChatFormatting.RED))
                .append(" when expected by an active Processor job.")
                .withStyle(ChatFormatting.GRAY)
        )),
        Map.entry("xp_storage_unit", List.of(
            gray("Stores Liquid XP directly on your storage network."),
            gray("Install an Auto-Pickup Upgrade to collect XP orbs in a 5x5x5 area.")
        )),
        Map.entry("item_sign", List.of(
            gray("Displays the live network stock count of a bound item."),
            gray("Right-click with an item to bind; Shift+Right-click to clear.")
        )),
        Map.entry("fluid_sign", List.of(
            gray("Displays the live network volume (mB / B) of a bound fluid."),
            gray("Right-click with a bucket or fluid container to bind.")
        )),
        Map.entry("chemical_sign", List.of(
            gray("Displays the live network volume of a bound Mekanism chemical."),
            gray("Right-click with a chemical tank/gauge to bind.")
        )),
        Map.entry("fluid_level_emitter", List.of(
            gray("Emits a redstone signal based on stored fluid/chemical levels."),
            gray("Configure target resource and threshold in its GUI.")
        )),
        Map.entry("chemical_inventory_connector", List.of(
            gray("Exposes adjacent Mekanism chemical tanks to the network.")
        )),
        Map.entry("chemical_inventory_cable_connector", List.of(
            gray("Cable-mounted connector for Mekanism chemical tanks.")
        )),
        Map.entry("chemical_inventory_hopper", List.of(
            gray("Imports or exports Mekanism chemicals with filtering.")
        )),
        Map.entry("replication_bridge", List.of(
            gray("Links a Replication Matter Network to your storage network,"),
            gray("allowing Processors to request replicated items automatically.")
        )),
        Map.entry("portable_disk_terminal", List.of(
            gray("Access your Storage Disks anywhere on the go."),
            gray("Can hold an Auto-Pickup Upgrade to collect matching items.")
        )),
        Map.entry("programmer", List.of(
            gray("Encodes crafting, processing, fluid & chemical recipes"),
            gray("onto Punch Cards. Supports JEI '+' recipe transfer.")
        )),
        Map.entry("punch_card", List.of(
            gray("Stores an encoded crafting or processing recipe for Processors."),
            gray("Shift+Right-click in air to clear the encoded recipe.")
        )),
        Map.entry("overclock_upgrade", List.of(
            gray("Boosts machine speed (stacks up to 4 per machine)."),
            gray("Processor: 20t -> 2t | Disk Manager: 1x -> 16x speed.")
        )),
        Map.entry("parallel_upgrade", List.of(
            gray("Runs extra batches per cycle in a Processor (up to 4)."),
            gray("Scales Processor batching from 1x up to 5x simultaneously.")
        )),
        Map.entry("auto_pickup_upgrade", List.of(
            gray("Enables automatic area collection when installed in:"),
            gray("Portable Terminal, XP Storage Unit, or Advanced Hopper.")
        ))
    );

    public static void appendTooltip(ItemStack stack, Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag) {
        Item item = stack.getItem();
        if (item instanceof ModTooltipProvider provider) {
            provider.addModTooltip(stack, context, tooltip, flag);
        } else if (item instanceof BlockItem bi && bi.getBlock() instanceof ModTooltipProvider blockProvider) {
            blockProvider.addModTooltip(stack, context, tooltip, flag);
        }

        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (!TomsDigitalStorageAddon.MOD_ID.equals(id.getNamespace())) return;

        String path = id.getPath();
        List<Component> extra = SHIFT_INFO.get(path);
        if (extra == null) {
            if (path.endsWith("_storage_disk") || path.startsWith("storage_disk_")) {
                extra = List.of(
                    gray("Insert into a Disk Drive or Portable Terminal to store items."),
                    gray("Configure filters & void overflow in a Disk Workbench.")
                );
            } else if (path.contains("fluid_storage_disk")) {
                extra = List.of(
                    gray("Insert into a Disk Drive to store fluids on your network."),
                    gray("Configure filters & void overflow in a Disk Workbench.")
                );
            } else if (path.contains("chemical_storage_disk")) {
                extra = List.of(
                    gray("Insert into a Disk Drive to store Mekanism chemicals."),
                    gray("Configure filters & void overflow in a Disk Workbench.")
                );
            } else if (path.endsWith("_housing") || path.contains("storage_part") || path.equals("silicon")) {
                extra = List.of(
                    gray("Crafting component used to assemble Storage Disks"),
                    gray("and digital storage network hardware.")
                );
            }
        }

        if (extra != null && !extra.isEmpty()) {
            if (flag.hasShiftDown()) {
                for (Component line : extra) tooltip.accept(line);
            } else {
                tooltip.accept(Component.translatable("tooltip.toms_storage.hold_shift_for_info")
                    .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            }
        }
    }

    private static Component gray(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

}
