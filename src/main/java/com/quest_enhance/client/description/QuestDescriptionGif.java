package com.quest_enhance.client.description;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.client.canvas.ChapterCanvasGif;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.client.icon.IconRenderer;
import dev.ftb.mods.ftblibrary.client.util.ClientTextComponentUtils;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.Locale;
import java.util.Map;

public final class QuestDescriptionGif {
    private static final String PROPERTY = "quest_enhance_gif";
    private static final String WIDTH_PROPERTY = "width";
    private static final String HEIGHT_PROPERTY = "height";
    private static final String ALIGN_PROPERTY = "align";
    private static final String FIT_PROPERTY = "fit";
    private static final String TEXT_PROPERTY = "text";
    private static final int DEFAULT_WIDTH = 200;

    private QuestDescriptionGif() {
    }

    // 在 FTB Library 解析任务描述时识别本模组的 GIF 标记
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ClientTextComponentUtils.addCustomParser(QuestDescriptionGif::parse));
    }

    // 使用资源标识保存 GIF，避免任务书引用本地绝对路径
    public static String createMarkup(Identifier resource_location) {
        return "{" + PROPERTY + ":" + resource_location + "}";
    }

    // 保存 GIF 的完整显示参数，供剪贴板粘贴与布局调整保持原图比例
    public static String createMarkup(GifData data) {
        StringBuilder markup = new StringBuilder("{")
                .append(PROPERTY).append(':').append(data.resource_location())
                .append(' ').append(WIDTH_PROPERTY).append(':').append(data.width())
                .append(' ').append(HEIGHT_PROPERTY).append(':').append(data.height())
                .append(' ').append(ALIGN_PROPERTY).append(':').append(data.align().name().toLowerCase(Locale.ROOT));
        if (data.fit()) {
            markup.append(' ').append(FIT_PROPERTY).append(":true");
        }
        if (data.hover_text() != null && !data.hover_text().isBlank()) {
            markup.append(' ').append(TEXT_PROPERTY).append(':')
                    .append(data.hover_text().replace(" ", "%20"));
        }
        return markup.append('}').toString();
    }

    // 将 GIF 标记转换为会在每次绘制时刷新动画帧的图片组件
    private static Component parse(String raw_text, Map<String, String> properties) {
        String raw_location = properties.get(PROPERTY);
        Identifier resource_location = raw_location == null ? null : Identifier.tryParse(raw_location);
        if (!isValidGif(resource_location)) {
            return raw_location == null ? null : Component.translatable("quest_enhance.gif.description.invalid")
                    .withStyle(ChatFormatting.RED);
        }

        double aspect_ratio = ChapterCanvasGif.getAspectRatio(resource_location).orElse(1.0D);
        int width = getDimension(properties, WIDTH_PROPERTY, DEFAULT_WIDTH);
        int height = getDimension(
                properties,
                HEIGHT_PROPERTY,
                Math.max(1, (int) Math.round(width / aspect_ratio))
        );
        ImageComponent.ImageAlign align = parseAlign(properties.getOrDefault(ALIGN_PROPERTY, "center"));
        boolean fit = "true".equals(properties.get(FIT_PROPERTY));
        String hover_text = properties.getOrDefault(TEXT_PROPERTY, "");

        ImageComponent image = new ImageComponent();
        image.setImage(new DynamicGifIcon(resource_location));
        image.setWidth(width);
        image.setHeight(height);
        image.setAlign(align);
        image.setFit(fit);
        MutableComponent component = MutableComponent.create(image);
        if (!hover_text.isBlank()) {
            component.withStyle(Style.EMPTY.withHoverEvent(new HoverEvent.ShowText(
                    Component.literal(hover_text)
            )));
        }
        return component;
    }

    // 限制描述图片尺寸，避免手动编辑任务文件时生成无效控件尺寸
    private static int getDimension(Map<String, String> properties, String key, int default_value) {
        try {
            return Math.max(1, Math.min(Integer.parseInt(properties.getOrDefault(key, Integer.toString(default_value))), 1000));
        } catch (NumberFormatException exception) {
            return default_value;
        }
    }

    // 将对齐字符串映射为 FTB ImageAlign 枚举
    private static ImageComponent.ImageAlign parseAlign(String value) {
        if (value == null) {
            return ImageComponent.ImageAlign.CENTER;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "left" -> ImageComponent.ImageAlign.LEFT;
            case "right" -> ImageComponent.ImageAlign.RIGHT;
            default -> ImageComponent.ImageAlign.CENTER;
        };
    }

    // 仅接受本模组 textures 目录中的 GIF，确保描述标记可随资源包分发
    private static boolean isValidGif(Identifier resource_location) {
        return resource_location != null
                && resource_location.getNamespace().equals(QuestEnhance.MOD_ID)
                && resource_location.getPath().startsWith("textures/")
                && resource_location.getPath().endsWith(".gif");
    }

    // 描述 GIF 的资源和布局数据
    public record GifData(
            Identifier resource_location,
            int width,
            int height,
            ImageComponent.ImageAlign align,
            boolean fit,
            String hover_text
    ) {
    }

    // 委托已有 GIF 解码器，使任务描述和章节画布共用同一组动态纹理
    private static final class DynamicGifIcon extends Icon<DynamicGifIcon> {
        private final Identifier resource_location;

        private DynamicGifIcon(Identifier resource_location) {
            this.resource_location = resource_location;
        }

        @Override
        public IconRenderer<DynamicGifIcon> getRenderer() {
            return (icon, graphics, x, y, width, height) -> IconHelper.renderIcon(
                    ChapterCanvasGif.getCurrentFrame(icon.resource_location).orElse(Color4I.DARK_GRAY),
                    graphics,
                    x,
                    y,
                    width,
                    height
            );
        }

        @Override
        public String toString() {
            return this.resource_location.toString();
        }
    }
}
