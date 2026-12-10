package com.quest_enhance.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quest_enhance.client.quest.QuestButtonDrawHook;
import com.quest_enhance.client.quest.QuestPanelDrawHook;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 从 Panel 外层包裹 QuestPanel.drawOffsetBackground 与 QuestButton.draw，确保不受其它模组 HEAD 取消影响
@Mixin(value = Panel.class, remap = false)
public abstract class PanelMixin {
    @Shadow
    private int offsetX;

    @Shadow
    private int offsetY;

    // 改用 WrapOperation 包裹 drawOffsetBackground 调用，不绑定 lambda$draw$0 的参数列表，
    // 从而同时兼容 FTB Library 26.1.2.8 与 26.1.2.12+（后者重排了 lambda 捕获参数顺序）。
    @WrapOperation(
            method = "lambda$draw$0",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftblibrary/client/gui/widget/Panel;drawOffsetBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ldev/ftb/mods/ftblibrary/client/gui/theme/Theme;IIII)V"
            )
    )
    private void quest_enhance$after_draw_offset_background(
            Panel instance,
            GuiGraphicsExtractor graphics,
            Theme theme,
            int offset_x,
            int offset_y,
            int width,
            int height,
            Operation<Void> original
    ) {
        original.call(instance, graphics, theme, offset_x, offset_y, width, height);
        if (instance instanceof QuestPanelDrawHook hook) {
            hook.quest_enhance$draw_decorative_lines(
                    graphics,
                    theme,
                    offset_x - this.offsetX,
                    offset_y - this.offsetY,
                    width,
                    height
            );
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
