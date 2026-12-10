package com.quest_enhance.mixin;

import com.quest_enhance.client.description.DescriptionWidthHolder;
import com.quest_enhance.client.description.QuestDescriptionWidthContext;
import dev.ftb.mods.ftblibrary.config.ConfigCallback;
import dev.ftb.mods.ftblibrary.config.ListConfig;
import dev.ftb.mods.ftblibrary.config.StringConfig;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.client.gui.MultilineTextEditorScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 仅在旧版 FTB Quests（<= 2101.1.39）启用：适配三参数构造器与 openImageSelector。
@Mixin(value = MultilineTextEditorScreen.class, remap = false)
public abstract class MultilineTextEditorScreenLegacyMixin {
    // 接收任务节点介绍面板的内容宽度，其他多行编辑器保持原有默认尺寸
    @Inject(method = "<init>", at = @At("RETURN"))
    private void quest_enhance$receive_description_width(
            Component title,
            ListConfig<String, StringConfig> config,
            ConfigCallback callback,
            CallbackInfo callback_info
    ) {
        ((DescriptionWidthHolder) (Object) this).quest_enhance$setDescriptionContentWidth(
                QuestDescriptionWidthContext.consume()
        );
    }

    // 打开 FTB 原生图片选择器时绑定当前任务介绍内容宽度
    @Inject(method = "openImageSelector", at = @At("HEAD"))
    private void quest_enhance$activate_description_width(CallbackInfo callback_info) {
        int width = ((DescriptionWidthHolder) (Object) this).quest_enhance$getDescriptionContentWidth();
        QuestDescriptionWidthContext.activate(width > 0 ? width : 100);
    }

    // 把描述编辑器中新建图片组件的自适应选项默认设为开启
    @ModifyVariable(method = "openImageSelector", at = @At("STORE"), ordinal = 0)
    private ImageComponent quest_enhance$enable_fit_by_default(ImageComponent component) {
        component.setFit(true);
        return component;
    }
}
