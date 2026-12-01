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
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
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

    private static List<FluidNetworkSyncPayload.FluidEntryData> getFilteredFluids(AbstractStorageTerminalScreen<?> screen) {
        String query = getSearchQuery(screen);
        if (query.isEmpty()) {
            return clientFluids;
        }
        boolean modSearch = query.startsWith("@");
        String term = modSearch ? query.substring(1).trim() : query;
        if (term.isEmpty()) {
            return clientFluids;
        }

        List<FluidNetworkSyncPayload.FluidEntryData> filtered = new ArrayList<>();
        for (FluidNetworkSyncPayload.FluidEntryData entry : clientFluids) {
            if (entry.amountMb() <= 0) continue;
            Fluid fluid = BuiltInRegistries.FLUID.byId(entry.fluidId());
            if (fluid == Fluids.EMPTY) continue;

            Identifier key = BuiltInRegistries.FLUID.getKey(fluid);
            if (modSearch) {
                if (key.getNamespace().toLowerCase(Locale.ROOT).contains(term)) {
                    filtered.add(entry);
                }
            } else {
                String displayName = fluid.getFluidType().getDescription().getString().toLowerCase(Locale.ROOT);
                String path = key.getPath().toLowerCase(Locale.ROOT);
                if (displayName.contains(term) || path.contains(term)) {
                    filtered.add(entry);
                }
            }
        }
        return filtered;
    }

    private record TabRect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static TabRect getTabBounds(AbstractStorageTerminalScreen<?> screen) {
        int w = 44;
        int h = 18;
        int bx = Math.min(screen.width - w - 2, screen.getGuiLeft() + screen.getXSize() + 2);
        int by = Math.max(4, screen.getGuiTop() + 4);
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
            if (mx >= screen.getGuiLeft() && mx < screen.getGuiLeft() + screen.getXSize()
                && my >= screen.getGuiTop() && my < screen.getGuiTop() + screen.getYSize()) {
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

    @SubscribeEvent
    public static void onForegroundRender(ContainerScreenEvent.Render.Foreground event) {
        if (!fluidMode || !(event.getContainerScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        if (screen.getMenu() == null) return;

        hideItemSlots(screen.getMenu());

        long now = System.currentTimeMillis();
        if (now - lastSyncMs >= 500L) {
            lastSyncMs = now;
            FluidNetworkSyncPayload.requestSync();
        }

        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        int relMouseX = event.getMouseX() - screen.getGuiLeft();
        int relMouseY = event.getMouseY() - screen.getGuiTop();

        int cols = 9;
        int rows = Math.max(1, screen.textureSlotCount);
        int startX = screen.slotStartX;
        int startY = screen.slotStartY;

        List<FluidNetworkSyncPayload.FluidEntryData> visibleFluids = getFilteredFluids(screen);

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
            if (fluid == Fluids.EMPTY || entry.amountMb() <= 0) continue;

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

            if (relMouseX >= sx && relMouseX < sx + 16 && relMouseY >= sy && relMouseY < sy + 16) {
                graphics.fill(sx, sy, sx + 16, sy + 16, 0x80FFFFFF);
                hoveredIdx = i;
            }

            graphics.pose().pushMatrix();
            float scale = 0.5f;
            graphics.pose().scale(scale, scale);
            String label = formatBuckets(entry.amountMb());
            int tx = (int) ((sx + 16) / scale) - Minecraft.getInstance().font.width(label);
            int ty = (int) ((sy + 12) / scale);
            graphics.text(Minecraft.getInstance().font, Component.literal(label), tx, ty, 0xFFFFFFFF, true);
            graphics.pose().popMatrix();
        }

        if (hoveredIdx >= 0) {
            FluidNetworkSyncPayload.FluidEntryData entry = visibleFluids.get(hoveredIdx);
            Fluid fluid = BuiltInRegistries.FLUID.byId(entry.fluidId());
            String fmtMb = NumberFormat.getNumberInstance(Locale.US).format(entry.amountMb());
            graphics.setComponentTooltipForNextFrame(
                Minecraft.getInstance().font,
                List.of(
                    fluid.getFluidType().getDescription(),
                    Component.literal("Stored: " + fmtMb + " mB (" + formatBuckets(entry.amountMb()) + ")").withStyle(ChatFormatting.AQUA),
                    Component.literal("Click with Bucket to fill/drain").withStyle(ChatFormatting.GRAY),
                    Component.literal("Right-click empty hand to pull & fill Bucket").withStyle(ChatFormatting.DARK_AQUA)
                    ),
                    event.getMouseX(),
                    event.getMouseY()
                    );
                    }
                    }
                    @SubscribeEvent
                    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
                    if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
                    GuiGraphicsExtractor graphics = event.getGuiGraphics();
                    TabRect tab = getTabBounds(screen);
                    boolean hovered = tab.contains(event.getMouseX(), event.getMouseY());
                    graphics.nextStratum();
                    graphics.fill(tab.x(), tab.y(), tab.x() + tab.w(), tab.y() + tab.h(), 0xFF000000);
                    graphics.fill(tab.x() + 1, tab.y() + 1, tab.x() + tab.w() - 1, tab.y() + tab.h() - 1, hovered ? 0xFF7E98C2 : 0xFF6B6B6B);
                    graphics.fill(tab.x() + 1, tab.y() + 1, tab.x() + tab.w() - 2, tab.y() + 2, hovered ? 0xFFB8D0F8 : 0xFFA8A8A8);
                    Component label = Component.literal(fluidMode ? "Items" : "Fluids");
                    int textX = tab.x() + (tab.w() - Minecraft.getInstance().font.width(label)) / 2;
                    int textY = tab.y() + (tab.h() - 8) / 2;
                    graphics.text(Minecraft.getInstance().font, label, textX, textY, 0xFFFFFFFF, true);
                    }
                    @SubscribeEvent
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
                    var hoveredSlot = screen.getSlotUnderMouse();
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
                    int rows = Math.max(1, screen.textureSlotCount);
                    int startX = screen.getGuiLeft() + screen.slotStartX;
                    int startY = screen.getGuiTop() + screen.slotStartY;
                    int relX = (int) event.getMouseX() - startX;
                    int relY = (int) event.getMouseY() - startY;
                    if (relX >= 0 && relX < cols * 18 && relY >= 0 && relY < rows * 18) {
                    List<FluidNetworkSyncPayload.FluidEntryData> visibleFluids = getFilteredFluids(screen);
                    int idx = (relY / 18) * cols + (relX / 18);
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