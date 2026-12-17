package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.table.FavoriteVideo;
import com.example.pornhelper.video.VideoLite;
import com.example.pornhelper.video.VideoProfile;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 视频仓库抽象基类：统一持有视频列表 / 视频详情 / 短剧 m3u8 / 收藏四条数据流的 LiveData、
 * 作废版本号与 IO 线程池，并以抽象方法声明抓取入口，具体网络/解析由子类实现。

 * 本类与 RepositoryShortVideoBase 完全独立：不继承、不持有短视频字段、不调用 resetShortVideo()。
 * 短视频流由独立的 RepositoryShortVideoBase 负责，页面/Model 需要时分别持有并分别 reset。

 * 版本号语义：
 *   videoListVersion     → fetchVideos（列表流，写 videoListLive）
 *   videoDetailVersion   → fetchVideoDetail（视频详情，写 videoDetailLive）
 *   m3u8Version     → fetchM3u8（短剧每集播放地址，写 m3u8Live）
 *   favoriteVersion      → fetchFavoriteVideos（本地收藏库，写 favoriteVideosLive）

 * 版本号用 AtomicInteger：incrementAndGet() 原子自增且返回新值（等价 ++x），get() 原子读。

 * 版本号通用检查模板：
 *   int v = videoListVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != videoListVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != videoListVersion.get()) return;  // 后台：写结果前再对号
 *       videoListLive.postValue(result);          // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryVideoBase {

    protected static final String TAG = "RepoVideo";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger videoListVersion = new AtomicInteger(0);
    protected final AtomicInteger videoDetailVersion = new AtomicInteger(0);
    protected final AtomicInteger m3u8Version = new AtomicInteger(0);
    protected final AtomicInteger favoriteVersion = new AtomicInteger(0);

    /**
     * 视频列表最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     * （本类只有视频列表流有分页，其余三条流无 maxPage 语义）
     */
    protected volatile boolean isLoadedListMaxPage = false;

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「收藏了 N 部视频」） */
    protected final MutableLiveData<String> videoInfo = new MutableLiveData<>("");
    /** 视频列表最大页数 */
    protected final MutableLiveData<Integer> videoMaxPage = new MutableLiveData<>(1);
    /** 视频错误事件（本类所有数据流共用；短视频错误流由 RepositoryShortVideoBase 独立持有） */
    protected final MutableLiveData<String> videoError = new MutableLiveData<>();
    /** 视频列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<VideoLite>>> videoListLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /** 视频 / 短剧详情：裸数据流，null 表示清空旧值；页面 observer 对 null 不关 loading */
    protected final MutableLiveData<VideoProfile> videoDetailLive = new MutableLiveData<>();
    /** 短剧每集 m3u8 地址：裸数据流，null 表示清空 */
    protected final MutableLiveData<String> m3u8Live = new MutableLiveData<>();
    /** 收藏视频列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<FavoriteVideo>>> favoriteVideosLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));

    public MutableLiveData<String> getVideoInfo() { return videoInfo; }
    public MutableLiveData<Integer> getVideoMaxPage() { return videoMaxPage; }
    public MutableLiveData<String> getVideoError() { return videoError; }
    public MutableLiveData<Resource<List<VideoLite>>> getVideoListLive() { return videoListLive; }
    public MutableLiveData<VideoProfile> getVideoDetailLive() { return videoDetailLive; }
    public MutableLiveData<String> getM3u8Live() { return m3u8Live; }
    public MutableLiveData<Resource<List<FavoriteVideo>>> getFavoriteVideosLive() { return favoriteVideosLive; }

    /**
     * 重置本仓库视频列表流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetVideoList()} 做补充清理，不要覆写本方法。
     */
    public final void resetVideoList() {
        videoListVersion.incrementAndGet();
        isLoadedListMaxPage = false;

        videoInfo.setValue("");
        videoMaxPage.setValue(1);
        videoListLive.setValue(Resource.success(new ArrayList<>()));

        onResetVideoList();
    }

    /** 子类钩子：在 resetVideoList 末尾、主线程回调。默认空实现。 */
    protected void onResetVideoList() {}

    /**
     * 重置本仓库视频详情流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetVideoDetail()} 做补充清理，不要覆写本方法。
     */
    public final void resetVideoDetail() {
        videoDetailVersion.incrementAndGet();
        videoInfo.setValue("");

        videoDetailLive.setValue(null);

        onResetVideoDetail();
    }

    /** 子类钩子：在 resetVideoDetail 末尾、主线程回调。默认空实现。 */
    protected void onResetVideoDetail() {}

    /**
     * 重置本仓库短剧 m3u8 流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetDramaM3u8()} 做补充清理，不要覆写本方法。
     */
    public final void resetM3u8() {
        m3u8Version.incrementAndGet();

        m3u8Live.setValue(null);

        onResetDramaM3u8();
    }

    /** 子类钩子：在 resetM3u8 末尾、主线程回调。默认空实现。 */
    protected void onResetDramaM3u8() {}

    /**
     * 重置本仓库收藏流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetFavoriteVideos()} 做补充清理，不要覆写本方法。
     */
    public final void resetFavoriteVideos() {
        favoriteVersion.incrementAndGet();

        favoriteVideosLive.setValue(Resource.success(new ArrayList<>()));

        onResetFavoriteVideos();
    }

    /** 子类钩子：在 resetFavoriteVideos 末尾、主线程回调。默认空实现。 */
    protected void onResetFavoriteVideos() {}

    /**
     * 让 isLoadedListMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     * （原方法名 {@code invalidateTagMaxPage} 是从 Tag 复制粘贴的笔误，已修正）
     */
    public void invalidateVideoListMaxPage() {
        isLoadedListMaxPage = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取视频列表（日本 / 国产等）。
     * 子类负责：推进 videoListVersion、postValue(loading)、请求、解析、
     * 推进 videoMaxPage、向 videoListLive 投递 success/error。
     *
     * @param url       视频列表接口地址
     */
    public abstract void fetchVideos(String url);

    /**
     * 抓取视频播放详情。
     * 子类负责：推进 videoDetailVersion、postValue(null) 清旧值、请求、解析、
     * 向 videoDetailLive 投递 VideoProfile（失败只发 videoError）。
     *
     * @param url 视频详情接口地址
     */
    public abstract void fetchVideoDetail(String url);

    /**
     * 抓取每集 m3u8 播放地址。
     * 子类负责：推进 dramaM3u8Version、postValue(null) 清旧值、请求、解析、
     * 向 dramaM3u8Live 投递结果。
     *
     * @param url 某视频播放接口地址
     */
    public abstract void fetchM3u8(String url);

    /**
     * 抓取收藏视频（本地数据库）。
     * 子类负责：推进 favoriteVersion、postValue(loading)、查询、向 favoriteVideosLive 投递结果。
     */
    public abstract void fetchFavoriteVideos();
}