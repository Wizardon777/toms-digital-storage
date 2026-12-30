package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.screen.AbstractStorageTerminalScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID, value = Dist.CLIENT)
public final class TomsTerminalProcessorOverlay {
    private static boolean modalOpen = false;
    private static int scrollOffset = 0;
    private static String searchFilter = "";
    private static boolean searchFocused = false;
    private static long lastSyncMs = 0L;
    private static boolean draggingScrollbar = false;
    private static List<ProcessorTerminalPayload.ProcessorEntry> entries = List.of();
    private static List<ProcessorTerminalPayload.ProcessorEntry> lastBuiltEntries = null;
    private static String lastBuiltFilter = null;
    private static List<DisplayRow> cachedDisplayRows = List.of();

    private TomsTerminalProcessorOverlay() {}

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    private record IndexedCard(ProcessorTerminalPayload.ProcessorEntry entry, int slotIdx, ItemStack stack) {}
    private sealed interface DisplayRow permits GroupHeaderRow, ProcessorSlotsRow, FilteredCardsRow {}
    private record GroupHeaderRow(String name, ItemStack icon, int count) implements DisplayRow {}
    private record ProcessorSlotsRow(ProcessorTerminalPayload.ProcessorEntry entry, int indexInGroup, int slotOffset) implements DisplayRow {}
    private record FilteredCardsRow(List<IndexedCard> cards) implements DisplayRow {}

    public static boolean isModalActive() { return modalOpen; }
    public static void closeModal() { modalOpen = false; draggingScrollbar = false; searchFocused = false; }
    public static void updateEntries(List<ProcessorTerminalPayload.ProcessorEntry> list) {
        entries = list != null ? list : List.of();
        lastSyncMs = System.currentTimeMillis();
    }

    public static Rect2i getExclusionArea(AbstractStorageTerminalScreen<?> screen) {
        Rect r = getButtonBounds(screen);
        return new Rect2i(r.x(), r.y(), r.w(), r.h());
    }

    private static Rect getButtonBounds(AbstractStorageTerminalScreen<?> screen) {
        int btnW = 44, btnH = 18;
        int bx = Math.min(screen.width - btnW - 2, screen.leftPos + screen.imageWidth + 2);
        int by = Math.max(4, screen.topPos + 4) + 40;
        return new Rect(bx, by, btnW, btnH);
    }

    private static Rect getModalBounds(AbstractStorageTerminalScreen<?> screen) {
        TomsTerminalFluidOverlay.GridBounds b = TomsTerminalFluidOverlay.getStorageGridBounds(screen);
        return new Rect(b.x(), b.y(), b.w(), b.h());
    }

    private static int getVisibleRows(Rect modal) { return Math.max(1, (modal.h() - 20) / 18); }

    private static boolean cardMatchesQuery(ItemStack c, String q) {
        if (c.isEmpty()) return false;
        if (c.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
        PunchCardData data = c.get(ModDataComponents.PUNCH_CARD_DATA.get());
        if (data == null) return false;
        if (!data.output().isEmpty() && data.output().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
        if (data.extraOutputs().stream().anyMatch(eo -> !eo.isEmpty() && eo.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))) return true;
        if (data.fluidOutputs().stream().anyMatch(fo -> !fo.isEmpty() && fo.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))) return true;
        return false;
    }

    private static List<DisplayRow> buildFilteredRows() {
        if (lastBuiltEntries == entries && java.util.Objects.equals(lastBuiltFilter, searchFilter)) {
            return cachedDisplayRows;
        }
        lastBuiltEntries = entries;
        lastBuiltFilter = searchFilter;
        String q = searchFilter.trim().toLowerCase(Locale.ROOT);
        Map<String, List<ProcessorTerminalPayload.ProcessorEntry>> groupedAll = new LinkedHashMap<>();
        Map<String, List<IndexedCard>> groupedFiltered = new LinkedHashMap<>();
        Map<String, ItemStack> groupIcons = new LinkedHashMap<>();
        Map<String, Integer> groupCounts = new LinkedHashMap<>();
        for (ProcessorTerminalPayload.ProcessorEntry e : entries) {
            if (!e.targetIcon().isEmpty()) groupIcons.putIfAbsent(e.groupName(), e.targetIcon());
            if (q.isEmpty() || e.groupName().toLowerCase(Locale.ROOT).contains(q)) {
                groupedAll.computeIfAbsent(e.groupName(), k -> new ArrayList<>()).add(e);
                groupCounts.merge(e.groupName(), 1, Integer::sum);
            } else {
                List<IndexedCard> matchedCards = new ArrayList<>();
                for (int idx = 0; idx < e.cards().size(); idx++) {
                    ItemStack c = e.cards().get(idx);
                    if (cardMatchesQuery(c, q)) matchedCards.add(new IndexedCard(e, idx, c));
                }
                if (!matchedCards.isEmpty()) {
                    groupedFiltered.computeIfAbsent(e.groupName(), k -> new ArrayList<>()).addAll(matchedCards);
                    groupCounts.merge(e.groupName(), 1, Integer::sum);
                }
            }
        }
        List<DisplayRow> rows = new ArrayList<>();
        java.util.Set<String> allGroups = new java.util.LinkedHashSet<>();
        allGroups.addAll(groupedAll.keySet());
        allGroups.addAll(groupedFiltered.keySet());
        for (String gName : allGroups) {
            rows.add(new GroupHeaderRow(gName, groupIcons.getOrDefault(gName, ItemStack.EMPTY), groupCounts.getOrDefault(gName, 1)));
            List<ProcessorTerminalPayload.ProcessorEntry> fullList = groupedAll.get(gName);
            if (fullList != null) {
                for (int i = 0; i < fullList.size(); i++) {
                    ProcessorTerminalPayload.ProcessorEntry pe = fullList.get(i);
                    int totalCards = Math.max(8, pe.cards().size());
                    for (int off = 0; off < totalCards; off += 8) rows.add(new ProcessorSlotsRow(pe, i + 1, off));
                }
            }
            List<IndexedCard> fCards = groupedFiltered.get(gName);
            if (fCards != null) {
                for (int off = 0; off < fCards.size(); off += 8) {
                    rows.add(new FilteredCardsRow(fCards.subList(off, Math.min(fCards.size(), off + 8))));
                }
            }
        }
        cachedDisplayRows = java.util.Collections.unmodifiableList(rows);
        return cachedDisplayRows;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderProcButtonTooltip(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        if (TomsTerminalCraftingOverlay.isCraftRequestOpen()) return;
        Rect btn = getButtonBounds(screen);
        if (btn.contains(event.getMouseX(), event.getMouseY())) {
            drawTopTooltip(event.getGuiGraphics(), Minecraft.getInstance().font, List.of(
                Component.literal("Processor Terminal"),
                Component.literal("View & edit all connected Processor slots grouped by name").withStyle(ChatFormatting.GRAY)
            ), event.getMouseX(), event.getMouseY(), screen.width, screen.height);
        }
    }

    @SubscribeEvent
    public static void onForegroundRender(ScreenEvent.Render.Foreground event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        drawButton(event.getGuiGraphics(), Minecraft.getInstance().font, getButtonBounds(screen), "Proc", event.getMouseX(), event.getMouseY(), modalOpen ? 0xFF5A82B8 : 0xFF9E9E9E, true);
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int mouseX = event.getMouseX(), mouseY = event.getMouseY();

        if (modalOpen && System.currentTimeMillis() - lastSyncMs > 1000L) {
            lastSyncMs = System.currentTimeMillis();
            ProcessorTerminalPayload.requestSync();
        }

        if (!modalOpen) return;

        Rect modal = getModalBounds(screen);
        TomsTerminalFluidOverlay.drawGridBackdrop(graphics, new TomsTerminalFluidOverlay.GridBounds(modal.x(), modal.y(), modal.w(), modal.h()));
        graphics.fill(screen.leftPos + 7, screen.topPos + 4, screen.leftPos + 80, screen.topPos + 16, 0xFFC6C6C6);
        graphics.text(font, Component.literal("Processors"), screen.leftPos + 8, screen.topPos + 6, 0xFF404040, false);

        int bx = screen.leftPos + 82, by = screen.topPos + 4, bw = 87, bh = 12;
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF8B8B8B);
        graphics.fill(bx, by, bx + bw - 1, by + 1, 0xFF373737);
        graphics.fill(bx, by, bx + 1, by + bh - 1, 0xFF373737);
        graphics.fill(bx + 1, by + bh - 1, bx + bw, by + bh, 0xFFFFFFFF);
        graphics.fill(bx + bw - 1, by + 1, bx + bw, by + bh, 0xFFFFFFFF);

        int searchX = bx + 2, searchY = by + 2, searchW = bw - 4;
        boolean blink = searchFocused && ((System.currentTimeMillis() / 500L) % 2L == 0L);
        String dispSearch = searchFilter + (blink ? "_" : "");
        if (!dispSearch.isEmpty()) {
            graphics.text(font, Component.literal(font.plainSubstrByWidth(dispSearch, searchW - 4)), searchX, searchY, 0xFFFFFFFF, true);
        }

        int boxX = modal.x() + 3, boxY = screen.topPos + screen.slotStartY, boxW = modal.w() - 21, boxH = (modal.y() + modal.h()) - boxY;
        drawSunkenBox(graphics, boxX, boxY, boxW, boxH);

        List<DisplayRow> rows = buildFilteredRows();
        int listX = boxX + 3, listY = boxY + 2, listW = boxW - 6;
        int visibleRows = Math.max(1, (boxH - 4) / 18);
        int rowH = Math.max(18, (boxH - 4) / visibleRows);
        int maxScroll = Math.max(0, rows.size() - visibleRows);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        ItemStack hoveredStack = ItemStack.EMPTY;
        List<Component> hoveredExtraTip = null;
        if (rows.isEmpty()) graphics.text(font, Component.literal("No processors found."), listX + 3, listY + 6, 0xFFFFFFFF, true);

        int slotStep = 18, slotsW = 8 * slotStep, slotsStartX = listX + (listW - slotsW) / 2;
        for (int r = 0; r < visibleRows; r++) {
            int idx = scrollOffset + r;
            if (idx >= rows.size()) break;
            int ry = listY + r * rowH;
            DisplayRow row = rows.get(idx);
            if (row instanceof GroupHeaderRow gh) {
                graphics.fill(slotsStartX, ry + 1, slotsStartX + slotsW, ry + rowH - 1, 0xFF5A6570);
                int tx = slotsStartX + 3;
                if (!gh.icon().isEmpty()) {
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(slotsStartX + 2, ry + 3);
                    graphics.pose().scale(0.75f, 0.75f);
                    graphics.item(gh.icon(), 0, 0);
                    graphics.pose().popMatrix();
                    tx += 14;
                }
                String label = gh.name() + " (" + gh.count() + ")";
                graphics.text(font, Component.literal(font.plainSubstrByWidth(label, slotsW - (tx - slotsStartX) - 2)), tx, ry + (rowH - 8) / 2, 0xFFFFFFFF, true);
            } else if (row instanceof ProcessorSlotsRow pr) {
                ProcessorTerminalPayload.ProcessorEntry pe = pr.entry();
                int off = pr.slotOffset();
                boolean twoRows = pe.cards().size() > 8;
                int bgTop = (twoRows && off == 8 && r > 0) ? ry : ry + 1;
                int bgBot = (twoRows && off == 0 && r + 1 < visibleRows) ? ry + rowH : ry + rowH - 1;
                graphics.fill(slotsStartX, bgTop, slotsStartX + slotsW, bgBot, 0x33000000);
                for (int s = 0; s < 8; s++) {
                    int cardIdx = off + s;
                    int sx = slotsStartX + s * slotStep, sy = ry + (rowH - 18) / 2;
                    drawNormalSlot(graphics, sx, sy);
                    ItemStack st = cardIdx < pe.cards().size() ? pe.cards().get(cardIdx) : ItemStack.EMPTY;
                    if (!st.isEmpty()) drawCompactItem(graphics, font, st, sx, sy);
                    if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                        graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x66FFFFFF);
                        hoveredStack = st;
                        hoveredExtraTip = List.of(Component.literal(pe.groupName() + " (#" + pr.indexInGroup() + ") - Card " + (cardIdx + 1)).withStyle(ChatFormatting.AQUA),
                            Component.literal(pe.pos().pos().toShortString() + " (" + pe.pos().dimension().identifier().getPath() + ")").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
            } else if (row instanceof FilteredCardsRow fr) {
                graphics.fill(slotsStartX, ry + 1, slotsStartX + slotsW, ry + rowH - 1, 0x33000000);
                for (int s = 0; s < fr.cards().size(); s++) {
                    IndexedCard ic = fr.cards().get(s);
                    int sx = slotsStartX + s * slotStep, sy = ry + (rowH - 18) / 2;
                    drawNormalSlot(graphics, sx, sy);
                    drawCompactItem(graphics, font, ic.stack(), sx, sy);
                    if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                        graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x66FFFFFF);
                        hoveredStack = ic.stack();
                        hoveredExtraTip = List.of(Component.literal(ic.entry().groupName() + " - Card " + (ic.slotIdx() + 1)).withStyle(ChatFormatting.AQUA),
                            Component.literal(ic.entry().pos().pos().toShortString() + " (" + ic.entry().pos().dimension().identifier().getPath() + ")").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
            }
        }
        int trackX = screen.leftPos + 173, trackY = screen.topPos + screen.slotStartY, trackW = 14, trackH = (modal.y() + modal.h()) - trackY;
        TomsTerminalFluidOverlay.drawNativeScrollbar(graphics, trackX, trackY, trackW, trackH, rows.size(), visibleRows, scrollOffset);

        ItemStack carried = screen.getMenu().getCarried();
        if (!carried.isEmpty()) {
            graphics.item(carried, mouseX - 8, mouseY - 8);
            graphics.itemDecorations(font, carried, mouseX - 8, mouseY - 8);
        }
        List<Component> tipLines = null;
        if (!hoveredStack.isEmpty()) {
            tipLines = new ArrayList<>(net.minecraft.client.gui.screens.Screen.getTooltipFromItem(Minecraft.getInstance(), hoveredStack));
            if (hoveredExtraTip != null) tipLines.addAll(hoveredExtraTip);
        } else if (hoveredExtraTip != null) {
            tipLines = hoveredExtraTip;
        }
        if (tipLines != null && !tipLines.isEmpty()) {
            drawTopTooltip(graphics, font, tipLines, mouseX, mouseY, screen.width, screen.height);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseClickPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        double mx = event.getMouseX(), my = event.getMouseY();
        int button = event.getButton();
        if (!modalOpen) {
            if (!TomsTerminalCraftingOverlay.isCraftRequestOpen() && getButtonBounds(screen).contains(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                TomsTerminalFluidOverlay.closeAllSecondaryViews();
                modalOpen = true; scrollOffset = 0; searchFocused = false;
                TomsTerminalFluidOverlay.hideItemSlots(screen.getMenu());
                ProcessorTerminalPayload.requestSync();
                event.setCanceled(true);
            }
            return;
        }
        if (getButtonBounds(screen).contains(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            event.setCanceled(true);
            return;
        }
        Rect modal = getModalBounds(screen);
        int searchX = screen.leftPos + 81, searchY = screen.topPos + 4, searchW = 89, searchH = 12;
        if (mx >= searchX && mx <= searchX + searchW && my >= searchY && my <= searchY + searchH) {
            searchFocused = true;
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) { searchFilter = ""; scrollOffset = 0; }
            event.setCanceled(true);
            return;
        }
        searchFocused = false;
        if (!modal.contains(mx, my)) return;
        int boxX = modal.x() + 3, boxY = screen.topPos + screen.slotStartY, boxW = modal.w() - 21, boxH = (modal.y() + modal.h()) - boxY;
        List<DisplayRow> rows = buildFilteredRows();
        int listX = boxX + 3, listY = boxY + 2, listW = boxW - 6;
        int visibleRows = Math.max(1, (boxH - 4) / 18);
        int rowH = Math.max(18, (boxH - 4) / visibleRows);
        int maxScroll = Math.max(0, rows.size() - visibleRows);
        if (rows.size() > visibleRows && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int trackX = screen.leftPos + 173, trackY = screen.topPos + screen.slotStartY, trackH = (modal.y() + modal.h()) - trackY;
            if (mx >= trackX && mx <= trackX + 14 && my >= trackY && my <= trackY + trackH) {
                draggingScrollbar = true;
                scrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (my - trackY) / (double) trackH)) * maxScroll);
                event.setCanceled(true);
                return;
            }
        }
        int slotStep = 18, slotsW = 8 * slotStep, slotsStartX = listX + (listW - slotsW) / 2;
        for (int r = 0; r < visibleRows; r++) {
            int idx = scrollOffset + r;
            if (idx >= rows.size()) continue;
            int ry = listY + r * rowH;
            if (rows.get(idx) instanceof ProcessorSlotsRow pr) {
                int off = pr.slotOffset();
                for (int s = 0; s < 8; s++) {
                    int sx = slotsStartX + s * slotStep, sy = ry + (rowH - 18) / 2;
                    if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                        ProcessorTerminalPayload.sendClickSlot(pr.entry().pos(), off + s, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                        event.setCanceled(true);
                        return;
                    }
                }
            } else if (rows.get(idx) instanceof FilteredCardsRow fr) {
                for (int s = 0; s < fr.cards().size(); s++) {
                    int sx = slotsStartX + s * slotStep, sy = ry + (rowH - 18) / 2;
                    if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                        IndexedCard ic = fr.cards().get(s);
                        ProcessorTerminalPayload.sendClickSlot(ic.entry().pos(), ic.slotIdx(), button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                        event.setCanceled(true);
                        return;
                    }
                }
            }
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseDragPre(ScreenEvent.MouseDragged.Pre event) {
        if (!modalOpen || !draggingScrollbar || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        Rect modal = getModalBounds(screen);
        List<DisplayRow> rows = buildFilteredRows();
        int visibleRows = getVisibleRows(modal), maxScroll = Math.max(0, rows.size() - visibleRows);
        int trackY = screen.topPos + screen.slotStartY, trackH = (modal.y() + modal.h()) - trackY;
        scrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (event.getMouseY() - trackY) / (double) trackH)) * maxScroll);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseReleasePre(ScreenEvent.MouseButtonReleased.Pre event) {
        if (draggingScrollbar) { draggingScrollbar = false; event.setCanceled(true); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseScrollPre(ScreenEvent.MouseScrolled.Pre event) {
        if (!modalOpen || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        Rect modal = getModalBounds(screen);
        if (!modal.contains(event.getMouseX(), event.getMouseY())) return;
        int maxScroll = Math.max(0, buildFilteredRows().size() - getVisibleRows(modal));
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + (event.getScrollDeltaY() < 0 ? 1 : -1)));
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        if (!modalOpen) return;
        int key = event.getKeyCode();
        if (key == GLFW.GLFW_KEY_ESCAPE) { closeModal(); return; }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!searchFilter.isEmpty()) { searchFilter = searchFilter.substring(0, searchFilter.length() - 1); scrollOffset = 0; }
            event.setCanceled(true);
            return;
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCharTypedPre(ScreenEvent.CharacterTyped.Pre event) {
        if (!modalOpen || !searchFocused) return;
        int cp = event.getCodePoint();
        if (cp >= 32 && cp != 127 && searchFilter.length() < 32) { searchFilter += Character.toString(cp); scrollOffset = 0; }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onScreenClose(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractStorageTerminalScreen<?>) { modalOpen = false; draggingScrollbar = false; }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderTooltipPre(net.neoforged.neoforge.client.event.RenderTooltipEvent.Pre event) {
        if (!modalOpen) return;
        if (Minecraft.getInstance().screen instanceof AbstractStorageTerminalScreen<?> screen) {
            if (getModalBounds(screen).contains(event.getX(), event.getY())) event.setCanceled(true);
        }
    }

    public static void drawTopTooltip(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, List<Component> lines, int mx, int my, int screenW, int screenH) {
        int maxW = 0;
        for (Component c : lines) maxW = Math.max(maxW, font.width(c));
        int boxW = maxW + 8, boxH = lines.size() * 10 + 6;
        int tx = mx + 12, ty = my - 12;
        if (tx + boxW > screenW - 4) tx = Math.max(4, mx - boxW - 8);
        if (ty < 4) ty = 4;
        if (ty + boxH > screenH - 4) ty = Math.max(4, screenH - boxH - 4);
        graphics.fill(tx - 1, ty, tx + boxW + 1, ty + boxH, 0xF0100010);
        graphics.fill(tx, ty - 1, tx + boxW, ty + boxH + 1, 0xF0100010);
        graphics.fill(tx, ty, tx + boxW, ty + 1, 0x505000FF);
        graphics.fill(tx, ty + boxH - 1, tx + boxW, ty + boxH, 0x5028007F);
        graphics.fill(tx, ty + 1, tx + 1, ty + boxH - 1, 0x505000FF);
        graphics.fill(tx + boxW - 1, ty + 1, tx + boxW, ty + boxH - 1, 0x505000FF);
        for (int i = 0; i < lines.size(); i++) graphics.text(font, lines.get(i), tx + 4, ty + 4 + i * 10, 0xFFFFFFFF, true);
    }

    private static void drawSunkenBox(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF8B8B8B);
        g.fill(x, y, x + w - 1, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + h - 1, 0xFF373737);
        g.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + w - 1, y + 1, x + w, y + h, 0xFFFFFFFF);
    }

    private static void drawNormalSlot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    private static void drawCompactItem(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, ItemStack stack, int x, int y) {
        graphics.item(stack, x + 1, y + 1);
        graphics.itemDecorations(font, stack, x + 1, y + 1);
    }

    private static void drawButton(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, Rect r, String label, int mx, int my, int baseColor, boolean enabled) {
        boolean hover = enabled && r.contains(mx, my);
        int fill = hover ? Math.min(0xFF, ((baseColor >> 16) & 0xFF) + 20) << 16
            | Math.min(0xFF, ((baseColor >> 8) & 0xFF) + 20) << 8

            | Math.min(0xFF, (baseColor & 0xFF) + 20) | 0xFF000000 : baseColor;
        graphics.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xFF000000);
        graphics.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 1, r.y() + r.h() - 1, fill);
        if (enabled) {
graphics.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 2, r.y() + 2, 0xFFDCDCDC);
graphics.fill(r.x() + 1, r.y() + 1, r.x() + 2, r.y() + r.h() - 2, 0xFFDCDCDC);
graphics.fill(r.x() + 2, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xFF555555);
graphics.fill(r.x() + r.w() - 2, r.y() + 2, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xFF555555);
}
int tx = r.x() + (r.w() - font.width(label)) / 2;
int ty = r.y() + (r.h() - 8) / 2;
int labelColor = !enabled ? 0xFFA0A0A0 : (hover ? 0xFFFFFFA0 : 0xFFFFFFFF);
graphics.text(font, Component.literal(label), tx, ty, labelColor, true);
}
}
