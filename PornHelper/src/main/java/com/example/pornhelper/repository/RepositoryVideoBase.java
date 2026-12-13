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
 * 视频仓库抽象基类：统一持有视频 / 短剧 / 收藏四条数据流的 LiveData、作废版本号与 IO 线程池，
 * 并以抽象方法声明抓取入口，具体网络/解析由子类实现。

 * 本类与 RepositoryShortVideoBase 完全独立：不继承、不持有短视频字段、不调用 resetShortVideo()。
 * 短视频流由独立的 RepositoryShortVideoBase 负责，页面/Model 需要时分别持有并分别 reset。

 * 版本号语义：
 *   listVersion     → fetchVideos（以及子类自行添加的其他列表方法，均写 videosLive）
 *   detailVersion   → fetchVideoDetail（以及子类自行添加的其他详情方法，均写 videoDetailLive）
 *   m3u8Version     → fetchM3u8（短剧每集播放地址，写 dramaM3u8Live）
 *   favoriteVersion → fetchFavoriteVideos（本地收藏库，写 favoriteVideosLive）

 * 版本号用 AtomicInteger：incrementAndGet() 原子自增且返回新值（等价 ++x），get() 原子读。

 * 版本号通用检查模板：
 *   int v = listVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != listVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != listVersion.get()) return;  // 后台：写结果前再对号
 *       videosLive.postValue(result);        // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryVideoBase {

    protected static final String TAG = "RepoVideo";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger listVersion = new AtomicInteger(0);
    protected final AtomicInteger detailVersion = new AtomicInteger(0);
    protected final AtomicInteger m3u8Version = new AtomicInteger(0);
    protected final AtomicInteger favoriteVersion = new AtomicInteger(0);

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「收藏了 N 部视频」） */
    protected final MutableLiveData<String> videoInfo = new MutableLiveData<>("");
    /** 视频列表最大页数 */
    protected final MutableLiveData<Integer> videoMaxPage = new MutableLiveData<>(1);
    /** 视频错误事件（本类所有数据流共用；短视频错误流由 RepositoryShortVideoBase 独立持有） */
    protected final MutableLiveData<String> videoError = new MutableLiveData<>();
    /** 视频列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<VideoLite>>> videosLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /** 视频 / 短剧详情：裸数据流，null 表示清空旧值；页面 observer 对 null 不关 loading */
    protected final MutableLiveData<VideoProfile> videoDetailLive = new MutableLiveData<>();
    /** 短剧每集 m3u8 地址：裸数据流，null 表示清空 */
    protected final MutableLiveData<String> dramaM3u8Live = new MutableLiveData<>();
    /** 收藏视频列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<FavoriteVideo>>> favoriteVideosLive =
            new MutableLiveData<>();

    public MutableLiveData<String> getVideoInfo() { return videoInfo; }
    public MutableLiveData<Integer> getVideoMaxPage() { return videoMaxPage; }
    public MutableLiveData<String> getVideoError() { return videoError; }
    public MutableLiveData<Resource<List<VideoLite>>> getVideos() { return videosLive; }
    public MutableLiveData<VideoProfile> getVideoDetail() { return videoDetailLive; }
    public MutableLiveData<String> getDramaM3u8() { return dramaM3u8Live; }
    public MutableLiveData<Resource<List<FavoriteVideo>>> getFavoriteVideos() { return favoriteVideosLive; }

    /**
     * 重置本仓库四条视频数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 本类只负责视频流；短视频流由独立的 RepositoryShortVideoBase 负责，
     * 需要时由页面/Model 分别调用其 resetShortVideo()。
     * 子类若持有额外状态，覆写 {@link #onResetVideo()} 做补充清理，不要覆写本方法。
     */
    public final void resetVideos() {
        listVersion.incrementAndGet();
        detailVersion.incrementAndGet();
        m3u8Version.incrementAndGet();
        favoriteVersion.incrementAndGet();

        videoInfo.setValue("");
        videoMaxPage.setValue(1);
        videosLive.setValue(Resource.success(new ArrayList<>()));
        videoDetailLive.setValue(null);
        dramaM3u8Live.setValue(null);
        favoriteVideosLive.setValue(Resource.success(new ArrayList<>()));

        onResetVideo();
    }

    /**
     * 子类钩子：在 resetVideos 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetVideo() {
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取视频列表（日本 / 国产等）。
     * 子类负责：推进 listVersion、postValue(loading)、请求、解析、
     * 推进 videoMaxPage、向 videosLive 投递 success/error。
     *
     * @param url 视频列表接口地址
     */
    public abstract void fetchVideos(String url);

    /**
     * 抓取视频播放详情。
     * 子类负责：推进 detailVersion、postValue(null) 清旧值、请求、解析、
     * 向 videoDetailLive 投递 VideoProfile（失败只发 videoError）。
     *
     * @param url 视频详情接口地址
     */
    public abstract void fetchVideoDetail(String url);

    /**
     * 抓取每集 m3u8 播放地址。
     * 子类负责：推进 m3u8Version、postValue(null) 清旧值、请求、解析、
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
