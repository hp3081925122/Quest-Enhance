package com.quest_enhance.client.description;

import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.util.component.QuestDescriptionLine;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

// 适配 FTB Quests 2101.1.40+ 的自定义 ImageComponent（如本模组 GIF 动图）描述控件。
public final class V41GifImageWidget extends Widget {
    private final ImageComponent imageComponent;
    private final Component rawComponent;
    private final QuestDescriptionLine.EditCallback editCallback;
    private final boolean canEdit;

    public V41GifImageWidget(
            Panel parent,
            ImageComponent imageComponent,
            Component rawComponent,
            QuestDescriptionLine.EditCallback editCallback,
            boolean canEdit
    ) {
        super(parent);
        this.imageComponent = imageComponent;
        this.rawComponent = rawComponent;
        this.editCallback = editCallback != null ? editCallback : QuestDescriptionLine.EditCallback.NONE;
        this.canEdit = canEdit;

        int containerWidth = Math.max(1, parent.width > 0 ? parent.width : imageComponent.getWidth());
        int baseWidth = Math.max(1, imageComponent.getWidth());
        int baseHeight = Math.max(1, imageComponent.getHeight());
        int resolvedHeight = imageComponent.isFit()
                ? Math.max(1, (int) Math.round(baseHeight * ((double) containerWidth / (double) baseWidth)))
                : baseHeight;
        this.setSize(containerWidth, resolvedHeight);
    }

    public ImageComponent getImageComponent() {
        return this.imageComponent;
    }

    public Component getRawComponent() {
        return this.rawComponent;
    }

    @Override
    public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
        int baseWidth = Math.max(1, this.imageComponent.getWidth());
        int baseHeight = Math.max(1, this.imageComponent.getHeight());
        int drawWidth;
        int drawHeight;
        int drawX;
        if (this.imageComponent.isFit() && w > 0) {
            drawWidth = w;
            drawHeight = Math.max(1, (int) Math.round(baseHeight * ((double) w / (double) baseWidth)));
            drawX = x;
        } else {
            drawWidth = baseWidth;
            drawHeight = baseHeight;
            ImageComponent.ImageAlign align = this.imageComponent.getAlign();
            if (align == ImageComponent.ImageAlign.CENTER) {
                drawX = x + (w - drawWidth) / 2;
            } else if (align == ImageComponent.ImageAlign.RIGHT) {
                drawX = x + (w - drawWidth);
            } else {
                drawX = x;
            }
        }
        this.imageComponent.getImage().draw(graphics, drawX, y, drawWidth, drawHeight);
    }

    @Override
    public void addMouseOverText(TooltipList list) {
        HoverEvent hoverEvent = this.rawComponent.getStyle().getHoverEvent();
        if (hoverEvent != null) {
            Component text = hoverEvent.getValue(HoverEvent.Action.SHOW_TEXT);
            if (text != null && !text.getString().isEmpty()) {
                list.add(text);
            }
        }
    }

    @Override
    public boolean mousePressed(MouseButton button) {
        if (!this.isMouseOver() || !this.canEdit) {
            return false;
        }
        if (button.isRight() || (Screen.hasAltDown() && button.isLeft())) {
            this.editCallback.edit(button.isRight(), this);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDoubleClicked(MouseButton button) {
        if (this.isMouseOver() && this.canEdit && button.isLeft()) {
            this.editCallback.edit(false, this);
            return true;
        }
        return false;
    }
}
