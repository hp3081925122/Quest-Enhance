package com.quest_enhance.client.description;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.client.integration.PonderIntegration;
import com.quest_enhance.client.media.VideoSupport;
import com.quest_enhance.common.description.QuestDescriptionComponents;
import com.quest_enhance.mixin.TextFieldAccessor;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 复用任务描述文本控件的表格渲染、本地视频点击与思索点击处理逻辑，供新旧 FTB Mixin 共用。
public final class QuestDescriptionFieldHook {
    private QuestDescriptionFieldHook() {
    }

    public static void drawTable(
            Object self,
            GuiGraphics graphics,
            Theme theme,
            int x,
            int y,
            int width,
            CallbackInfo callback_info
    ) {
        Component raw_text = ((TextFieldAccessor) self).quest_enhance$get_raw_text();
        QuestDescriptionTable.find(raw_text).ifPresent(table -> {
            QuestDescriptionTable.draw(graphics, theme, x, y, width, table);
            callback_info.cancel();
        });
    }

    public static void handleVideoClick(Style style, CallbackInfoReturnable<Boolean> callback_info) {
        if (style == null || style.getClickEvent() == null) {
            return;
        }

        ClickEvent click_event = style.getClickEvent();
        String click_value = click_event.getValue();
        if (click_event.getAction() == ClickEvent.Action.CHANGE_PAGE
                && click_value.startsWith(QuestDescriptionTable.CLICK_PREFIX)) {
            callback_info.setReturnValue(true);
            return;
        }
        if (click_event.getAction() != ClickEvent.Action.CHANGE_PAGE
                || !click_value.startsWith(QuestDescriptionVideo.CLICK_PREFIX)) {
            return;
        }

        String encoded_path = click_value.substring(QuestDescriptionVideo.CLICK_PREFIX.length());
        QuestDescriptionVideo.decodePath(encoded_path).ifPresentOrElse(
                VideoSupport::open,
                () -> QuestEnhance.LOGGER.error(
                        "Failed to decode a quest description video path: {}",
                        encoded_path
                )
        );
        callback_info.setReturnValue(true);
    }

    public static void handlePonderClick(Style style, CallbackInfoReturnable<Boolean> callback_info) {
        if (style == null || style.getClickEvent() == null) {
            return;
        }
        ClickEvent click_event = style.getClickEvent();
        String click_value = click_event.getValue();
        if (click_event.getAction() != ClickEvent.Action.CHANGE_PAGE
                || !click_value.startsWith(QuestDescriptionComponents.PONDER_CLICK_PREFIX)) {
            return;
        }
        ResourceLocation item_id = ResourceLocation.tryParse(
                click_value.substring(QuestDescriptionComponents.PONDER_CLICK_PREFIX.length())
        );
        if (item_id != null) {
            PonderIntegration.open(item_id);
        }
        callback_info.setReturnValue(true);
    }
}
