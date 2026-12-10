package com.quest_enhance.mixin;

import com.quest_enhance.client.description.QuestDescriptionFieldHook;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 仅在旧版 FTB Quests（<= 2101.1.39）启用：拦截 ViewQuestPanel$QuestDescriptionField 的表格绘制与自定义点击。
@Mixin(targets = "dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel$QuestDescriptionField", remap = false)
public abstract class QuestDescriptionFieldLegacyMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$draw_table(
            GuiGraphics graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        QuestDescriptionFieldHook.drawTable(this, graphics, theme, x, y, width, callback_info);
    }

    @Inject(method = "handleCustomClickEvent", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$open_description_video(
            Style style,
            CallbackInfoReturnable<Boolean> callback_info
    ) {
        QuestDescriptionFieldHook.handleVideoClick(style, callback_info);
    }

    @Inject(method = "handleCustomClickEvent", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$open_ponder(
            Style style,
            CallbackInfoReturnable<Boolean> callback_info
    ) {
        QuestDescriptionFieldHook.handlePonderClick(style, callback_info);
    }
}
