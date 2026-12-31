// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.gui;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.systems.RenderSystem;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.item.Scroll;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2ic;

import java.util.List;

/**
 * Clean-room, zero-Mixin 16-bit pixel-art custom tooltip frame renderer exclusive to
 * Zoltraak: Cinematic Edition items and spell scrolls (works identically on NeoForge 1.21.1
 * and Forge 1.20.1 via {@link RenderTooltipEvent.Pre}).
 *
 * <p>Renders 5 lore-tailored ornate tooltip themes from the 128x256 GUI sprite atlas
 * {@code assets/zoltraak_cinematic/textures/gui/tooltip_frames.png}:</p>
 * <ul>
 *   <li>{@link TooltipTheme#FRIEREN} — Ordinary Magic &amp; Frieren's Relics (Gold Crescent + Ruby/Cyan)</li>
 *   <li>{@link TooltipTheme#QUAL} — Corrupted Demon &amp; Elder Sage (Obsidian + Bone Horns + Magenta Void)</li>
 *   <li>{@link TooltipTheme#GARGANTUA} — Black Hole &amp; Chronos (Chronos Brass + Event Horizon + Gold Disk)</li>
 *   <li>{@link TooltipTheme#EXPLOSION} — Crimson Demon Magic (Forged Crimson-Gold + Sky Ring Spire)</li>
 *   <li>{@link TooltipTheme#SPIEGEL} — Water-Mirror Demon &amp; First-Class Privilege (Mirror Silver + Amethyst + Gold)</li>
 * </ul>
 */
public final class ZoltraakTooltipRenderer {

    private static final ResourceLocation ATLAS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/gui/tooltip_frames.png");

    private static final int ATLAS_W = 128;
    private static final int ATLAS_H = 256;
    private static final int BAND_HEIGHT = 32;

    // Padding inside outer metallic border rail -> text content
    private static final int PAD_LEFT = 6;
    private static final int PAD_RIGHT = 6;
    private static final int PAD_TOP = 7;     // Leaves generous Thai-safe clearance beneath Top Crown
    private static final int PAD_BOTTOM = 5;
    private static final int TITLE_DIVIDER_GAP = 7;
    private static final int MIN_CONTENT_WIDTH = 56;

    // Sprite dimensions in tooltip_frames.png
    private static final int TOP_CREST_W = 48;
    private static final int TOP_CREST_H = 11;
    private static final int BOT_CREST_W = 34;
    private static final int BOT_CREST_H = 10;
    private static final int CORNER_SIZE = 11;
    private static final int DIVIDER_GEM_W = 15;
    private static final int DIVIDER_GEM_H = 5;
    private static final int SIDE_CLASP_W = 7;
    private static final int SIDE_CLASP_H = 11;

    private ZoltraakTooltipRenderer() {}

    public enum TooltipTheme {
        FRIEREN(
                0,
                0xF2121024, 0xF60A0C1A,
                0xFFF2C34B, 0xFF7A4C1A,
                0x7347C3FF, 0x4B1D5A96,
                0xDCD4A23A, 0xF00E0A16
        ),
        QUAL(
                1,
                0xF414091C, 0xF80A0410,
                0xFFA360D9, 0xFF6E103B,
                0x6ED92B75, 0x464B145F,
                0xDCC33A80, 0xF40A040E
        ),
        GARGANTUA(
                2,
                0xF60C0A1C, 0xFA06040E,
                0xFFFFD65E, 0xFF7A4414,
                0x699680E0, 0x4BE8A838,
                0xE1E8A838, 0xF6080612
        ),
        EXPLOSION(
                3,
                0xF41E090E, 0xF8100408,
                0xFFFFB03B, 0xFF981C2A,
                0x78E85B26, 0x4B781422,
                0xE1E8622A, 0xF6120408
        ),
        SPIEGEL(
                4,
                0xF4130C26, 0xF8090717,
                0xFFCDE2F7, 0xFF7C3CC7,
                0x736BE4FF, 0x4B9D68E8,
                0xDCCBE0F7, 0xF40B0718
        );

        final int bandIndex;
        final int bgTop;
        final int bgBottom;
        final int borderTop;
        final int borderBottom;
        final int innerTop;
        final int innerBottom;
        final int dividerColor;
        final int outerShadow;

        TooltipTheme(
                int bandIndex,
                int bgTop,
                int bgBottom,
                int borderTop,
                int borderBottom,
                int innerTop,
                int innerBottom,
                int dividerColor,
                int outerShadow
        ) {
            this.bandIndex = bandIndex;
            this.bgTop = bgTop;
            this.bgBottom = bgBottom;
            this.borderTop = borderTop;
            this.borderBottom = borderBottom;
            this.innerTop = innerTop;
            this.innerBottom = innerBottom;
            this.dividerColor = dividerColor;
            this.outerShadow = outerShadow;
        }
    }

    /**
     * Pure loader-neutral theme resolver mapping an item's registry ID and (when applicable)
     * bound spell ID to one of the 4 Zoltraak tooltip themes, or {@code null} for non-mod items.
     */
    @Nullable
    public static TooltipTheme resolveThemeForIds(
            @Nullable String itemNamespace,
            @Nullable String itemPath,
            boolean isScrollItem,
            @Nullable String boundSpellId
    ) {
        int band = SpellMath.resolveTooltipThemeBand(
                ZoltraakCinematicMod.MODID,
                itemNamespace,
                itemPath,
                isScrollItem,
                boundSpellId
        );
        return switch (band) {
            case 0 -> TooltipTheme.FRIEREN;
            case 1 -> TooltipTheme.QUAL;
            case 2 -> TooltipTheme.GARGANTUA;
            case 3 -> TooltipTheme.EXPLOSION;
            case 4 -> TooltipTheme.SPIEGEL;
            default -> null;
        };
    }

    @Nullable
    public static TooltipTheme resolveTheme(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String ns = (key != null) ? key.getNamespace() : null;
        String path = (key != null) ? key.getPath() : null;
        boolean isScroll = stack.getItem() instanceof Scroll;

        String spellId = null;
        if (isScroll && !ZoltraakCinematicMod.MODID.equals(ns)) {
            try {
                if (ISpellContainer.isSpellContainer(stack)) {
                    ISpellContainer container = ISpellContainer.get(stack);
                    if (container != null && !container.isEmpty()) {
                        SpellData data = container.getSpellAtIndex(0);
                        if (data != null && data != SpellData.EMPTY) {
                            AbstractSpell spell = data.getSpell();
                            if (spell != null && spell != SpellRegistry.none()) {
                                spellId = spell.getSpellId();
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
                return null;
            }
        }

        return resolveThemeForIds(ns, path, isScroll, spellId);
    }

    public static void onRenderTooltipPre(RenderTooltipEvent.Pre event) {
        if (event.isCanceled()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        List<ClientTooltipComponent> components = event.getComponents();
        if (stack == null || stack.isEmpty() || components == null || components.isEmpty()) {
            return;
        }

        TooltipTheme theme = resolveTheme(stack);
        if (theme == null) {
            return;
        }

        GuiGraphics graphics = event.getGraphics();
        Font font = event.getFont();
        int screenWidth = event.getScreenWidth();
        int screenHeight = event.getScreenHeight();

        int maxCompWidth = 0;
        int totalCompHeight = 0;
        for (ClientTooltipComponent comp : components) {
            int cw = comp.getWidth(font);
            if (cw > maxCompWidth) {
                maxCompWidth = cw;
            }
            totalCompHeight += comp.getHeight();
        }

        boolean hasDivider = components.size() > 1;
        int contentW = Math.max(maxCompWidth, MIN_CONTENT_WIDTH);
        int contentH = totalCompHeight + (hasDivider ? TITLE_DIVIDER_GAP : 0);

        int boxW = contentW + PAD_LEFT + PAD_RIGHT;
        int boxH = contentH + PAD_TOP + PAD_BOTTOM;

        // Position via the screen's TooltipPositioner using padded inner dimensions, then clamp for protruding crests
        Vector2ic anchor = event.getTooltipPositioner().positionTooltip(
                screenWidth,
                screenHeight,
                event.getX(),
                event.getY(),
                boxW - 6,
                boxH - 6
        );

        int left = anchor.x() - 3;
        int top = anchor.y() - 3;

        // Keep protruding Top Crown (6px), Bottom Finial (6px), and Side Clasps (3px) comfortably onscreen
        int minLeft = 4;
        int maxLeft = Math.max(minLeft, screenWidth - boxW - 4);
        int minTop = 8;
        int maxTop = Math.max(minTop, screenHeight - boxH - 8);
        if (left < minLeft) {
            left = minLeft;
        } else if (left > maxLeft) {
            left = maxLeft;
        }
        if (top < minTop) {
            top = minTop;
        } else if (top > maxTop) {
            top = maxTop;
        }

        int right = left + boxW - 1;
        int bottom = top + boxH - 1;
        int contentLeft = left + PAD_LEFT;
        int contentTop = top + PAD_TOP;
        int dividerY = hasDivider ? (contentTop + components.get(0).getHeight() + 2) : -1;

        // Subtle breathing shimmer for inner arcane hairline & title divider
        double tSec = (System.currentTimeMillis() % 60000L) * 0.001;
        float pulse = 0.86F + 0.14F * (float) Math.sin(tSec * 2.4);

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);

        // Layer 1 (z=400): Outer drop-rim, dark gradient backdrop, inner arcane hairline, primary metallic frame & divider bar
        drawBackdropAndBorders(graphics, theme, left, top, right, bottom, dividerY, pulse);
        graphics.flush();

        // Layer 2 (z=401): Crisp 1:1 16-bit pixel-art corners, top crown, bottom finial, divider emblem & side clasps
        graphics.pose().translate(0.0F, 0.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        drawPixelArtOrnaments(graphics, theme, left, top, right, bottom, boxW, boxH, dividerY);

        // Layer 3 (z=402): Tooltip text & embedded ClientTooltipComponent images (e.g. Iron's Spellbooks slots)
        graphics.pose().translate(0.0F, 0.0F, 1.0F);
        Matrix4f textMatrix = graphics.pose().last().pose();
        MultiBufferSource.BufferSource bufferSource = graphics.bufferSource();

        int drawY = contentTop;
        for (int i = 0; i < components.size(); i++) {
            ClientTooltipComponent comp = components.get(i);
            comp.renderText(font, contentLeft, drawY, textMatrix, bufferSource);
            drawY += comp.getHeight() + (i == 0 && hasDivider ? TITLE_DIVIDER_GAP : 0);
        }
        graphics.flush();

        int imgY = contentTop;
        for (int i = 0; i < components.size(); i++) {
            ClientTooltipComponent comp = components.get(i);
            comp.renderImage(font, contentLeft, imgY, graphics);
            imgY += comp.getHeight() + (i == 0 && hasDivider ? TITLE_DIVIDER_GAP : 0);
        }
        graphics.flush();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().popPose();

        event.setCanceled(true);
    }

    private static void drawBackdropAndBorders(
            GuiGraphics graphics,
            TooltipTheme theme,
            int left,
            int top,
            int right,
            int bottom,
            int dividerY,
            float pulse
    ) {
        // 1. Outer 1px dark rim (cleanly separates metallic border from bright inventory slots)
        graphics.fill(left - 1, top, right + 2, bottom + 1, theme.outerShadow);
        graphics.fill(left, top - 1, right + 1, bottom + 2, theme.outerShadow);

        // 2. Rich vertical gradient dark backdrop
        graphics.fillGradient(left + 1, top + 1, right, bottom, theme.bgTop, theme.bgBottom);

        // 3. Recessed 1px inner arcane hairline glow with subtle breathing pulse
        int innerTopCol = scaleAlpha(theme.innerTop, pulse);
        int innerBotCol = scaleAlpha(theme.innerBottom, pulse);
        graphics.fill(left + 2, top + 2, right - 1, top + 3, innerTopCol);
        graphics.fill(left + 2, bottom - 2, right - 1, bottom - 1, innerBotCol);
        graphics.fillGradient(left + 2, top + 2, left + 3, bottom - 1, innerTopCol, innerBotCol);
        graphics.fillGradient(right - 2, top + 2, right - 1, bottom - 1, innerTopCol, innerBotCol);

        // 4. Primary 1px vertical-gradient metallic frame
        graphics.fill(left, top, right + 1, top + 1, theme.borderTop);
        graphics.fill(left, bottom, right + 1, bottom + 1, theme.borderBottom);
        graphics.fillGradient(left, top, left + 1, bottom + 1, theme.borderTop, theme.borderBottom);
        graphics.fillGradient(right, top, right + 1, bottom + 1, theme.borderTop, theme.borderBottom);

        // 5. Tapered horizontal title divider bar below Line 0
        if (dividerY > top + 4 && dividerY < bottom - 4) {
            int divMid = scaleAlpha(theme.dividerColor, pulse);
            int divFade = scaleAlpha(theme.dividerColor, pulse * 0.34F);
            graphics.fill(left + 5, dividerY, right - 4, dividerY + 1, divFade);
            if ((right - left) > 26) {
                graphics.fill(left + 12, dividerY, right - 11, dividerY + 1, divMid);
            }
        }
    }

    private static void drawPixelArtOrnaments(
            GuiGraphics graphics,
            TooltipTheme theme,
            int left,
            int top,
            int right,
            int bottom,
            int boxW,
            int boxH,
            int dividerY
    ) {
        int bandY = theme.bandIndex * BAND_HEIGHT;
        int centerX = (left + right + 1) / 2;
        int centerY = (top + bottom + 1) / 2;

        // 4 Corner filigree brackets (11x11 each; metallic arms at local x=3/y=3 align flush onto outer frame rails)
        graphics.blit(ATLAS_TEXTURE, left - 3, top - 3, 0, bandY + 16, CORNER_SIZE, CORNER_SIZE, ATLAS_W, ATLAS_H);
        graphics.blit(ATLAS_TEXTURE, right - 7, top - 3, 12, bandY + 16, CORNER_SIZE, CORNER_SIZE, ATLAS_W, ATLAS_H);
        graphics.blit(ATLAS_TEXTURE, left - 3, bottom - 7, 24, bandY + 16, CORNER_SIZE, CORNER_SIZE, ATLAS_W, ATLAS_H);
        graphics.blit(ATLAS_TEXTURE, right - 7, bottom - 7, 36, bandY + 16, CORNER_SIZE, CORNER_SIZE, ATLAS_W, ATLAS_H);

        // Top Center Hero Crown Crest (48x11, border rail at local y=6 -> protrudes 6px up, 4px down)
        if (boxW >= 66) {
            graphics.blit(ATLAS_TEXTURE, centerX - (TOP_CREST_W / 2), top - 6, 0, bandY, TOP_CREST_W, TOP_CREST_H, ATLAS_W, ATLAS_H);
        }

        // Bottom Center Filigree Finial (34x10, border rail at local y=3 -> protrudes 3px up, 6px down)
        if (boxW >= 52) {
            graphics.blit(ATLAS_TEXTURE, centerX - (BOT_CREST_W / 2), bottom - 3, 48, bandY, BOT_CREST_W, BOT_CREST_H, ATLAS_W, ATLAS_H);
        }

        // Side Mid-Frame Clasps (7x11 centered cleanly on left & right vertical rails on taller tooltips)
        if (boxH >= 46) {
            graphics.blit(ATLAS_TEXTURE, left - 3, centerY - (SIDE_CLASP_H / 2), 64, bandY + 16, SIDE_CLASP_W, SIDE_CLASP_H, ATLAS_W, ATLAS_H);
            graphics.blit(ATLAS_TEXTURE, right - 3, centerY - (SIDE_CLASP_H / 2), 72, bandY + 16, SIDE_CLASP_W, SIDE_CLASP_H, ATLAS_W, ATLAS_H);
        }

        // Title Divider Centerpiece Emblem (15x5 centered on dividerY)
        if (dividerY > top + 4 && dividerY < bottom - 4 && boxW >= 42) {
            graphics.blit(ATLAS_TEXTURE, centerX - (DIVIDER_GEM_W / 2), dividerY - 2, 48, bandY + 16, DIVIDER_GEM_W, DIVIDER_GEM_H, ATLAS_W, ATLAS_H);
        }
    }

    private static int scaleAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int scaledA = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (scaledA << 24) | (argb & 0x00FFFFFF);
    }
}
