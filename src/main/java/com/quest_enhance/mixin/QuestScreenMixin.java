package com.quest_enhance.mixin;

import com.quest_enhance.common.ChapterBackground;
import com.quest_enhance.common.canvas.ChapterImageSelectionAccess;
import com.quest_enhance.QuestEnhance;
import dev.ftb.mods.ftblibrary.client.gui.GuiHelper;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import com.quest_enhance.client.clipboard.ChapterClipboardImage;
import com.quest_enhance.client.clipboard.QuestEnhanceClipboardEntry;
import com.quest_enhance.client.quest.QuestSelectionTransform;
import com.mojang.datafixers.util.Pair;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.platform.network.Play2ServerNetworking;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftbquests.client.gui.CustomToast;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPositionableButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.net.CopyChapterImageMessage;
import dev.ftb.mods.ftbquests.net.CopyQuestMessage;
import dev.ftb.mods.ftbquests.net.CreateObjectMessage;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import dev.ftb.mods.ftbquests.quest.Movable;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestLink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = QuestScreen.class, remap = false)
public abstract class QuestScreenMixin {
    // 范围选取只跳过显式标记的画板图片，不改变普通点击选取
    @Inject(
            method = "lambda$selectAllQuestsInBox$0",
            at = @At("HEAD"),
            cancellable = true
    )
    private void quest_enhance$skip_excluded_image_in_box_selection(
            Rect2i selection,
            double offset_x,
            double offset_y,
            Widget widget,
            CallbackInfo callback_info
    ) {
        if (!(widget instanceof QuestPositionableButton positionable)
                || !(positionable.moveAndDeleteFocus() instanceof ChapterImage image)) {
            return;
        }

        if (((ChapterImageSelectionAccess) (Object) image).quest_enhance$is_excluded_from_box_selection()) {
            callback_info.cancel();
        }
    }

    @Unique
    private static final String QUEST_ENHANCE_MULTI_CLIPBOARD = "<quest-enhance-multi>";

    @Unique
    private static List<QuestEnhanceClipboardEntry> quest_enhance$multi_clipboard = List.of();

    @Shadow
    @Final
    private QuestPanel questPanel;

    @Shadow
    MouseButton grabbed;

    @Shadow
    int prevMouseX;

    @Shadow
    int prevMouseY;

    @Unique
    private static final Map<Identifier, Icon<?>> quest_enhance$background_icons = new HashMap<>();

    @Unique
    private static final Map<Chapter, Identifier> quest_enhance$logged_backgrounds = new WeakHashMap<>();

    @Unique
    private static final Color4I QUEST_ENHANCE_SELECTION_BORDER = Color4I.rgb(0xFFFFFF).withAlpha(220);

    @Unique
    private static final Color4I QUEST_ENHANCE_SELECTION_FILL = Color4I.rgb(0x66B2FF).withAlpha(55);

    @Unique
    private boolean quest_enhance$logged_selection_overlay;

    // 在原版任务书背景层绘制当前章节自定义背景，避开其它模组对 BaseScreen.drawBackground 的重定向
    @Inject(
            method = "drawBackground",
            at = @At(
                    value = "FIELD",
                    target = "Ldev/ftb/mods/ftbquests/quest/theme/property/ThemeProperties;WIDGET_BORDER:Ldev/ftb/mods/ftbquests/quest/theme/property/ColorProperty;",
                    shift = At.Shift.BEFORE
            )
    )
    private void quest_enhance$draw_chapter_background(
            GuiGraphicsExtractor graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        Chapter chapter = ((QuestScreenAccessor) (Object) this).quest_enhance$get_selected_chapter();
        if (chapter == null || width <= 0 || height <= 0) {
            return;
        }

        ChapterBackground.get(chapter).ifPresent(resource_id -> {
            Icon<?> background_icon = quest_enhance$background_icons.computeIfAbsent(
                    resource_id,
                    Icon::getIcon
            );
            if (background_icon.isEmpty()) {
                return;
            }

            if (!resource_id.equals(quest_enhance$logged_backgrounds.get(chapter))) {
                QuestEnhance.LOGGER.debug(
                        "Rendering chapter background: chapter={}, resource={}, x={}, y={}, width={}, height={}",
                        chapter.getId(),
                        resource_id,
                        x,
                        y,
                        width,
                        height
                );
                quest_enhance$logged_backgrounds.put(chapter, resource_id);
            }
            IconHelper.renderIcon(background_icon, graphics, x, y, width, height);
        });
    }

    // 启用自定义章节背景时在前景顶层补绘高对比度框选矩形，避免被深色背景或画布装饰图遮挡
    @Inject(method = "drawForeground", at = @At("TAIL"))
    private void quest_enhance$draw_selection_box_overlay(
            GuiGraphicsExtractor graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        if (this.grabbed == null || !((QuestPanelAccessor) (Object) this.questPanel).quest_enhance$is_dragging_selection_box()) {
            this.quest_enhance$logged_selection_overlay = false;
            return;
        }

        Chapter chapter = ((QuestScreenAccessor) (Object) this).quest_enhance$get_selected_chapter();
        if (chapter == null || ChapterBackground.get(chapter).isEmpty()) {
            return;
        }

        QuestScreen screen = (QuestScreen) (Object) this;
        int mouse_x = screen.getMouseX();
        int mouse_y = screen.getMouseY();
        int box_x = Math.min(this.prevMouseX, mouse_x);
        int box_y = Math.min(this.prevMouseY, mouse_y);
        int box_w = Math.abs(mouse_x - this.prevMouseX);
        int box_h = Math.abs(mouse_y - this.prevMouseY);
        if (box_w <= 0 || box_h <= 0) {
            return;
        }

        if (!this.quest_enhance$logged_selection_overlay) {
            QuestEnhance.LOGGER.debug(
                    "Drawing selection box overlay above custom chapter background: chapter={}, rect=({}, {}, {}, {})",
                    chapter.getId(),
                    box_x,
                    box_y,
                    box_w,
                    box_h
            );
            this.quest_enhance$logged_selection_overlay = true;
        }
        IconHelper.renderIcon(QUEST_ENHANCE_SELECTION_FILL, graphics, box_x, box_y, box_w, box_h);
        GuiHelper.drawHollowRect(graphics, box_x, box_y, box_w, box_h, QUEST_ENHANCE_SELECTION_BORDER, false);
    }

    // 将多选任务和图片保存为相对左上角的坐标组，替换原生“不支持复制多个对象”分支
    @Inject(method = "copyObjectsToClipboard", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$copy_multiple_objects(CallbackInfoReturnable<Boolean> callback_info) {
        QuestScreenAccessor accessor = (QuestScreenAccessor) this;
        List<Movable> selected_objects = accessor.quest_enhance$get_selected_objects().stream().distinct().toList();
        if (selected_objects.size() <= 1) {
            Movable copied_object = selected_objects.isEmpty() ? null : selected_objects.get(0);
            if (copied_object == null) {
                for (Widget widget : this.questPanel.getWidgets()) {
                    if (widget instanceof QuestPositionableButton positionable && widget.isMouseOver()) {
                        copied_object = positionable.moveAndDeleteFocus();
                        break;
                    }
                }
            }

            // 链接节点必须复制其关联的真实任务，FTB 原生粘贴逻辑只接受任务 ID
            if (copied_object instanceof QuestLink link) {
                Quest quest = link.getRelatedQuest();
                if (quest == null) {
                    QuestScreen.displayError(Component.translatable("quest_enhance.link_copy.missing"));
                    callback_info.setReturnValue(true);
                    return;
                }

                quest.copyToClipboard();
                QuestEnhance.LOGGER.debug("Resolved linked quest copy: quest={}", quest.getId());
                Minecraft.getInstance().getToastManager().addToast(new CustomToast(
                        Component.translatable("ftbquests.quest.copied"),
                        Icons.INFO,
                        Component.literal(quest.getTitle().getString())
                ));
                callback_info.setReturnValue(true);
                return;
            }
            quest_enhance$multi_clipboard = List.of();
            return;
        }

        // 当前批量协议只复用 FTB 已有的任务和章节图片复制消息
        if (selected_objects.stream().anyMatch(object -> !(object instanceof Quest)
                && !(object instanceof ChapterImage))) {
            quest_enhance$multi_clipboard = List.of();
            QuestScreen.displayError(Component.translatable("quest_enhance.multi_copy.unsupported"));
            callback_info.setReturnValue(true);
            return;
        }

        // 以选区最左上对象坐标为粘贴锚点，保证任务和图片之间的相对位置不变
        double anchor_x = selected_objects.stream().mapToDouble(Movable::getX).min().orElse(0.0D);
        double anchor_y = selected_objects.stream().mapToDouble(Movable::getY).min().orElse(0.0D);
        List<QuestEnhanceClipboardEntry> copied_objects = new ArrayList<>(selected_objects.size());
        for (Movable object : selected_objects) {
            copied_objects.add(new QuestEnhanceClipboardEntry(
                    object,
                    object.getX() - anchor_x,
                    object.getY() - anchor_y
            ));
        }
        quest_enhance$multi_clipboard = List.copyOf(copied_objects);
        Widget.setClipboardString(QUEST_ENHANCE_MULTI_CLIPBOARD);
        QuestEnhance.LOGGER.debug(
                "Copied multi-selection: count={}, anchorX={}, anchorY={}",
                copied_objects.size(),
                anchor_x,
                anchor_y
        );
        Minecraft.getInstance().getToastManager().addToast(new CustomToast(
                Component.translatable("ftbquests.quest.copied"),
                Icons.INFO,
                Component.translatable("quest_enhance.multi_copy.count", copied_objects.size())
        ));
        callback_info.setReturnValue(true);
    }

    // 在 Ctrl+V 时将整组对象粘贴到鼠标网格位置，并沿用原生 Shift 控制依赖复制行为
    @Inject(method = "pasteSelectedQuest", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$paste_multiple_objects(
            boolean copy_dependencies,
            Chapter target_chapter,
            CallbackInfoReturnable<Boolean> callback_info
    ) {
        if (quest_enhance$multi_clipboard.size() <= 1
                || !QUEST_ENHANCE_MULTI_CLIPBOARD.equals(Widget.getClipboardString())) {
            return;
        }

        if (target_chapter == null) {
            callback_info.setReturnValue(false);
            return;
        }

        // 为每个条目发送 FTB 原生复制消息，由服务端继续负责完整任务和图片数据复制
        QuestScreenAccessor accessor = (QuestScreenAccessor) this;
        Pair<Double, Double> target = accessor.quest_enhance$invoke_get_snapped_xy();
        QuestEnhance.LOGGER.debug(
                "Pasting multi-selection: count={}, chapter={}, targetX={}, targetY={}, copyDependencies={}",
                quest_enhance$multi_clipboard.size(),
                target_chapter.getId(),
                target.getFirst(),
                target.getSecond(),
                copy_dependencies
        );
        for (QuestEnhanceClipboardEntry entry : quest_enhance$multi_clipboard) {
            double x = target.getFirst() + entry.offset_x();
            double y = target.getSecond() + entry.offset_y();
            QuestEnhance.LOGGER.debug(
                    "Sending multi-copy entry: type={}, source={}, targetX={}, targetY={}",
                    entry.object().getClass().getSimpleName(),
                    entry.object().getMovableID(),
                    x,
                    y
            );
            if (entry.object() instanceof Quest quest) {
                Play2ServerNetworking.send(new CopyQuestMessage(
                        quest.getId(),
                        target_chapter.getId(),
                        x,
                        y,
                        copy_dependencies
                ));
            } else if (entry.object() instanceof ChapterImage image) {
                Play2ServerNetworking.send(new CopyChapterImageMessage(image.getId(), target_chapter.getId(), x, y));
            }
        }
        callback_info.setReturnValue(true);
    }

    // 在画布内优先粘贴剪贴板图片，并保留原生文字和任务粘贴行为
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$paste_clipboard_image(
            Key key,
            CallbackInfoReturnable<Boolean> callback_info
    ) {
        if (!key.paste()) {
            return;
        }

        QuestScreenAccessor accessor = (QuestScreenAccessor) this;
        Chapter chapter = accessor.quest_enhance$get_selected_chapter();
        if (chapter == null || !accessor.quest_enhance$get_file().canEdit()) {
            return;
        }

        // 仅在剪贴板确实含图片时截获 Ctrl+V，按顺序粘贴全部图片；其余情况继续交给 FTB 原生粘贴处理
        Pair<Double, Double> target = accessor.quest_enhance$invoke_get_snapped_xy();
        List<ChapterImage> images = ChapterClipboardImage.pasteAll(
                chapter,
                target.getFirst(),
                target.getSecond(),
                ((QuestScreen) (Object) this).getQuestButtonSize()
        );
        if (images.isEmpty()) {
            return;
        }

        for (ChapterImage image : images) {
            Play2ServerNetworking.send(CreateObjectMessage.requestCreation(image, false));
        }
        ((QuestScreen) (Object) this).refreshQuestPanel();
        callback_info.setReturnValue(true);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$handle_selection_transform(
            Key key,
            CallbackInfoReturnable<Boolean> callback_info
    ) {
        if (!Widget.isCtrlKeyDown()) {
            return;
        }

        boolean shift = Widget.isShiftKeyDown();
        boolean alt = Minecraft.getInstance().hasAltDown();
        QuestSelectionTransform.Operation operation = null;
        if (key.is(82) && shift != alt) {
            operation = shift
                    ? QuestSelectionTransform.Operation.ROTATE_CLOCKWISE
                    : QuestSelectionTransform.Operation.ROTATE_COUNTERCLOCKWISE;
        } else if (key.is(77) && shift != alt) {
            operation = shift
                    ? QuestSelectionTransform.Operation.MIRROR_HORIZONTAL
                    : QuestSelectionTransform.Operation.MIRROR_VERTICAL;
        }

        if (operation == null) {
            return;
        }

        QuestSelectionTransform.apply((QuestScreen) (Object) this, operation);
        callback_info.setReturnValue(true);
    }

}
