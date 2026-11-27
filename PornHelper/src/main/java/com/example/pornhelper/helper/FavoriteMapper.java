package com.example.pornhelper.helper;

import com.example.pornhelper.actor.ActorLite;
import com.example.pornhelper.video.VideoLite;
import com.example.pornhelper.studio.Studio;
import com.example.pornhelper.table.FavoriteActor;
import com.example.pornhelper.table.FavoriteVideo;
import com.example.pornhelper.table.FavoriteStudio;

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
}