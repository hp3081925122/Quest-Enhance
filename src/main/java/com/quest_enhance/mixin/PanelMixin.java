package com.quest_enhance.mixin;

import com.quest_enhance.client.quest.QuestButtonDrawHook;
import com.quest_enhance.client.quest.QuestPanelDrawHook;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 从 Panel 外层包裹 QuestPanel.drawOffsetBackground 与 QuestButton.draw，确保不受其它模组 HEAD 取消影响
@Mixin(value = Panel.class, remap = false)
public abstract class PanelMixin {
    // FTB Library 26.1.2 将 Panel.draw 的主绘制体（含 drawOffsetBackground 调用）拆入了 lambda$draw$0 中。
    @Inject(
            method = "lambda$draw$0",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftblibrary/client/gui/widget/Panel;drawOffsetBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ldev/ftb/mods/ftblibrary/client/gui/theme/Theme;IIII)V",
                    shift = At.Shift.AFTER
            )
    )
    private void quest_enhance$after_draw_offset_background(
            GuiGraphicsExtractor graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        if (this instanceof QuestPanelDrawHook hook) {
            hook.quest_enhance$draw_decorative_lines(graphics, theme, x, y, width, height);
        }
    }

    @Inject(method = "drawWidget", at = @At("HEAD"))
    private void quest_enhance$before_draw_widget(
            GuiGraphicsExtractor graphics,
            Theme theme,
            Widget widget,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        if (widget instanceof QuestButtonDrawHook hook) {
            hook.quest_enhance$prepare_draw();
        }
    }

    @Inject(method = "drawWidget", at = @At("TAIL"))
    private void quest_enhance$after_draw_widget(
            GuiGraphicsExtractor graphics,
            Theme theme,
            Widget widget,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        if (widget instanceof QuestButtonDrawHook hook) {
            hook.quest_enhance$finish_draw(
                    graphics,
                    theme,
                    widget.getX(),
                    widget.getY(),
                    widget.getWidth(),
                    widget.getHeight()
            );
        }
    }
}
