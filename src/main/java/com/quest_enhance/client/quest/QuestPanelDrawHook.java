package com.quest_enhance.client.quest;

import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;

// 用于在 Panel.draw 调用 drawOffsetBackground 后叠加装饰折线，避免被其它模组 HEAD 取消跳过
public interface QuestPanelDrawHook {
    void quest_enhance$draw_decorative_lines(GuiGraphics graphics, Theme theme, int x, int y, int width, int height);
}
