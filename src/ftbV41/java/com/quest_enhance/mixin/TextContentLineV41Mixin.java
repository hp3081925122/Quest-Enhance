package com.quest_enhance.mixin;

import com.quest_enhance.client.description.PlayerPersistentDataClient;
import com.quest_enhance.client.description.V41GifImageWidget;
import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.TextField;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.util.component.QuestDescriptionLine;
import dev.ftb.mods.ftbquests.util.component.TextContentLine;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 仅在新版 FTB Quests（>= 2101.1.40）启用：
// 1) 为封装了 ImageComponent（如本模组 GIF）的文本行生成专用动图控件；
// 2) 在构造文本描述控件时解析玩家持久化数据占位符（同时兼容任务详情页与编辑器实时预览）。
@Mixin(value = TextContentLine.class, remap = false)
public abstract class TextContentLineV41Mixin {
    @Shadow
    @Final
    private Component text;

    @Inject(method = "createWidget", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$create_gif_widget(
            Panel parent,
            Quest quest,
            QuestDescriptionLine.EditCallback edit_callback,
            boolean preview,
            CallbackInfoReturnable<Widget> callback_info
    ) {
        if (this.text != null && this.text.getContents() instanceof ImageComponent image_component) {
            boolean can_edit = !preview
                    && quest != null
                    && quest.getQuestFile() != null
                    && quest.getQuestFile().canEdit();
            callback_info.setReturnValue(
                    new V41GifImageWidget(parent, image_component, this.text, edit_callback, can_edit)
            );
        }
    }

    @Redirect(
            method = "createWidget",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftblibrary/ui/TextField;setText(Lnet/minecraft/network/chat/Component;)Ldev/ftb/mods/ftblibrary/ui/TextField;"
            )
    )
    private TextField quest_enhance$resolve_player_persistent_data(TextField field, Component component) {
        return field.setText(PlayerPersistentDataClient.resolve(component).orElse(component));
    }
}
