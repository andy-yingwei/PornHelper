package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.shortVideo.ShortVideo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 精选短视频数据仓库抽象基类
 * 本类负责：
 *   1. 持有短视频数据流的作废锁（shortVideoVersion）与标志（shortVideoLoading / shortVideoHasMore）；
 *   2. 持有短视频数据流的累计 cache 与 LiveData（裸列表、独立错误流）；
 *   3. 提供 resetShortVideo()：重置以上全部资源；
 *   4. 提供子类抓取短视频时共用的 TAG 与进程级固定线程池 IO。

 * 本类只声明 fetchShortVideos 这一个抽象入口；
 * failShort / buildShortVideo / buildFallbackShortVideo / newShortVideo 等具体抓取逻辑
 * 全部由子类实现。子类可直接使用本类的 IO 提交任务、使用 TAG 打日志。
 */
public abstract class RepositoryShortVideoBase {

    protected static final String TAG = "RepoShortVideo";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 短视频数据流作废锁 =====
    /** 每次 fetchShortVideos 推进，作废旧页结果 */
    protected final AtomicInteger shortVideoVersion = new AtomicInteger(0);

    // ===== 短视频数据流标志 =====
    /** 一次只允许一页在途：防重复翻页，也保证 append 顺序 */
    protected volatile boolean shortVideoLoading = false;
    /** 列表接口 hasMore；IO 线程写 / 主线程读 */
    protected volatile boolean shortVideoHasMore = true;

    // ===== 短视频数据流状态 =====
    /** 累计全量，只由「本页最后一个详情任务」写，resetShortVideo() 在主线程清；访问需 synchronized */
    protected final List<ShortVideo> shortVideoCache = new ArrayList<>();
    /** 裸 List：FeedView 不需要 loading/error 三态 */
    protected final MutableLiveData<List<ShortVideo>> shortVideosLive =
            new MutableLiveData<>(new ArrayList<>());
    /** 短视频独立错误流（与视频仓库其他错误流解耦） */
    protected final MutableLiveData<String> shortVideoError = new MutableLiveData<>();

    public MutableLiveData<List<ShortVideo>> getShortVideos() { return shortVideosLive; }
    public MutableLiveData<String> getShortVideoError() { return shortVideoError; }
    public boolean hasMoreShortVideos() { return shortVideoHasMore; }

    /**
     * 重置短视频数据流与作废锁。必须从主线程调用。
     * 子类若持有额外状态，覆写 {@link #onResetShortVideo()} 做补充清理。
     */
    public final void resetShortVideo() {
        shortVideoVersion.incrementAndGet();
        shortVideoLoading = false;
        shortVideoHasMore = true;
        synchronized (shortVideoCache) { shortVideoCache.clear(); }
        shortVideosLive.setValue(new ArrayList<>());

        onResetShortVideo();
    }

    /** 子类钩子：在 resetShortVideo 末尾、主线程回调。默认空实现。 */
    protected void onResetShortVideo() {
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /** 抓取短视频列表。子类负责版本号推进、请求、解析与结果投递。 */
    public abstract void fetchShortVideos(String url);
}