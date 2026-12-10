package com.quest_enhance.mixin;

import com.quest_enhance.client.description.DescriptionWidthHolder;
import com.quest_enhance.client.description.QuestDescriptionWidthContext;
import dev.ftb.mods.ftblibrary.config.ConfigCallback;
import dev.ftb.mods.ftblibrary.config.ListConfig;
import dev.ftb.mods.ftblibrary.config.StringConfig;
import dev.ftb.mods.ftbquests.client.gui.MultilineTextEditorScreen;
import dev.ftb.mods.ftbquests.client.gui.quests.embedded.BaseContentsWidget;
import dev.ftb.mods.ftbquests.client.gui.quests.embedded.ImageContentsWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 仅在新版 FTB Quests（>= 2101.1.40）启用：适配带 previewWidth 的四参数构造器与 openComponentInsertion。
@Mixin(value = MultilineTextEditorScreen.class, remap = false)
public abstract class MultilineTextEditorScreenV41Mixin {
    // 优先使用新版编辑器直接传入的 previewWidth，若未提供则回退到上下文采集值
    @Inject(method = "<init>", at = @At("RETURN"))
    private void quest_enhance$receive_description_width(
            Component title,
            int preview_width,
            ListConfig<String, StringConfig> config,
            ConfigCallback callback,
            CallbackInfo callback_info
    ) {
        int consumed = QuestDescriptionWidthContext.consume();
        int width = preview_width > 0 ? preview_width : consumed;
        ((DescriptionWidthHolder) (Object) this).quest_enhance$setDescriptionContentWidth(width);
    }

    // 打开新版内嵌组件插入界面前激活当前任务介绍内容宽度
    @Inject(method = "openComponentInsertion", at = @At("HEAD"))
    private void quest_enhance$activate_description_width(CallbackInfo callback_info) {
        int width = ((DescriptionWidthHolder) (Object) this).quest_enhance$getDescriptionContentWidth();
        QuestDescriptionWidthContext.activate(width > 0 ? width : 100);
    }

    // 新建图片组件时默认开启自适应宽度，与旧版行为保持一致
    @ModifyVariable(method = "openComponentInsertion", at = @At("STORE"), ordinal = 0)
    private BaseContentsWidget<?> quest_enhance$enable_fit_by_default(BaseContentsWidget<?> widget) {
        if (widget instanceof ImageContentsWidget image_widget) {
            image_widget.getContent().setFit(true);
        }
        return widget;
    }
}
