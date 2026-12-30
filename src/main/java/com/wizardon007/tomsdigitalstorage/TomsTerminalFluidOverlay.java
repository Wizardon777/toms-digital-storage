package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.inventory.TerminalItemStack;
import com.tom.storagemod.menu.StorageTerminalMenu;
import com.tom.storagemod.screen.AbstractStorageTerminalScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.reflect.Field;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID, value = Dist.CLIENT)
public class TomsTerminalFluidOverlay {
    private static boolean fluidMode = false;
    private static boolean chemicalMode = false;

    public static boolean isFluidMode() {
        return fluidMode;
    }

    public static boolean isChemicalMode() {
        return chemicalMode;
    }

    private static boolean hasMekanism() {
        return net.neoforged.fml.ModList.get().isLoaded("mekanism");
    }
    private static List<FluidNetworkSyncPayload.FluidEntryData> clientFluids = List.of();
    private static List<TerminalItemStack> savedSorted = List.of();
    private static long lastSyncMs = 0L;
    private static Field searchFieldRef;

    public static void updateClientFluids(List<FluidNetworkSyncPayload.FluidEntryData> fluids) {
        clientFluids = fluids;
        lastSyncMs = System.currentTimeMillis();
    }

    public static long getStoredFluidMb(net.neoforged.neoforge.fluids.FluidStack target) {
        if (target.isEmpty()) return 0L;
        int targetId = BuiltInRegistries.FLUID.getId(target.getFluid());
        long total = 0L;
        for (FluidNetworkSyncPayload.FluidEntryData entry : clientFluids) {
            if (entry != null && entry.fluidId() == targetId) {
                total += entry.amountMb();
            }
        }
        return total;
    }

    static String getSearchQuery(AbstractStorageTerminalScreen<?> screen) {
        try {
            if (searchFieldRef == null) {
                searchFieldRef = AbstractStorageTerminalScreen.class.getDeclaredField("searchField");
                searchFieldRef.setAccessible(true);
            }
            if (searchFieldRef.get(screen) instanceof EditBox box) {
                return box.getValue().trim().toLowerCase(Locale.ROOT);
            }
        } catch (ReflectiveOperationException ignored) {}
        return "";
    }

    private static List<FluidNetworkSyncPayload.FluidEntryData> lastFluidSource = null;
    private static List<com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData> lastFluidPatternsSource = null;
    private static String lastFluidQuery = null;
    private static List<FluidNetworkSyncPayload.FluidEntryData> cachedMergedFluids = List.of();

    private static List<FluidNetworkSyncPayload.FluidEntryData> getMergedAndFilteredFluids(AbstractStorageTerminalScreen<?> screen) {
        String query = getSearchQuery(screen);
        List<com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData> curPatterns = TomsTerminalCraftingOverlay.getPatterns();
        if (lastFluidSource == clientFluids && lastFluidPatternsSource == curPatterns && java.util.Objects.equals(lastFluidQuery, query)) {
            return cachedMergedFluids;
        }
        lastFluidSource = clientFluids;
        lastFluidPatternsSource = curPatterns;
        lastFluidQuery = query;
        List<FluidNetworkSyncPayload.FluidEntryData> combined = new ArrayList<>(clientFluids);
        for (com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData p : TomsTerminalCraftingOverlay.getPatterns()) {
            if (!p.isFluidPattern()) continue;
            int fid = BuiltInRegistries.FLUID.getId(p.fluidOutput().getFluid());
            if (fid <= 0) continue;
            boolean exists = false;
            for (FluidNetworkSyncPayload.FluidEntryData e : combined) {
                if (e.fluidId() == fid) { exists = true; break; }
            }
            if (!exists) combined.add(new FluidNetworkSyncPayload.FluidEntryData(fid, 0L));
        }
        if (query.isEmpty()) { cachedMergedFluids = java.util.Collections.unmodifiableList(combined); return cachedMergedFluids; }
        boolean modSearch = query.startsWith("@");
        String term = modSearch ? query.substring(1).trim() : query;
        if (term.isEmpty()) { cachedMergedFluids = java.util.Collections.unmodifiableList(combined); return cachedMergedFluids; }
        List<FluidNetworkSyncPayload.FluidEntryData> filtered = new ArrayList<>();
        for (FluidNetworkSyncPayload.FluidEntryData entry : combined) {
            Fluid fluid = BuiltInRegistries.FLUID.byId(entry.fluidId());
            if (fluid == Fluids.EMPTY) continue;
            Identifier key = BuiltInRegistries.FLUID.getKey(fluid);
            if (modSearch) {
                if (key.getNamespace().toLowerCase(Locale.ROOT).contains(term)) filtered.add(entry);
            } else {
                String displayName = fluid.getFluidType().getDescription().getString().toLowerCase(Locale.ROOT);
                String path = key.getPath().toLowerCase(Locale.ROOT);
                if (displayName.contains(term) || path.contains(term)) filtered.add(entry);
            }
        }
        cachedMergedFluids = java.util.Collections.unmodifiableList(filtered);
        return cachedMergedFluids;
    }

    public record GridBounds(int x, int y, int w, int h) {
        public boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }
    public static GridBounds getStorageGridBounds(AbstractStorageTerminalScreen<?> screen) {
        int rows = 5;
        if (screen.getMenu() != null && screen.getMenu().storageSlotList != null)
            rows = Math.max(1, Math.max(screen.textureSlotCount, screen.getMenu().storageSlotList.size() / 9));
        int x = screen.leftPos + 4;
        int y = screen.topPos + 4;
        int w = screen.imageWidth - 8;
        int h = (screen.slotStartY + rows * 18) - 4;
        return new GridBounds(x, y, w, h);
    }
    public static void drawNativeScrollbar(GuiGraphicsExtractor g, int trackX, int trackY, int trackW, int trackH, int totalRows, int visibleRows, int scrollOffset) {
        g.fill(trackX, trackY, trackX + trackW, trackY + trackH, 0xFF8B8B8B);
        g.fill(trackX, trackY, trackX + trackW - 1, trackY + 1, 0xFF373737);
        g.fill(trackX, trackY, trackX + 1, trackY + trackH - 1, 0xFF373737);
        g.fill(trackX + 1, trackY + trackH - 1, trackX + trackW, trackY + trackH, 0xFFFFFFFF);
        g.fill(trackX + trackW - 1, trackY + 1, trackX + trackW, trackY + trackH, 0xFFFFFFFF);
        boolean canScroll = totalRows > visibleRows;
        int maxScroll = Math.max(0, totalRows - visibleRows);
        int thumbX = trackX + 1;
        int thumbY = trackY + 1 + (canScroll && maxScroll > 0 ? (int) ((double) scrollOffset / maxScroll * (trackH - 2 - 15)) : 0);
        net.minecraft.resources.Identifier sprite = net.minecraft.resources.Identifier.withDefaultNamespace(
            canScroll ? "container/creative_inventory/scroller" : "container/creative_inventory/scroller_disabled");
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sprite, thumbX, thumbY, 12, 15);
    }

    public static void drawGridBackdrop(GuiGraphicsExtractor g, GridBounds b) {
        g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 0xFFC6C6C6);
    }
    public static boolean isAnyOverlayGridOpen() {
        return fluidMode || chemicalMode || TomsTerminalCraftingOverlay.isMonitorOpen() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive();
    }
    public static void closeAllSecondaryViews() {
        TomsTerminalCraftingOverlay.closeMonitorModal();
        TomsTerminalProcessorOverlay.closeModal();
        TomsTerminalNetworkOverlay.closeModal();
    }
    public static void returnToSelectedStorageMode(StorageTerminalMenu menu) {
        closeAllSecondaryViews();
        if (!fluidMode && !chemicalMode) restoreItemSlots(menu); else hideItemSlots(menu);
    }
    private record TabRect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public static net.minecraft.client.renderer.Rect2i getExclusionArea(AbstractStorageTerminalScreen<?> screen) {
        TabRect tab = getTabBounds(screen);
        return new net.minecraft.client.renderer.Rect2i(tab.x(), tab.y(), tab.w(), tab.h());
    }

    private static TabRect getTabBounds(AbstractStorageTerminalScreen<?> screen) {
        int w = 44;
        int h = 18;
        int bx = Math.min(screen.width - w - 2, screen.leftPos + screen.imageWidth + 2);
        int by = Math.max(4, screen.topPos + 4);
        return new TabRect(bx, by, w, h);
    }

    static void hideItemSlots(StorageTerminalMenu menu) {
        if (menu == null) return;
        if (menu.itemListClientSorted != null && !menu.itemListClientSorted.isEmpty()) {
            if (savedSorted.isEmpty() || menu.itemListClientSorted.stream().anyMatch(t -> t != null && t.getQuantity() > 0L)) {
                savedSorted = new ArrayList<>(menu.itemListClientSorted);
            }
            menu.itemListClientSorted.clear();
        }
        if (menu.storageSlotList != null) {
            for (StorageTerminalMenu.SlotStorage slot : menu.storageSlotList) {
                slot.stack = null;
            }
        }
    }

    static void restoreItemSlots(StorageTerminalMenu menu) {
        if (menu == null) return;
        if (menu.itemListClientSorted != null) {
            if (!savedSorted.isEmpty()) {
                menu.itemListClientSorted.clear();
                menu.itemListClientSorted.addAll(savedSorted);
                savedSorted = List.of();
            } else if (menu.itemListClient != null && !menu.itemListClient.isEmpty()) {
                menu.itemListClientSorted.clear();
                menu.itemListClientSorted.addAll(menu.itemListClient);
            }
            menu.scrollTo(0.0f);
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
            restoreItemSlots(screen.getMenu());
            fluidMode = false;
            chemicalMode = false;
            if (hasMekanism()) com.wizardon007.tomsdigitalstorage.mekanism.TomsTerminalChemicalOverlay.clearCache();
            clientFluids = List.of();
            savedSorted = List.of();
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (isAnyOverlayGridOpen() && event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
            double mx = event.getMouseX();
            double my = event.getMouseY();
            if (mx >= screen.leftPos && mx < screen.leftPos + screen.imageWidth
                && my >= screen.topPos && my < screen.topPos + screen.imageHeight) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (isAnyOverlayGridOpen() && event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
            hideItemSlots(screen.getMenu());
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onRenderTabButtonTooltip(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        if (TomsTerminalCraftingOverlay.isCraftRequestOpen()) return;
        if (getTabBounds(screen).contains(event.getMouseX(), event.getMouseY())) {
            boolean secondary = TomsTerminalCraftingOverlay.isMonitorOpen() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive();
            String title = chemicalMode ? "Chemicals Storage" : (fluidMode ? "Fluids Storage" : "Items Storage");
            String hint = secondary ? "Click to return to " + title : (hasMekanism() ? "Click to cycle: Items -> Fluids -> Chemicals" : "Click to cycle: Items <-> Fluids");
            TomsTerminalProcessorOverlay.drawTopTooltip(event.getGuiGraphics(), Minecraft.getInstance().font, List.of(Component.literal(title), Component.literal(hint).withStyle(ChatFormatting.GRAY)), event.getMouseX(), event.getMouseY(), screen.width, screen.height);
        }
    }

    private static void drawTabButton(GuiGraphicsExtractor graphics, AbstractStorageTerminalScreen<?> screen, int mouseX, int mouseY) {
        TabRect tab = getTabBounds(screen);
        int tx = tab.x();
        int ty = tab.y();
        boolean hovered = mouseX >= tx && mouseX < tx + tab.w() && mouseY >= ty && mouseY < ty + tab.h();
        graphics.fill(tx, ty, tx + tab.w(), ty + tab.h(), 0xFF000000);
        boolean secondary = TomsTerminalCraftingOverlay.isMonitorOpen() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive();
        boolean active = !secondary;
        graphics.fill(tx + 1, ty + 1, tx + tab.w() - 1, ty + tab.h() - 1, active ? (hovered ? 0xFF6E98D0 : 0xFF5A82B8) : (hovered ? 0xFF7E98C2 : 0xFF6B6B6B));
        graphics.fill(tx + 1, ty + 1, tx + tab.w() - 2, ty + 2, active ? 0xFFB8D8FF : (hovered ? 0xFFB8D0F8 : 0xFFA8A8A8));
        String tabText = chemicalMode ? "Chem" : (fluidMode ? "Fluids" : "Items");
        Component label = Component.literal(tabText);
        graphics.text(Minecraft.getInstance().font, label, tx + (tab.w() - Minecraft.getInstance().font.width(label)) / 2, ty + (tab.h() - 8) / 2, 0xFFFFFFFF, true);

    }

    @SubscribeEvent
    public static void onForegroundRender(ScreenEvent.Render.Foreground event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();

        drawTabButton(graphics, screen, mouseX, mouseY);

        if (screen.getMenu() == null) return;

        long now = System.currentTimeMillis();
        long syncInterval = fluidMode ? 500L : 1000L;
        if (now - lastSyncMs >= syncInterval) {
            lastSyncMs = now;
            FluidNetworkSyncPayload.requestSync();
        }

        if (TomsTerminalCraftingOverlay.isMonitorOpen() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive()) return;
        if (chemicalMode && hasMekanism()) {
            hideItemSlots(screen.getMenu());
            com.wizardon007.tomsdigitalstorage.mekanism.TomsTerminalChemicalOverlay.tickSyncIfNeeded();
            com.wizardon007.tomsdigitalstorage.mekanism.TomsTerminalChemicalOverlay.renderChemicalGrid(graphics, screen, mouseX, mouseY);
            return;
        }
        if (!fluidMode) return;

        hideItemSlots(screen.getMenu());

        int cols = 9;
        int rows = Math.max(1, Math.max(screen.textureSlotCount, screen.getMenu().storageSlotList.size() / 9));
        int startX = screen.leftPos + screen.slotStartX;
        int startY = screen.topPos + screen.slotStartY;

        List<FluidNetworkSyncPayload.FluidEntryData> visibleFluids = getMergedAndFilteredFluids(screen);

        if (visibleFluids.isEmpty()) {
            String emptyMsg = clientFluids.isEmpty() ? "No fluids stored on network" : "No matching fluids";
            graphics.text(
                Minecraft.getInstance().font,
                Component.literal(emptyMsg).withStyle(ChatFormatting.DARK_GRAY),
                startX + 4,
                startY + 4,
                0xFF404040,
                false
            );
            return;
        }

        int hoveredIdx = -1;
        int maxCells = rows * cols;
        for (int i = 0; i < Math.min(maxCells, visibleFluids.size()); i++) {
            FluidNetworkSyncPayload.FluidEntryData entry = visibleFluids.get(i);
            Fluid fluid = BuiltInRegistries.FLUID.byId(entry.fluidId());
            com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData craftPattern = TomsTerminalCraftingOverlay.findFluidPattern(fluid);
            if (fluid == Fluids.EMPTY || (entry.amountMb() <= 0 && craftPattern == null)) continue;

            int col = i % cols;
            int row = i / cols;
            int sx = startX + col * 18 + 1;
            int sy = startY + row * 18 + 1;

            var fluidModel = Minecraft.getInstance().getModelManager()
                .getFluidStateModelSet()
                .get(fluid.defaultFluidState());
            TextureAtlasSprite sprite = fluidModel.stillMaterial().sprite();
            int tint = fluid.isSame(Fluids.WATER)
                ? 0xFF3F76E4
                : (fluidModel.tintSource() != null
                    ? (0xFF000000 | fluidModel.tintSource().color(fluid.defaultFluidState().createLegacyBlock()))
                    : 0xFFFFFFFF);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, sx, sy, 16, 16, tint);

            if (craftPattern != null) {
                graphics.pose().pushMatrix();
                float pScale = 0.75f;
                graphics.pose().scale(pScale, pScale);
                graphics.text(Minecraft.getInstance().font, Component.literal("+").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), (int) ((sx + 1) / pScale), (int) ((sy + 1) / pScale), 0xFFFFFFFF, true);
                graphics.pose().popMatrix();
            }
            if (!TomsTerminalCraftingOverlay.isModalActive() && mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
                graphics.fill(sx, sy, sx + 16, sy + 16, 0x80FFFFFF);
                hoveredIdx = i;
            }
            if (entry.amountMb() > 0) {
                graphics.pose().pushMatrix();
                float scale = 0.5f;
                graphics.pose().scale(scale, scale);
                String label = formatBuckets(entry.amountMb());
                int tx = (int) ((sx + 16) / scale) - Minecraft.getInstance().font.width(label);
                int ty = (int) ((sy + 12) / scale);
                graphics.text(Minecraft.getInstance().font, Component.literal(label), tx, ty, 0xFFFFFFFF, true);
                graphics.pose().popMatrix();
            }
        }

        if (hoveredIdx >= 0 && !TomsTerminalCraftingOverlay.isModalActive()) {
            FluidNetworkSyncPayload.FluidEntryData entry = visibleFluids.get(hoveredIdx);
            Fluid fluid = BuiltInRegistries.FLUID.byId(entry.fluidId());
            com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData craftPattern = TomsTerminalCraftingOverlay.findFluidPattern(fluid);
            String fmtMb = NumberFormat.getNumberInstance(Locale.US).format(entry.amountMb());
            List<Component> tip = new ArrayList<>();
            tip.add(fluid.getFluidType().getDescription());
            tip.add(Component.literal("Stored: " + fmtMb + " mB (" + formatBuckets(entry.amountMb()) + ")").withStyle(ChatFormatting.AQUA));
            if (craftPattern != null) {
                tip.add(Component.literal("+ Craftable via Network Processor").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(entry.amountMb() == 0 ? "Click to request craft" : "Middle-Click (or Alt+Click) to request craft").withStyle(ChatFormatting.DARK_AQUA));
            }
            tip.add(Component.literal("Click with Bucket or Fluid Tank to fill/drain").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Right-click empty hand to pull & fill Bucket").withStyle(ChatFormatting.DARK_AQUA));
            graphics.setComponentTooltipForNextFrame(Minecraft.getInstance().font, tip, event.getMouseX(), event.getMouseY());
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void onMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        if (getTabBounds(screen).contains(event.getMouseX(), event.getMouseY())) {
            if (TomsTerminalCraftingOverlay.isMonitorOpen() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive()) {
                returnToSelectedStorageMode(screen.getMenu());
                if (fluidMode) FluidNetworkSyncPayload.requestSync();
                if (chemicalMode && hasMekanism()) com.wizardon007.tomsdigitalstorage.mekanism.TomsTerminalChemicalOverlay.requestSync();
            } else if (!fluidMode && !chemicalMode) {
                fluidMode = true;
                hideItemSlots(screen.getMenu());
                FluidNetworkSyncPayload.requestSync();
            } else if (fluidMode) {
                fluidMode = false;
                if (hasMekanism()) {
                    chemicalMode = true;
                    com.wizardon007.tomsdigitalstorage.mekanism.TomsTerminalChemicalOverlay.requestSync();
                } else {
                    restoreItemSlots(screen.getMenu());
                }
            } else {
                chemicalMode = false;
                restoreItemSlots(screen.getMenu());
            }
            event.setCanceled(true);
            return;
        }
        if (TomsTerminalCraftingOverlay.isMonitorOpen() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive()) return;
        if (chemicalMode && hasMekanism()) {
            if (com.wizardon007.tomsdigitalstorage.mekanism.TomsTerminalChemicalOverlay.handleGridClick(screen, event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
            }
            return;
        }
        if (!fluidMode) return;
        if (event.getButton() == 1 && Minecraft.getInstance().hasShiftDown()) {
            var hoveredSlot = screen.hoveredSlot;
            if (hoveredSlot != null && hoveredSlot.hasItem()) {
                ItemStack stack = hoveredSlot.getItem();
                boolean isFilledBucket = stack.is(net.minecraft.world.item.Items.MILK_BUCKET)
                    || (stack.getItem() instanceof net.minecraft.world.item.BucketItem b && b.content != Fluids.EMPTY);
                boolean isFilledFluidContainer = false;
                if (!isFilledBucket && !(stack.getItem() instanceof net.minecraft.world.item.BucketItem)) {
                    var fh = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack).getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
                    if (fh != null) {
                        for (int i = 0; i < fh.size(); i++) {
                            if (!fh.getResource(i).isEmpty() && fh.getAmountAsLong(i) > 0L) { isFilledFluidContainer = true; break; }
                        }
                    }
                }
                if (isFilledBucket || isFilledFluidContainer) {
                    FluidNetworkSyncPayload.drainInventorySlot(hoveredSlot.index);
                    event.setCanceled(true);
                    return;
                }
            }
        }
        int cols = 9;
        int rows = Math.max(1, Math.max(screen.textureSlotCount, screen.getMenu().storageSlotList.size() / 9));
        int startX = screen.leftPos + screen.slotStartX;
        int startY = screen.topPos + screen.slotStartY;
        int relX = (int) event.getMouseX() - startX;
        int relY = (int) event.getMouseY() - startY;
        if (relX >= 0 && relX < cols * 18 && relY >= 0 && relY < rows * 18) {
            if (TomsTerminalCraftingOverlay.isModalActive()) return;
            List<FluidNetworkSyncPayload.FluidEntryData> visibleFluids = getMergedAndFilteredFluids(screen);
            int idx = (relY / 18) * cols + (relX / 18);
            if (idx >= 0 && idx < visibleFluids.size()) {
                FluidNetworkSyncPayload.FluidEntryData entry = visibleFluids.get(idx);
                Fluid f = BuiltInRegistries.FLUID.byId(entry.fluidId());
                com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData craftPattern = TomsTerminalCraftingOverlay.findFluidPattern(f);
                boolean triggerCraft = craftPattern != null && ((entry.amountMb() == 0 && event.getButton() == 0) || event.getButton() == 2 || (event.getButton() == 0 && Minecraft.getInstance().hasAltDown()));
                if (triggerCraft) {
                    TomsTerminalCraftingOverlay.openExternalCraftModal(craftPattern);
                    event.setCanceled(true);
                    return;
                }
            }
            int targetFluidId = (idx >= 0 && idx < visibleFluids.size()) ? visibleFluids.get(idx).fluidId() : 0;
            FluidNetworkSyncPayload.clickFluid(targetFluidId, event.getButton());
            event.setCanceled(true);
        }
    }
                    private static String formatBuckets(long mb) {
                    if (mb >= 1_000_000L) return String.format(Locale.US, "%.1fKB", mb / 1_000_000.0);
                    if (mb >= 1_000L) return (mb / 1_000L) + "B";
                    return mb + "mB";
                    }
                    }