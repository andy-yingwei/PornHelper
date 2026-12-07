package com.example.pornhelper.helper;

import com.example.pornhelper.actor.ActorLite;
import com.example.pornhelper.video.VideoLite;
import com.example.pornhelper.studio.Studio;
import com.example.pornhelper.table.FavoriteActor;
import com.example.pornhelper.table.FavoriteVideo;
import com.example.pornhelper.table.FavoriteStudio;
import com.example.pornhelper.table.FavoriteShortVideo;
import com.example.pornhelper.shortVideo.ShortVideo;

import java.util.ArrayList;
import java.util.List;

/**
 * ============================================================
 * FavoriteMapper
 * ============================================================

 * 收藏数据转换工具类（表实体 → UI 列表项）

 * ------------------------------------------------------------
 * 职责
 * ------------------------------------------------------------

 * 把收藏表实体（table 包的 FavoriteXxx，Room 持久化对象）
 * 转换为列表 Adapter 可直接消费的 Lite 对象（ActorLite /
 * VideoLite / Studio），供收藏页 RecyclerView 渲染

 * 处于数据层与 UI 层之间，避免 Adapter 直接依赖 Room 实体：

 *   FavoriteXxxDao → List<FavoriteXxx> → ★FavoriteMapper★ → List<XxxLite> → Adapter
 *      (数据层)         (table 包)         (本类·helper)       (UI 包)        (列表)

 * ------------------------------------------------------------
 * 核心约定
 * ------------------------------------------------------------

 * 1. favorite 字段一律硬编码为 true
 *    数据能从本类产出，前提是其已存在于收藏表中，
 *    故必然处于"已收藏"状态。收藏页因此无需再查表判断，
 *    Adapter 可直接显示已收藏样式（零查询、零判断）

 * 2. 批量方法永不返回 null
 *    入参为 null 时返回空 ArrayList；单条转换失败则跳过，
 *    不向 List 中塞 null，避免 Adapter.getItem() 出现 NPE

 * 3. 收藏表未存储的字段用 "" 占位
 *    配合 Adapter 中 TextUtils.isEmpty() 守卫，
 *    信息条会自动跳过这些空字段，不影响显示

 * 4. 纯工具类
 *    final 类 + 私有构造，只有静态方法，不可实例化、不可继承

 * ------------------------------------------------------------
 * 方法对照
 * ------------------------------------------------------------

 *   单个转换                    批量转换                      输入           输出
 *   toActorLite(FavoriteActor)  toActorLiteList(List)       FavoriteActor → ActorLite
 *   toVideoLite(FavoriteVideo)  toVideoLiteList(List)       FavoriteVideo → VideoLite
 *   toFilmStudio(FavoriteStudio) toFilmStudioList(List)     FavoriteStudio → Studio
 *   toShortVideo(FavoriteShortVideo) toShortVideoList(List) FavoriteShortVideo → ShortVideo

 * 注意：studio 一组的方法名带 Film 前缀，但返回类型为 Studio，
 *       与另两组命名模式不一致，调用时留意

 * ------------------------------------------------------------
 * 使用范例
 * ------------------------------------------------------------

 * 1. 单个转换：
 * <pre>
 * ActorLite lite = FavoriteMapper.toActorLite(favoriteActor);
 * </pre>
 *
 * 2. 批量转换后直接提交给 Adapter：
 * <pre>
 * List&lt;FavoriteActor&gt; list = favoriteActorDao.queryAll();
 * adapter.updateData(FavoriteMapper.toActorLiteList(list));
 * </pre>
 *
 * 3. 无需判空，入参为 null 时得到空列表：
 * <pre>
 * adapter.updateData(FavoriteMapper.toVideoLiteList(null)); // 等价清空列表
 * </pre>
 *
 * 4. 在 ViewModel / Repository 中使用：
 * <pre>
 * LiveData&lt;List&lt;ActorLite&gt;&gt; data =
 *         Transformations.map(dao.queryAllLive(),
 *                 FavoriteMapper::toActorLiteList);
 * </pre>
 *
 * 5. 收藏短视频表 → Feed 控件（数据源由 FavoriteShortVideoDAO 提供）：
 * <pre>
 * feed.submitList(FavoriteMapper.toShortVideoList(FavoriteShortVideoDAO.findAll()));
 * </pre>
 *
 * ------------------------------------------------------------
 * 扩展约定
 * ------------------------------------------------------------

 * 新增收藏类型（如漫画 ComicLite）时，照抄同一模板补一组：
 *
 * <pre>
 * public static ComicLite toComicLite(FavoriteComic c) {
 *     if (c == null) return null;
 *     return new ComicLite(
 *             c.getComicId(), c.getTitle(), c.getCover(),
 *             ...,
 *             true,              // ← 必须在收藏表 → 恒为 true
 *             c.getUrl());
 * }
 *
 * public static List&lt;ComicLite&gt; toComicLiteList(List&lt;FavoriteComic&gt; src) {
 *     List&lt;ComicLite&gt; out = new ArrayList&lt;&gt;();
 *     if (src == null) return out;
 *     for (FavoriteComic c : src) {
 *         ComicLite l = toComicLite(c);
 *         if (l != null) out.add(l);
 *     }
 *     return out;
 * }
 * </pre>
 *
 * 若目标 Lite 含 List 字段（如 ComicLite.tags），
 * 注意表内存的是拼接字符串，需 split 后兜底：
 * 空串 split 会得到 [""] 而非空列表，务必判空后再构造
 *
 * 例外：FavoriteShortVideo 的 tags 存的是 JSON 字符串而非拼接字符串，
 *       实体已提供 toTags() 完成解析与「损坏/空」兜底（返回 emptyList，非 null），
 *       直接调用即可，不要按上面的 split 模板再处理一遍
 *
 * @date 2026-11-27
 * ============================================================
 */

public final class FavoriteMapper {

    // 私有构造，防止实例化
    private FavoriteMapper() {}

    /*-------------- actor -------------- */
    public static ActorLite toActorLite(FavoriteActor f) {
        if (f == null) return null;
        return new ActorLite(
                f.getActorId(),
                f.getName(),
                f.getAvatar(),
                f.getVideoCount(),
                f.getViews(),
                f.getRating(),
                f.getRank(),
                true,
                f.getUrl()
        );
    }

    public static List<ActorLite> toActorLiteList(List<FavoriteActor> src) {
        List<ActorLite> out = new ArrayList<>();
        if (src == null) return out;
        for (FavoriteActor f : src) {
            ActorLite l = toActorLite(f);
            if (l != null) out.add(l);
        }
        return out;
    }

    /*-------------- video -------------- */
    public static VideoLite toVideoLite(FavoriteVideo v) {
        if (v == null) return null;
        return new VideoLite(
                v.getVideoId(),
                v.getTitle(),
                v.getCover(),
                v.getDuration(),
                v.getViews(),
                "",
                v.getRating(),
                v.getSource(),
                "",
                true,
                v.getUrl()
        );
    }

    public static List<VideoLite> toVideoLiteList(List<FavoriteVideo> src) {
        List<VideoLite> out = new ArrayList<>();
        if (src == null) return out;
        for (FavoriteVideo v : src) {
            VideoLite l = toVideoLite(v);
            if (l != null) out.add(l);
        }
        return out;
    }

    /*-------------- studio -------------- */
    public static Studio toFilmStudio(FavoriteStudio s) {
        if (s == null) return null;
        return new Studio(
                s.getStudioId(),
                s.getName(),
                s.getLogo(),
                s.getVideoCount(),
                s.getRating(),
                s.getRank(),
                true,
                s.getUrl()
        );
    }

    public static List<Studio> toFilmStudioList(List<FavoriteStudio> src) {
        List<Studio> out = new ArrayList<>();
        if (src == null) return out;
        for (FavoriteStudio s : src) {
            Studio l = toFilmStudio(s);
            if (l != null) out.add(l);
        }
        return out;
    }

    /*-------------- shortVideo -------------- */

    /**
     * 收藏短视频表实体 → ShortVideo（Feed / Adapter 可直接消费的 UI 模型）。

     * 字段映射（两边字段名一一对应，均按原值直传，不做解析、不补 ""）：
     *   videoId / videoUrl / coverUrl / title / authorName / authorAvatar
     *   likeCount / commentCount / shareCount / duration

     * 三处需要转换 / 约定的地方：
     *  1) liked：表内是 boolean（isLiked()），ShortVideo 的 isLiked 是 String，
     *     统一转 "true" / "false"，与 ShortViewAdapter.isTrue() 口径一致；
     *  2) isFavorite：本类产出的数据必然来自收藏表 → 按核心约定 1 硬编码 "true"，
     *     也与 ShortVideo.isFavorited()（只认 "true"）对齐；
     *  3) tags：表内是 tagsJson，实体 toTags() 已完成 JSON 解析与损坏/空兜底，
     *     这里只做一次防御性拷贝 —— 因 toTags() 在空/异常时返回
     *     Collections.emptyList()（不可变），避免 UI 侧拿到不可修改的集合。

     * 不补 "" 的依据：上述字段收藏表【都有存储】；约定 3 的 "" 占位只用于
     * 「目标模型有、表里没存」的字段。硬补 "" 反而会把 null 伪装成有效值，
     * 干扰 ShortVideo.isContentSame() 的 DiffUtil 判定。
     *
     * @param f FavoriteShortVideo 表实体；null 返回 null（单条转换约定）
     * @return ShortVideo；f 为 null 时返回 null
     */
    public static ShortVideo toShortVideo(FavoriteShortVideo f) {
        if (f == null) return null;

        // ShortVideo 只有无参构造与 5 参构造（videoId/videoUrl/coverUrl/title/tags），
        // 其余 8 个字段无构造参数，故统一走无参构造 + setter，避免两套写法混用。
        ShortVideo out = new ShortVideo();
        out.setVideoId(f.getVideoId());
        out.setVideoUrl(f.getVideoUrl());
        out.setCoverUrl(f.getCoverUrl());
        out.setTitle(f.getTitle());
        out.setAuthorName(f.getAuthorName());
        out.setAuthorAvatar(f.getAuthorAvatar());
        out.setLikeCount(f.getLikeCount());
        out.setCommentCount(f.getCommentCount());
        out.setShareCount(f.getShareCount());
        out.setDuration(f.getDuration());
        out.setIsLiked(f.isLiked() ? "true" : "false");
        out.setIsFavorite("true");

        List<String> tags = f.toTags();
        out.setTags(tags == null ? new ArrayList<>() : new ArrayList<>(tags));
        return out;
    }

    /**
     * 批量转换。入参通常来自 FavoriteShortVideoDAO.findAll() / findByLiked() /
     * findByTitleLike()，本类不 import DAO、不查库，保持纯工具类分层。

     * 遵循核心约定 2：src 为 null 返回空 ArrayList；单条转换失败（null 元素）
     * 直接跳过，绝不向结果里塞 null，避免 Adapter.getItem() 出现 NPE。
     */
    public static List<ShortVideo> toShortVideoList(List<FavoriteShortVideo> src) {
        List<ShortVideo> out = new ArrayList<>();
        if (src == null) return out;
        for (FavoriteShortVideo f : src) {
            ShortVideo v = toShortVideo(f);
            if (v != null) out.add(v);
        }
        return out;
    }
}