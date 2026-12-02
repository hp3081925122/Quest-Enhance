package com.quest_enhance.client.quest;

import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;

// 用于在 Panel.drawWidget 前后同步任务节点绘制状态，兼容接管 QuestButton.draw 的其它模组
public interface QuestButtonDrawHook {
    void quest_enhance$prepare_draw();

    void quest_enhance$finish_draw(GuiGraphics graphics, Theme theme, int x, int y, int width, int height);
}
