package com.quest_enhance.mixin;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.client.canvas.ChapterCanvasGif;
import com.quest_enhance.client.clipboard.ChapterClipboardImage;
import com.quest_enhance.client.clipboard.WindowsClipboardImage;
import com.quest_enhance.client.description.QuestDescriptionGif;
import com.quest_enhance.client.description.QuestDescriptionWidthContext;
import dev.ftb.mods.ftblibrary.client.config.ConfigCallback;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableList;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableString;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.widget.MultilineTextBox;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftbquests.client.gui.MultilineTextEditorScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.loading.FMLPaths;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionEditorAccess;
import org.hp.hpslib.media.AnimatedGifCache;
import org.hp.hpslib.media.LocalImageAssets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Mixin(value = MultilineTextEditorScreen.class, remap = false)
public abstract class MultilineTextEditorScreenMixin {
    @Unique
    private int quest_enhance$description_content_width;

    @Shadow
    @Final
    private MultilineTextBox textBox;

    // 接收任务节点介绍面板的内容宽度，其他多行编辑器保持原有默认尺寸
    @Inject(method = "<init>", at = @At("RETURN"))
    private void quest_enhance$receive_description_width(
            Component title,
            EditableList<String, EditableString> config,
            ConfigCallback callback,
            CallbackInfo callback_info
    ) {
        this.quest_enhance$description_content_width = QuestDescriptionWidthContext.consume();
    }

    // 打开 FTB 原生图片选择器时绑定当前任务介绍内容宽度
    @Inject(method = "openImageSelector", at = @At("HEAD"))
    private void quest_enhance$activate_description_width(CallbackInfo callback_info) {
        QuestDescriptionWidthContext.activate(
                this.quest_enhance$description_content_width > 0
                        ? this.quest_enhance$description_content_width
                        : 100
        );
    }

    // 把描述编辑器中新建图片组件的自适应选项默认设为开启
    @ModifyVariable(method = "openImageSelector", at = @At("STORE"), ordinal = 0)
    private ImageComponent quest_enhance$enable_fit_by_default(ImageComponent component) {
        component.setFit(true);
        return component;
    }

    // 在任务描述文本框聚焦时优先处理剪贴板图片（支持截图位图、多选本地图片文件与 GIF 动图）
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$paste_clipboard_image(Key key, CallbackInfoReturnable<Boolean> callback_info) {
        if (!this.textBox.isFocused() || !key.paste()) {
            return;
        }

        // 通过 Windows 原生接口读取全部图片并保留普通文本粘贴行为
        List<WindowsClipboardImage.ClipboardImageItem> items;
        try {
            items = WindowsClipboardImage.readAll();
            if (items.isEmpty()) {
                return;
            }
        } catch (IOException | RuntimeException exception) {
            QuestEnhance.LOGGER.error("Failed to read clipboard images", exception);
            return;
        }

        callback_info.setReturnValue(true);

        // 将剪贴板图片按顺序保存为可持久化的 PNG 或 GIF 资源并逐条插入描述
        Path output_directory = FMLPaths.CONFIGDIR.get()
                .resolve(QuestEnhance.MOD_ID)
                .resolve("assets")
                .resolve(QuestEnhance.MOD_ID)
                .resolve("textures")
                .resolve("ftb");
        try {
            Files.createDirectories(output_directory);
        } catch (IOException | RuntimeException exception) {
            QuestEnhance.LOGGER.error("Failed to prepare clipboard image directory {}", output_directory, exception);
            return;
        }

        int image_width = this.quest_enhance$description_content_width > 0
                ? this.quest_enhance$description_content_width
                : 100;
        StringBuilder inserted_markup = new StringBuilder();
        for (WindowsClipboardImage.ClipboardImageItem item : items) {
            try {
                if (item.isGif()) {
                    String file_name = ChapterClipboardImage.nextFileName("gif");
                    Path output_path = output_directory.resolve(file_name);
                    Files.write(output_path, item.gif_bytes());

                    Identifier resource_location = Identifier.fromNamespaceAndPath(
                            QuestEnhance.MOD_ID,
                            "textures/ftb/" + file_name
                    );
                    AnimatedGifCache.DecodedGif decoded = ChapterCanvasGif.registerLocalGif(resource_location, item.gif_bytes());
                    int image_height = QuestDescriptionWidthContext.calculateHeight(
                            image_width,
                            decoded.isReady() ? decoded.width() : image_width,
                            decoded.isReady() ? decoded.height() : image_width
                    );
                    inserted_markup.append('\n').append(QuestDescriptionGif.createMarkup(new QuestDescriptionGif.GifData(
                            resource_location,
                            image_width,
                            image_height,
                            ImageComponent.ImageAlign.CENTER,
                            true,
                            ""
                    )));
                    QuestEnhance.LOGGER.info("Pasted clipboard GIF to {}", output_path);
                } else if (item.isStaticImage()) {
                    BufferedImage buffered_image = item.static_image();
                    String file_name = ChapterClipboardImage.nextFileName("png");
                    Path output_path = output_directory.resolve(file_name);
                    if (!ImageIO.write(buffered_image, "png", output_path.toFile())) {
                        throw new IOException("No PNG writer is available");
                    }

                    // 通过 HPSlib 动态注册刚保存的纹理，避免粘贴一次就重载整个资源包
                    Identifier resource_location = Identifier.fromNamespaceAndPath(
                            QuestEnhance.MOD_ID,
                            "textures/ftb/" + file_name
                    );
                    LocalImageAssets.registerFromFile(resource_location, output_path);

                    // 按任务介绍区宽度和原图比例计算图片组件尺寸
                    int image_height = QuestDescriptionWidthContext.calculateHeight(
                            image_width,
                            buffered_image.getWidth(),
                            buffered_image.getHeight()
                    );
                    inserted_markup.append("\n{image:").append(resource_location)
                            .append(" width:").append(image_width)
                            .append(" height:").append(image_height)
                            .append(" align:center fit:true}");
                    QuestEnhance.LOGGER.info("Pasted clipboard image to {}", output_path);
                }
            } catch (IOException | RuntimeException exception) {
                QuestEnhance.LOGGER.error("Failed to paste clipboard image item '{}'", item.source_name(), exception);
            }
        }

        if (!inserted_markup.isEmpty()) {
            ((QuestDescriptionEditorAccess) (Object) this).hpslib$insertAtEndOfLine(inserted_markup.toString());
        }
    }
}
