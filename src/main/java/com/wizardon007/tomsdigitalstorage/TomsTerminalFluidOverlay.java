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

    public static boolean isFluidMode() {
        return fluidMode;
    }
    private static List<FluidNetworkSyncPayload.FluidEntryData> clientFluids = List.of();
    private static List<TerminalItemStack> savedSorted = List.of();
    private static long lastSyncMs = 0L;
    private static Field searchFieldRef;

    public static void updateClientFluids(List<FluidNetworkSyncPayload.FluidEntryData> fluids) {
        clientFluids = fluids;
        lastSyncMs = System.currentTimeMillis();
    }

    private static String getSearchQuery(AbstractStorageTerminalScreen<?> screen) {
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

    private static List<FluidNetworkSyncPayload.FluidEntryData> getMergedAndFilteredFluids(AbstractStorageTerminalScreen<?> screen) {
        List<FluidNetworkSyncPayload.FluidEntryData> combined = new ArrayList<>(clientFluids);
        for (NetworkCraftingPayload.CraftablePatternData p : TomsTerminalCraftingOverlay.getPatterns()) {
            if (!p.isFluidPattern()) continue;
            int fid = BuiltInRegistries.FLUID.getId(p.fluidOutput().getFluid());
            if (fid <= 0) continue;
            boolean exists = false;
            for (FluidNetworkSyncPayload.FluidEntryData e : combined) {
                if (e.fluidId() == fid) { exists = true; break; }
            }
            if (!exists) combined.add(new FluidNetworkSyncPayload.FluidEntryData(fid, 0L));
        }
        String query = getSearchQuery(screen);
        if (query.isEmpty()) return combined;
        boolean modSearch = query.startsWith("@");
        String term = modSearch ? query.substring(1).trim() : query;
        if (term.isEmpty()) return combined;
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
        return filtered;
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

    private static void hideItemSlots(StorageTerminalMenu menu) {
        if (menu == null) return;
        if (menu.itemListClientSorted != null && !menu.itemListClientSorted.isEmpty()) {
            savedSorted = new ArrayList<>(menu.itemListClientSorted);
            menu.itemListClientSorted.clear();
        }
        if (menu.storageSlotList != null) {
            for (StorageTerminalMenu.SlotStorage slot : menu.storageSlotList) {
                slot.stack = null;
            }
        }
    }

    private static void restoreItemSlots(StorageTerminalMenu menu) {
        if (menu == null) return;
        if (menu.itemListClientSorted != null && !savedSorted.isEmpty()) {
            menu.itemListClientSorted.clear();
            menu.itemListClientSorted.addAll(savedSorted);
            savedSorted = List.of();
            menu.scrollTo(0.0f);
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
            restoreItemSlots(screen.getMenu());
            fluidMode = false;
            clientFluids = List.of();
            savedSorted = List.of();
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (fluidMode && event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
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
        if (fluidMode && event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
            hideItemSlots(screen.getMenu());
        }
    }

    private static void drawTabButton(GuiGraphicsExtractor graphics, AbstractStorageTerminalScreen<?> screen, int mouseX, int mouseY) {
        TabRect tab = getTabBounds(screen);
        int tx = tab.x();
        int ty = tab.y();
        boolean hovered = mouseX >= tx && mouseX < tx + tab.w() && mouseY >= ty && mouseY < ty + tab.h();
        graphics.fill(tx, ty, tx + tab.w(), ty + tab.h(), 0xFF000000);
        graphics.fill(tx + 1, ty + 1, tx + tab.w() - 1, ty + tab.h() - 1, hovered ? 0xFF7E98C2 : 0xFF6B6B6B);
        graphics.fill(tx + 1, ty + 1, tx + tab.w() - 2, ty + 2, hovered ? 0xFFB8D0F8 : 0xFFA8A8A8);
        Component label = Component.literal(fluidMode ? "Items" : "Fluids");
        int textX = tx + (tab.w() - Minecraft.getInstance().font.width(label)) / 2;
        int textY = ty + (tab.h() - 8) / 2;
        graphics.text(Minecraft.getInstance().font, label, textX, textY, 0xFFFFFFFF, true);
    }

    @SubscribeEvent
    public static void onForegroundRender(ScreenEvent.Render.Foreground event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();

        drawTabButton(graphics, screen, mouseX, mouseY);

        if (!fluidMode || screen.getMenu() == null) return;

        hideItemSlots(screen.getMenu());

        long now = System.currentTimeMillis();
        if (now - lastSyncMs >= 500L) {
            lastSyncMs = now;
            FluidNetworkSyncPayload.requestSync();
        }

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
            NetworkCraftingPayload.CraftablePatternData craftPattern = TomsTerminalCraftingOverlay.findFluidPattern(fluid);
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
            NetworkCraftingPayload.CraftablePatternData craftPattern = TomsTerminalCraftingOverlay.findFluidPattern(fluid);
            String fmtMb = NumberFormat.getNumberInstance(Locale.US).format(entry.amountMb());
            List<Component> tip = new ArrayList<>();
            tip.add(fluid.getFluidType().getDescription());
            tip.add(Component.literal("Stored: " + fmtMb + " mB (" + formatBuckets(entry.amountMb()) + ")").withStyle(ChatFormatting.AQUA));
            if (craftPattern != null) {
                tip.add(Component.literal("+ Craftable via Network Processor").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(entry.amountMb() == 0 ? "Click to request craft" : "Middle-Click (or Alt+Click) to request craft").withStyle(ChatFormatting.DARK_AQUA));
            }
            tip.add(Component.literal("Click with Bucket to fill/drain").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Right-click empty hand to pull & fill Bucket").withStyle(ChatFormatting.DARK_AQUA));
            graphics.setComponentTooltipForNextFrame(Minecraft.getInstance().font, tip, event.getMouseX(), event.getMouseY());
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void onMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        if (getTabBounds(screen).contains(event.getMouseX(), event.getMouseY())) {
            fluidMode = !fluidMode;
            if (fluidMode) {
                hideItemSlots(screen.getMenu());
                FluidNetworkSyncPayload.requestSync();
            } else {
                restoreItemSlots(screen.getMenu());
            }
            event.setCanceled(true);
            return;
        }
        if (!fluidMode) return;
        if (event.getButton() == 1 && Minecraft.getInstance().hasShiftDown()) {
            var hoveredSlot = screen.hoveredSlot;
            if (hoveredSlot != null && hoveredSlot.hasItem()) {
                ItemStack stack = hoveredSlot.getItem();
                if (stack.is(net.minecraft.world.item.Items.MILK_BUCKET)
                    || (stack.getItem() instanceof net.minecraft.world.item.BucketItem b
                        && b.content != Fluids.EMPTY)) {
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
                NetworkCraftingPayload.CraftablePatternData craftPattern = TomsTerminalCraftingOverlay.findFluidPattern(f);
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