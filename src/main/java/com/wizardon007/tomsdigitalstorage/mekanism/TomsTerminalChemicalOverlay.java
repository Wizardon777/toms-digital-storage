package com.wizardon007.tomsdigitalstorage.mekanism;

import com.tom.storagemod.menu.StorageTerminalMenu;
import com.tom.storagemod.screen.AbstractStorageTerminalScreen;
import com.wizardon007.tomsdigitalstorage.TomsTerminalCraftingOverlay;
import mekanism.api.chemical.Chemical;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import java.lang.reflect.Field;
import java.text.NumberFormat;
import java.util.*;

public final class TomsTerminalChemicalOverlay {
    private static List<ChemicalNetworkSyncPayload.ChemicalEntryData> clientChemicals = List.of();
    private static long lastSyncMs = 0L;
    private static Field searchFieldRef;

    private TomsTerminalChemicalOverlay() {}

    public static void updateChemicals(List<ChemicalNetworkSyncPayload.ChemicalEntryData> list) {
        clientChemicals = list;
        lastSyncMs = System.currentTimeMillis();
    }

    public static void clearCache() { clientChemicals = List.of(); }

    public static void requestSync() {
        lastSyncMs = System.currentTimeMillis();
        ClientPacketDistributor.sendToServer(new ChemicalTerminalActionPayload("", 0, true));
    }

    public static void tickSyncIfNeeded() {
        if (System.currentTimeMillis() - lastSyncMs >= 500L) requestSync();
    }

    private static String getSearchQuery(AbstractStorageTerminalScreen<?> screen) {
        try {
            if (searchFieldRef == null) {
                searchFieldRef = AbstractStorageTerminalScreen.class.getDeclaredField("searchField");
                searchFieldRef.setAccessible(true);
            }
            if (searchFieldRef.get(screen) instanceof EditBox box) return box.getValue().trim().toLowerCase(Locale.ROOT);
        } catch (ReflectiveOperationException ignored) {}
        return "";
    }

    private static List<ChemicalNetworkSyncPayload.ChemicalEntryData> lastChemSource = null;
    private static List<com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData> lastChemPatternsSource = null;
    private static String lastChemQuery = null;
    private static List<ChemicalNetworkSyncPayload.ChemicalEntryData> cachedFilteredChems = List.of();

    private static List<ChemicalNetworkSyncPayload.ChemicalEntryData> getFilteredChemicals(AbstractStorageTerminalScreen<?> screen) {
        String query = getSearchQuery(screen);
        List<com.wizardon007.tomsdigitalstorage.NetworkCraftingPayload.CraftablePatternData> curPatterns = TomsTerminalCraftingOverlay.getPatterns();
        if (lastChemSource == clientChemicals && lastChemPatternsSource == curPatterns && java.util.Objects.equals(lastChemQuery, query)) {
            return cachedFilteredChems;
        }
        lastChemSource = clientChemicals;
        lastChemPatternsSource = curPatterns;
        lastChemQuery = query;
        List<ChemicalNetworkSyncPayload.ChemicalEntryData> combined = new ArrayList<>(clientChemicals);
        for (var pat : TomsTerminalCraftingOverlay.getPatterns()) {
            if (!pat.isChemicalPattern()) continue;
            String cid = pat.chemicalOutput().chemicalId();
            if (cid.isEmpty()) continue;
            boolean exists = false;
            for (var e : combined) if (cid.equals(e.chemicalId())) { exists = true; break; }
            if (!exists) combined.add(new ChemicalNetworkSyncPayload.ChemicalEntryData(cid, 0L));
        }
        if (query.isEmpty()) { cachedFilteredChems = java.util.Collections.unmodifiableList(combined); return cachedFilteredChems; }
        boolean modSearch = query.startsWith("@");
        String term = modSearch ? query.substring(1).trim() : query;
        if (term.isEmpty()) { cachedFilteredChems = java.util.Collections.unmodifiableList(combined); return cachedFilteredChems; }
        List<ChemicalNetworkSyncPayload.ChemicalEntryData> out = new ArrayList<>();
        for (var e : combined) {
            Identifier id = Identifier.tryParse(e.chemicalId());
            if (id == null) continue;
            if (modSearch) {
                if (id.getNamespace().toLowerCase(Locale.ROOT).contains(term)) out.add(e);
            } else {
                String name = MekanismClientHelper.getChemicalName(id).getString().toLowerCase(Locale.ROOT);
                if (name.contains(term) || id.getPath().toLowerCase(Locale.ROOT).contains(term)) out.add(e);
            }
        }
        cachedFilteredChems = java.util.Collections.unmodifiableList(out);
        return cachedFilteredChems;
    }

    public static void renderChemicalGrid(GuiGraphicsExtractor g, AbstractStorageTerminalScreen<?> screen, int mouseX, int mouseY) {
        StorageTerminalMenu menu = screen.getMenu();
        if (menu == null) return;
        int cols = 9, rows = Math.max(1, Math.max(screen.textureSlotCount, menu.storageSlotList.size() / 9));
        int startX = screen.leftPos + screen.slotStartX, startY = screen.topPos + screen.slotStartY;
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) { int cx = startX + c * 18, cy = startY + r * 18; g.fill(cx, cy, cx + 18, cy + 18, 0xFF8B8B8B); g.fill(cx, cy, cx + 17, cy + 1, 0xFF373737); g.fill(cx, cy, cx + 1, cy + 17, 0xFF373737); g.fill(cx + 1, cy + 17, cx + 18, cy + 18, 0xFFFFFFFF); g.fill(cx + 17, cy + 1, cx + 18, cy + 18, 0xFFFFFFFF); }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int cx = startX + c * 18;
                int cy = startY + r * 18;
                g.fill(cx, cy, cx + 18, cy + 18, 0xFF8B8B8B);
                g.fill(cx, cy, cx + 17, cy + 1, 0xFF373737);
                g.fill(cx, cy, cx + 1, cy + 17, 0xFF373737);
                g.fill(cx + 1, cy + 17, cx + 18, cy + 18, 0xFFFFFFFF);
                g.fill(cx + 17, cy + 1, cx + 18, cy + 18, 0xFFFFFFFF);
            }
        }
        var visible = getFilteredChemicals(screen);
        if (visible.isEmpty()) {
            g.text(Minecraft.getInstance().font, Component.literal(clientChemicals.isEmpty() ? "No chemicals stored on network" : "No matching chemicals").withStyle(ChatFormatting.DARK_GRAY), startX + 4, startY + 4, 0xFF404040, false);
            return;
        }
        int hoveredIdx = -1;
        for (int i = 0; i < Math.min(rows * cols, visible.size()); i++) {
            var entry = visible.get(i);
            Identifier id = Identifier.tryParse(entry.chemicalId());
            if (id == null) continue;
            int sx = startX + (i % cols) * 18 + 1, sy = startY + (i / cols) * 18 + 1;
            MekanismClientHelper.renderChemicalIcon(g, id, sx, sy, 16);
            if (!TomsTerminalCraftingOverlay.isModalActive() && mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
                g.fill(sx, sy, sx + 16, sy + 16, 0x80FFFFFF);
                hoveredIdx = i;
            }
            var craftPat = TomsTerminalCraftingOverlay.findChemicalPattern(entry.chemicalId());
            if (entry.amountMb() > 0 || craftPat != null) {
                g.pose().pushMatrix();
                g.pose().scale(0.5f, 0.5f);
                String label = entry.amountMb() > 0 ? formatBuckets(entry.amountMb()) : "Craft";
                int color = entry.amountMb() > 0 ? 0xFFFFFFFF : 0xFFE879F9;
                g.text(Minecraft.getInstance().font, Component.literal(label), (int) ((sx + 16) / 0.5f) - Minecraft.getInstance().font.width(label), (int) ((sy + 12) / 0.5f), color, true);
                g.pose().popMatrix();
            }
        }
        if (hoveredIdx >= 0 && !TomsTerminalCraftingOverlay.isModalActive()) {
            var entry = visible.get(hoveredIdx);
            Identifier id = Identifier.tryParse(entry.chemicalId());
            Chemical chem = MekanismClientHelper.resolveChemical(id);
            String fmtMb = entry.amountMb() >= 1_000_000_000_000L ? "∞" : NumberFormat.getNumberInstance(Locale.US).format(entry.amountMb());
            List<Component> tip = new ArrayList<>();
            tip.add(chem != null ? chem.getTextComponent() : Component.literal(entry.chemicalId()));
            tip.add(Component.literal("Stored: " + fmtMb + " mB (" + formatBuckets(entry.amountMb()) + ")").withStyle(ChatFormatting.GOLD));
            var craftPat = TomsTerminalCraftingOverlay.findChemicalPattern(entry.chemicalId());
            if (craftPat != null) {
                tip.add(Component.literal("+ Craftable via Network Processor").withStyle(ChatFormatting.LIGHT_PURPLE));
                tip.add(Component.literal(entry.amountMb() == 0 ? "Click to request craft" : "Middle-Click (or Alt+Click) to request craft").withStyle(ChatFormatting.DARK_PURPLE));
            }
            tip.add(Component.literal("Click with Chemical Tank/Gauge to fill/drain").withStyle(ChatFormatting.GRAY));
            g.setComponentTooltipForNextFrame(Minecraft.getInstance().font, tip, mouseX, mouseY);
        }
    }

    public static boolean handleGridClick(AbstractStorageTerminalScreen<?> screen, double mx, double my, int button) {
        StorageTerminalMenu menu = screen.getMenu();
        if (menu == null || TomsTerminalCraftingOverlay.isModalActive()) return false;
        int cols = 9, rows = Math.max(1, Math.max(screen.textureSlotCount, menu.storageSlotList.size() / 9));
        int relX = (int) mx - (screen.leftPos + screen.slotStartX), relY = (int) my - (screen.topPos + screen.slotStartY);
        if (relX < 0 || relX >= cols * 18 || relY < 0 || relY >= rows * 18) return false;
        var visible = getFilteredChemicals(screen);
        int idx = (relY / 18) * cols + (relX / 18);
        if (idx >= 0 && idx < visible.size()) {
            var entry = visible.get(idx);
            var craftPat = TomsTerminalCraftingOverlay.findChemicalPattern(entry.chemicalId());
            boolean triggerCraft = craftPat != null && ((entry.amountMb() == 0 && button == 0) || button == 2 || (button == 0 && Minecraft.getInstance().hasAltDown()));
            if (triggerCraft) { TomsTerminalCraftingOverlay.openExternalCraftModal(craftPat); return true; }
        }
        String targetId = (idx >= 0 && idx < visible.size()) ? visible.get(idx).chemicalId() : "";
        ClientPacketDistributor.sendToServer(new ChemicalTerminalActionPayload(targetId, button, false));
        return true;
    }

    private static String formatBuckets(long mb) {
        if (mb >= 1_000_000_000_000L) return "∞";
        if (mb >= 1_000_000L) return String.format(Locale.US, "%.1fKB", mb / 1_000_000.0);
        if (mb >= 1_000L) return (mb / 1_000L) + "B";
        return mb + "mB";
    }
}
