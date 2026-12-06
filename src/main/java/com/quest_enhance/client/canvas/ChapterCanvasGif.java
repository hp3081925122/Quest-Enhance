package com.quest_enhance.client.canvas;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.mixin.ChapterImageAccessor;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.hp.hpslib.media.AnimatedGifCache;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ChapterCanvasGif {
    private static final String PREFIX = "quest_enhance:gif_v1:";
    private static final String RESOURCE_GIF_CACHE_PREFIX = "hpslib_res_gif|";
    private static final String LOCAL_GIF_CACHE_PREFIX = "quest_enhance_local_gif|";
    private static final int MAX_LOCAL_FALLBACK_ENTRIES = 16;

    // 兜底缓存：当资源管理器索引未刷新（如启用了资源包缓存优化模组）时，直接从配置目录加载刚粘贴的 GIF
    private static final Map<ResourceLocation, AnimatedGifCache.DecodedGif> LOCAL_FALLBACK_CACHE =
            new LinkedHashMap<>(16, 0.75F, true);
    private static final Set<ResourceLocation> MISSING_LOCAL_GIFS = new HashSet<>();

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

    // 创建按 GIF 原始比例缩放的章节画布对象（默认宽度 4.0）
    public static ChapterImage create(Chapter chapter, ResourceLocation resource_location, double x, double y) {
        double aspect_ratio = getAspectRatio(resource_location).orElse(1.0D);
        double width = 4.0D;
        return create(chapter, resource_location, x, y, width, Math.max(0.25D, width / aspect_ratio));
    }

    // 创建指定画布尺寸的 GIF 章节画布对象，供剪贴板粘贴按原图像素比例排版使用
    public static ChapterImage create(
            Chapter chapter,
            ResourceLocation resource_location,
            double x,
            double y,
            double width,
            double height
    ) {
        ChapterImage image = new ChapterImage(0L, chapter)
                .setPosition(x, y)
                .setImage(Color4I.DARK_GRAY);
        ChapterImageAccessor accessor = (ChapterImageAccessor) (Object) image;
        accessor.quest_enhance$set_width(Math.max(0.25D, width));
        accessor.quest_enhance$set_height(Math.max(0.25D, height));
        setGif(image, resource_location);
        return image;
    }

    // 剪贴板 GIF 落盘后立即注册并解码，确保无需重载资源包（F3+T）即可立刻播放
    public static synchronized AnimatedGifCache.DecodedGif registerLocalGif(
            ResourceLocation resource_location,
            byte[] gif_bytes
    ) {
        MISSING_LOCAL_GIFS.remove(resource_location);
        LOCAL_FALLBACK_CACHE.remove(resource_location);
        AnimatedGifCache.clearPrefix(RESOURCE_GIF_CACHE_PREFIX + resource_location);
        AnimatedGifCache.clearPrefix(LOCAL_GIF_CACHE_PREFIX + resource_location);

        AnimatedGifCache.DecodedGif resource_decoded = AnimatedGifCache.getOrDecodeResource(resource_location);
        if (resource_decoded.isReady()) {
            return resource_decoded;
        }

        // 若资源管理器尚未发现新文件，清除失败缓存并直接使用原始字节解码后记入本地兜底缓存
        AnimatedGifCache.clearPrefix(RESOURCE_GIF_CACHE_PREFIX + resource_location);
        AnimatedGifCache.DecodedGif local_decoded = AnimatedGifCache.getOrDecode(
                LOCAL_GIF_CACHE_PREFIX + resource_location,
                gif_bytes
        );
        if (local_decoded.isReady()) {
            putLocalFallback(resource_location, local_decoded);
        }
        return local_decoded;
    }

    // 清理指定 GIF 的解码缓存与动态帧纹理（供 /questenhance cleanup 删除文件时调用）
    public static synchronized void invalidateGif(ResourceLocation resource_location) {
        if (resource_location == null) {
            return;
        }
        LOCAL_FALLBACK_CACHE.remove(resource_location);
        MISSING_LOCAL_GIFS.remove(resource_location);
        AnimatedGifCache.clearPrefix(RESOURCE_GIF_CACHE_PREFIX + resource_location);
        AnimatedGifCache.clearPrefix(LOCAL_GIF_CACHE_PREFIX + resource_location);
    }

    // 委托 HPSlib 解码并缓存 GIF 帧，返回当前动画帧的动态纹理图标；解码失败时返回空值交由调用方绘制占位背景
    public static Optional<Icon> getCurrentFrame(ResourceLocation resource_location) {
        try {
            AnimatedGifCache.DecodedGif decoded = resolveGif(resource_location);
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
        AnimatedGifCache.DecodedGif decoded = resolveGif(resource_location);
        return decoded.isReady() ? Optional.of(decoded.aspectRatio()) : Optional.empty();
    }

    // 优先使用本地已注册兜底缓存，其次从资源管理器读取，最后回退读取配置目录本地文件
    private static synchronized AnimatedGifCache.DecodedGif resolveGif(ResourceLocation resource_location) {
        AnimatedGifCache.DecodedGif local_cached = LOCAL_FALLBACK_CACHE.get(resource_location);
        if (local_cached != null && local_cached.isReady()) {
            return local_cached;
        }

        AnimatedGifCache.DecodedGif decoded = AnimatedGifCache.getOrDecodeResource(resource_location);
        if (decoded.isReady()) {
            return decoded;
        }

        if (!isLocalGifAsset(resource_location) || MISSING_LOCAL_GIFS.contains(resource_location)) {
            return decoded;
        }

        Path asset_root = FMLPaths.CONFIGDIR.get()
                .resolve(QuestEnhance.MOD_ID)
                .resolve("assets")
                .resolve(QuestEnhance.MOD_ID)
                .toAbsolutePath()
                .normalize();
        Path gif_path = asset_root.resolve(resource_location.getPath()).normalize();
        if (!gif_path.startsWith(asset_root) || !Files.isRegularFile(gif_path)) {
            MISSING_LOCAL_GIFS.add(resource_location);
            return decoded;
        }

        try {
            byte[] gif_bytes = Files.readAllBytes(gif_path);
            AnimatedGifCache.clearPrefix(RESOURCE_GIF_CACHE_PREFIX + resource_location);
            AnimatedGifCache.DecodedGif local_decoded = AnimatedGifCache.getOrDecode(
                    LOCAL_GIF_CACHE_PREFIX + resource_location,
                    gif_bytes
            );
            if (local_decoded.isReady()) {
                putLocalFallback(resource_location, local_decoded);
                return local_decoded;
            }
        } catch (IOException | RuntimeException exception) {
            QuestEnhance.LOGGER.warn("Failed to load local GIF asset fallback {}: {}", resource_location, exception.getMessage());
        }
        MISSING_LOCAL_GIFS.add(resource_location);
        return decoded;
    }

    private static void putLocalFallback(ResourceLocation resource_location, AnimatedGifCache.DecodedGif decoded) {
        LOCAL_FALLBACK_CACHE.put(resource_location, decoded);
        if (LOCAL_FALLBACK_CACHE.size() <= MAX_LOCAL_FALLBACK_ENTRIES) {
            return;
        }
        Iterator<Map.Entry<ResourceLocation, AnimatedGifCache.DecodedGif>> iterator =
                LOCAL_FALLBACK_CACHE.entrySet().iterator();
        while (LOCAL_FALLBACK_CACHE.size() > MAX_LOCAL_FALLBACK_ENTRIES && iterator.hasNext()) {
            Map.Entry<ResourceLocation, AnimatedGifCache.DecodedGif> oldest = iterator.next();
            AnimatedGifCache.clearPrefix(LOCAL_GIF_CACHE_PREFIX + oldest.getKey());
            iterator.remove();
        }
    }

    private static boolean isLocalGifAsset(ResourceLocation resource_location) {
        return resource_location != null
                && resource_location.getNamespace().equals(QuestEnhance.MOD_ID)
                && resource_location.getPath().startsWith("textures/")
                && resource_location.getPath().toLowerCase(Locale.ROOT).endsWith(".gif");
    }

    public record GifData(ResourceLocation resource_location) {
    }
}
