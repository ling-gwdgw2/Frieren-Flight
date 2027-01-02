// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.gui;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRelicLoadout;
import com.frierenflight.zoltraakcinematic.arcane.menu.ArcaneGrimoireMenu;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Standalone Arcane Grimoire &amp; Relic Inscription Screen on Pure NeoForge 26.4
 * ({@link AbstractContainerScreen} + {@link GuiGraphicsExtractor}).
 *
 * <p>Lets players inscribe {@code zoltraak_cinematic:spell_scroll} items into their held Grimoire/Staff,
 * select the active spell slot, extract unlocked spells back into scrolls, and equip/manage the
 * 4 built-in Curios-optional Relic Slots ({@code ring}, {@code necklace}, {@code charm}, {@code extra}).</p>
 */
public final class ArcaneGrimoireScreen extends AbstractContainerScreen<ArcaneGrimoireMenu> {

    private static final int PANEL_W = 282;
    private static final int PANEL_H = 180;
    private static final int LEFT_PANE_W = 176;

    // Inscribed spell drawer geometry (relative to leftPos, topPos)
    private static final int DRAWER_X = 178;
    private static final int DRAWER_Y = 20;
    private static final int DRAWER_W = 98;
    private static final int ROW_H = 22;
    private static final int VISIBLE_ROWS = 6;
    private static final int EXTRACT_BTN_W = 14;
    private static final int EXTRACT_BTN_H = 14;

    private static final String[] RELIC_BADGES = {"R", "N", "C", "E"};

    private Button inscribeButton;
    private Button scrollUpButton;
    private Button scrollDownButton;
    private int scrollOffset = 0;

    public ArcaneGrimoireScreen(ArcaneGrimoireMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, PANEL_W, PANEL_H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 85;
    }

    @Override
    protected void init() {
        super.init();
        int lx = this.leftPos;
        int ty = this.topPos;

        this.inscribeButton = Button.builder(
                        Component.translatable("ui.zoltraak_cinematic.grimoire.inscribe"),
                        btn -> sendMenuButton(ArcaneGrimoireMenu.BUTTON_INSCRIBE))
                .bounds(lx + 50, ty + 34, 66, 18)
                .tooltip(Tooltip.create(Component.translatable("ui.zoltraak_cinematic.grimoire.inscribe.tooltip")))
                .build();
        this.addRenderableWidget(this.inscribeButton);

        this.scrollUpButton = Button.builder(Component.literal("\u25B2"), btn -> {
            if (this.scrollOffset > 0) {
                this.scrollOffset--;
            }
        }).bounds(lx + DRAWER_X + DRAWER_W - 28, ty + 5, 13, 12).build();
        this.addRenderableWidget(this.scrollUpButton);

        this.scrollDownButton = Button.builder(Component.literal("\u25BC"), btn -> {
            SpellContainerData container = getActiveContainer();
            int maxOffset = Math.max(0, container.count() - VISIBLE_ROWS);
            if (this.scrollOffset < maxOffset) {
                this.scrollOffset++;
            }
        }).bounds(lx + DRAWER_X + DRAWER_W - 13, ty + 5, 13, 12).build();
        this.addRenderableWidget(this.scrollDownButton);

        refreshControlStates();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshControlStates();
    }

    private void refreshControlStates() {
        SpellContainerData container = getActiveContainer();
        int maxOffset = Math.max(0, container.count() - VISIBLE_ROWS);
        this.scrollOffset = Math.clamp(this.scrollOffset, 0, maxOffset);

        if (this.inscribeButton != null) {
            ItemStack scrollStack = this.menu.getSlot(ArcaneGrimoireMenu.SCROLL_INPUT_SLOT).getItem();
            boolean hasScroll = !scrollStack.isEmpty()
                    && scrollStack.has(ModCinematicDataComponents.SPELL_SCROLL.get());
            this.inscribeButton.active = hasScroll && container.maxSlots() > 0;
        }
        if (this.scrollUpButton != null) {
            this.scrollUpButton.active = this.scrollOffset > 0;
        }
        if (this.scrollDownButton != null) {
            this.scrollDownButton.active = this.scrollOffset < maxOffset;
        }
    }

    private SpellContainerData getActiveContainer() {
        ItemStack target = this.menu.getTargetContainerStack();
        if (target == null || target.isEmpty()) {
            return SpellContainerData.EMPTY;
        }
        SpellContainerData data = target.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        return data != null ? data : SpellContainerData.EMPTY;
    }

    private void sendMenuButton(int buttonId) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);

        int lx = this.leftPos;
        int ty = this.topPos;
        int rx = lx + this.imageWidth;
        int by = ty + this.imageHeight;

        // 1. Ornate obsidian-navy Arcane Grimoire panel with gold-cyan metallic border
        graphics.fill(lx - 1, ty - 1, rx + 1, by + 1, 0xF5050712);
        graphics.fillGradient(lx, ty, rx, by, 0xF412162A, 0xF8090B18);
        graphics.outline(lx, ty, this.imageWidth, this.imageHeight, 0xFFD4A23A);
        graphics.outline(lx + 1, ty + 1, this.imageWidth - 2, this.imageHeight - 2, 0x5547C3FF);

        // Vertical divider separating main crafting/relic/inventory pane from right Spell Drawer
        graphics.fill(lx + LEFT_PANE_W - 2, ty + 4, lx + LEFT_PANE_W - 1, by - 4, 0x77D4A23A);

        // 2. Scroll Inscription Station Box
        graphics.fill(lx + 8, ty + 17, lx + 122, ty + 82, 0xAA0A0E1E);
        graphics.outline(lx + 8, ty + 17, 114, 65, 0x6647C3FF);
        graphics.text(
                this.font,
                Component.translatable("ui.zoltraak_cinematic.grimoire.scroll_slot"),
                lx + 13, ty + 22, 0xFFB8E8FF, false
        );

        // Slot 0 (Scroll Input) socket at (26, 35)
        drawSlotSocket(graphics, lx + 26, ty + 35, 0xFFD4A23A);

        // Grimoire slot capacity summary below inscription button
        SpellContainerData container = getActiveContainer();
        String capText = container.count() + " / " + container.maxSlots();
        graphics.text(
                this.font,
                Component.translatable("ui.zoltraak_cinematic.grimoire.slots_count", capText),
                lx + 13, ty + 62, 0xFFF2D078, false
        );

        // 3. Built-in 4 Relic Slots Column (Ring, Necklace, Charm, Extra) at x=134, y=17+i*18
        graphics.fill(lx + 126, ty + 14, lx + 170, ty + 90, 0xAA0C1022);
        graphics.outline(lx + 126, ty + 14, 44, 76, 0x66D4A23A);
        for (int i = 0; i < ArcaneRelicLoadout.SLOT_COUNT; i++) {
            int sy = ty + 17 + i * 18;
            drawSlotSocket(graphics, lx + 134, sy, 0xFF7B63D4);
            graphics.text(this.font, RELIC_BADGES[i], lx + 155, sy + 4, 0xFFC8B8FF, false);
        }

        // 4. Player Inventory Grid (9x3 at y=96, hotbar 9x1 at y=154)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotSocket(graphics, lx + 8 + col * 18, ty + 96 + row * 18, 0xFF3A496A);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotSocket(graphics, lx + 8 + col * 18, ty + 154, 0xFF4A628A);
        }

        // 5. Right Inscribed Spells Drawer
        drawInscribedSpellsDrawer(graphics, container, lx, ty);
    }

    private void drawSlotSocket(GuiGraphicsExtractor graphics, int slotX, int slotY, int accentColor) {
        graphics.fill(slotX - 1, slotY - 1, slotX + 17, slotY + 17, 0xFF060812);
        graphics.fill(slotX, slotY, slotX + 16, slotY + 16, 0xCC182038);
        graphics.horizontalLine(slotX - 1, slotX + 16, slotY - 1, accentColor);
        graphics.verticalLine(slotX - 1, slotY - 1, slotY + 16, accentColor);
        graphics.horizontalLine(slotX - 1, slotX + 16, slotY + 16, 0x88202B48);
        graphics.verticalLine(slotX + 16, slotY - 1, slotY + 16, 0x88202B48);
    }

    private void drawInscribedSpellsDrawer(GuiGraphicsExtractor graphics, SpellContainerData container, int lx, int ty) {
        int dx = lx + DRAWER_X;
        int dy = ty + DRAWER_Y;
        int drawerH = VISIBLE_ROWS * ROW_H + 4;

        graphics.fill(dx, dy, dx + DRAWER_W, dy + drawerH, 0xB8080B18);
        graphics.outline(dx, dy, DRAWER_W, drawerH, 0x6647C3FF);

        List<SpellSlotEntry> spells = container.spells();
        if (spells.isEmpty()) {
            graphics.centeredText(
                    this.font,
                    Component.translatable("ui.zoltraak_cinematic.grimoire.empty").withStyle(ChatFormatting.GRAY),
                    dx + DRAWER_W / 2,
                    dy + drawerH / 2 - 4,
                    0xFF8899B8
            );
        } else {
            int mouseX = graphics.mouseX();
            int mouseY = graphics.mouseY();

            for (int row = 0; row < VISIBLE_ROWS; row++) {
                int spellIdx = this.scrollOffset + row;
                if (spellIdx >= spells.size()) {
                    break;
                }
                SpellSlotEntry entry = spells.get(spellIdx);
                int rowX = dx + 2;
                int rowY = dy + 2 + row * ROW_H;
                int rowW = DRAWER_W - 4;
                boolean selected = (spellIdx == container.selectedIndex());
                boolean hovered = mouseX >= rowX && mouseX < rowX + rowW && mouseY >= rowY && mouseY < rowY + ROW_H - 2;

                int bgTop = selected ? 0xCC1B3D66 : (hovered ? 0xAA192440 : 0x88101628);
                int bgBot = selected ? 0xDD0F2442 : (hovered ? 0xAA10182E : 0x990A0E1C);
                graphics.fillGradient(rowX, rowY, rowX + rowW, rowY + ROW_H - 2, bgTop, bgBot);
                graphics.outline(rowX, rowY, rowW, ROW_H - 2, selected ? 0xFF5EE8FF : (hovered ? 0xAA88B8E8 : 0x55304060));

                // Spell Icon (16x16 from textures/gui/spell_icons/<path>.png)
                Identifier iconTex = resolveSpellIcon(entry.spellId());
                graphics.blit(GuiPipeline.TEXTURED, iconTex, rowX + 2, rowY + 2, 0.0f, 0.0f, 16, 16, 16, 16);

                // Spell Name + Level
                ArcaneSpell spell = ArcaneRegistries.getSpell(entry.spellId());
                String rawName = spell != null ? spell.getDisplayName().getString() : entry.spellId().getPath();
                int maxNameW = rowW - 38;
                String trimmedName = this.font.plainSubstrByWidth(rawName, Math.max(24, maxNameW));
                int nameColor = selected ? 0xFFFFFFFF : 0xFFD4E4FF;
                graphics.text(this.font, trimmedName, rowX + 20, rowY + 2, nameColor, false);
                graphics.text(this.font, "Lv." + entry.level(), rowX + 20, rowY + 11, 0xFFF2C34B, false);

                // Extract button [x] or Lock indicator on right edge
                int exX = rowX + rowW - EXTRACT_BTN_W - 2;
                int exY = rowY + 3;
                if (!entry.locked()) {
                    boolean exHover = mouseX >= exX && mouseX < exX + EXTRACT_BTN_W
                            && mouseY >= exY && mouseY < exY + EXTRACT_BTN_H;
                    graphics.fill(exX, exY, exX + EXTRACT_BTN_W, exY + EXTRACT_BTN_H, exHover ? 0xCC9A2A40 : 0xAA401828);
                    graphics.outline(exX, exY, EXTRACT_BTN_W, EXTRACT_BTN_H, exHover ? 0xFFFF88A0 : 0xAA884058);
                    graphics.centeredText(this.font, "\u00D7", exX + EXTRACT_BTN_W / 2, exY + 3, 0xFFFFD8E0);
                } else {
                    graphics.centeredText(this.font, "\u25C6", exX + EXTRACT_BTN_W / 2, exY + 3, 0xFF8899B8);
                }
            }
        }

        // Bottom hint strip
        graphics.text(
                this.font,
                Component.translatable("ui.zoltraak_cinematic.grimoire.drawer_hint"),
                dx + 2, dy + drawerH + 6, 0xFF8CA4C8, false
        );
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF8CE8FF, true);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB8C8E0, false);
        graphics.text(
                this.font,
                Component.translatable("ui.zoltraak_cinematic.grimoire.spells_header"),
                DRAWER_X + 2, 7, 0xFFF2C34B, true
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        // Render contextual tooltips for empty Relic Slots (Ring / Necklace / Charm / Extra)
        int mx = graphics.mouseX();
        int my = graphics.mouseY();
        int lx = this.leftPos;
        int ty = this.topPos;
        for (int i = 0; i < ArcaneRelicLoadout.SLOT_COUNT; i++) {
            int sx = lx + 134;
            int sy = ty + 17 + i * 18;
            if (mx >= sx && mx < sx + 16 && my >= sy && my < sy + 16
                    && this.menu.getSlot(ArcaneGrimoireMenu.RELIC_SLOT_START + i).getItem().isEmpty()) {
                String slotName = ArcaneRelicLoadout.slotName(i);
                graphics.setComponentTooltipForNextFrame(
                        this.font,
                        List.of(Component.translatable("ui.zoltraak_cinematic.relic_slot." + slotName)
                                .withStyle(ChatFormatting.LIGHT_PURPLE)),
                        mx, my,
                        ItemStack.EMPTY,
                        null
                );
                break;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            SpellContainerData container = getActiveContainer();
            List<SpellSlotEntry> spells = container.spells();
            double mx = event.x();
            double my = event.y();
            int dx = this.leftPos + DRAWER_X;
            int dy = this.topPos + DRAWER_Y;

            for (int row = 0; row < VISIBLE_ROWS; row++) {
                int spellIdx = this.scrollOffset + row;
                if (spellIdx >= spells.size()) {
                    break;
                }
                int rowX = dx + 2;
                int rowY = dy + 2 + row * ROW_H;
                int rowW = DRAWER_W - 4;
                if (mx >= rowX && mx < rowX + rowW && my >= rowY && my < rowY + ROW_H - 2) {
                    SpellSlotEntry entry = spells.get(spellIdx);
                    int exX = rowX + rowW - EXTRACT_BTN_W - 2;
                    int exY = rowY + 3;
                    if (!entry.locked()
                            && mx >= exX && mx < exX + EXTRACT_BTN_W
                            && my >= exY && my < exY + EXTRACT_BTN_H) {
                        sendMenuButton(ArcaneGrimoireMenu.BUTTON_EXTRACT_OFFSET + spellIdx);
                    } else {
                        sendMenuButton(ArcaneGrimoireMenu.BUTTON_SELECT_OFFSET + spellIdx);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int dx = this.leftPos + DRAWER_X;
        int dy = this.topPos + DRAWER_Y;
        int drawerH = VISIBLE_ROWS * ROW_H + 4;
        if (mouseX >= dx && mouseX <= dx + DRAWER_W && mouseY >= dy && mouseY <= dy + drawerH) {
            SpellContainerData container = getActiveContainer();
            int maxOffset = Math.max(0, container.count() - VISIBLE_ROWS);
            if (maxOffset > 0 && Math.abs(scrollY) > 0.01) {
                this.scrollOffset = Math.clamp(this.scrollOffset + (scrollY > 0 ? -1 : 1), 0, maxOffset);
                refreshControlStates();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static Identifier resolveSpellIcon(Identifier spellId) {
        String path = (spellId != null && spellId.getPath() != null && !spellId.getPath().isEmpty())
                ? spellId.getPath()
                : "zoltraak";
        return ZoltraakCinematicMod.id("textures/gui/spell_icons/" + path + ".png");
    }
}
