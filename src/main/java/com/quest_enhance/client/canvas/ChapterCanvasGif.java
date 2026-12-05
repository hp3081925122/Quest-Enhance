package com.quest_enhance.client.canvas;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.mixin.ChapterImageAccessor;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import net.minecraft.resources.ResourceLocation;
import org.hp.hpslib.media.AnimatedGifCache;

import java.util.Optional;

public final class ChapterCanvasGif {
    private static final String PREFIX = "quest_enhance:gif_v1:";

    private ChapterCanvasGif() {
    }

    // 判断章节图片是否是本模组保存的 GIF 并读取资源标识
    public static Optional<GifData> getGifData(ChapterImage image) {
        String click = ChapterImageClickData.get(image);
        if (!click.startsWith(PREFIX)) {
            return Optional.empty();
        }

        return ResourceLocation.read(click.substring(PREFIX.length())).result().map(GifData::new);
    }

    // 修改 GIF 时继续复用 FTB 原生点击字段保存资源标识
    public static void setGif(ChapterImage image, ResourceLocation resource_location) {
        ChapterImageClickData.set(image, PREFIX + resource_location);
    }

    // 创建按 GIF 原始比例缩放的章节画布对象
    public static ChapterImage create(Chapter chapter, ResourceLocation resource_location, double x, double y) {
        double aspect_ratio = getAspectRatio(resource_location).orElse(1.0D);
        double width = 4.0D;
        ChapterImage image = new ChapterImage(0L, chapter)
                .setPosition(x, y)
                .setImage(Color4I.DARK_GRAY);
        ChapterImageAccessor accessor = (ChapterImageAccessor) (Object) image;
        accessor.quest_enhance$set_width(width);
        accessor.quest_enhance$set_height(Math.max(0.25D, width / aspect_ratio));
        setGif(image, resource_location);
        return image;
    }

    // 委托 HPSlib 解码并缓存 GIF 帧，返回当前动画帧的动态纹理图标；解码失败时返回空值交由调用方绘制占位背景
    public static Optional<Icon> getCurrentFrame(ResourceLocation resource_location) {
        try {
            AnimatedGifCache.DecodedGif decoded = AnimatedGifCache.getOrDecodeResource(resource_location);
            if (!decoded.isReady()) {
                return Optional.empty();
            }
            return Optional.of(Icon.getIcon(decoded.currentFrameTexture()));
        } catch (RuntimeException exception) {
            QuestEnhance.LOGGER.error("Failed to update GIF animation {}", resource_location, exception);
            return Optional.empty();
        }
    }

    // 读取 GIF 逻辑尺寸宽高比，用于创建时保持原图比例
    public static Optional<Double> getAspectRatio(ResourceLocation resource_location) {
        AnimatedGifCache.DecodedGif decoded = AnimatedGifCache.getOrDecodeResource(resource_location);
        return decoded.isReady() ? Optional.of(decoded.aspectRatio()) : Optional.empty();
    }

    public record GifData(ResourceLocation resource_location) {
    }
}
