package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.actor.ActorLite;
import com.example.pornhelper.actor.ActorProfile;
import com.example.pornhelper.table.FavoriteActor;
import com.example.pornhelper.video.VideoLite;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 明星数据仓库抽象基类：统一持有各数据流的 LiveData、作废版本号与 IO 线程池，
 * 并以抽象方法强制子类实现三个抓取入口。

 * 版本号用 AtomicInteger：++ 是「读-改-写」，volatile int 上非原子；
 * AtomicInteger.incrementAndGet() 原子自增且返回新值（等价于 ++x），get() 原子读。

 * 版本号语义：
 * actorListVersion     每次列表请求推进，作废旧列表结果
 * actorDetailVersion   每次详情请求都推进，作废上一笔视频结果
 * actorProfileVersion  只有「需要加载 profile」的请求推进，翻页不打断资料流收尾
 * favoriteActorVersion 每次收藏查询推进
 */
public abstract class RepositoryActorBase {

    protected static final String TAG = "RepoActor";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁 =====
    protected final AtomicInteger actorListVersion = new AtomicInteger(0);
    protected final AtomicInteger actorDetailVersion = new AtomicInteger(0);
    protected final AtomicInteger actorProfileVersion = new AtomicInteger(0);
    protected final AtomicInteger favoriteActorVersion = new AtomicInteger(0);

    /**
     * profile 是否已成功加载。
     * profile 是页面级资源，一个明星只需成功拉取一次：
     * 从第 2 页返回第 1 页时不应重复拉取。失败不置 true，允许下次重试。
     * volatile：入口在主线程读、成功投递在 IO 线程写、resetActor 在主线程写。
     */
    protected volatile boolean actorProfileLoaded = false;

    // ===== 各数据流状态 =====
    protected final MutableLiveData<String> actorInfo = new MutableLiveData<>("");
    protected final MutableLiveData<Integer> actorMaxPage = new MutableLiveData<>(1);
    protected final MutableLiveData<String> actorError = new MutableLiveData<>();
    protected final MutableLiveData<Resource<List<ActorLite>>> actorsLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));
    protected final MutableLiveData<Resource<ActorProfile>> actorDetailLive =
            new MutableLiveData<>(Resource.success(new ActorProfile()));
    /** 明星详情接口里的视频列表：与 ActorProfile 拆开，单独发送（裸数据流，无 loading 态） */
    protected final MutableLiveData<List<VideoLite>> actorVideos =
            new MutableLiveData<>(new ArrayList<>());
    protected final MutableLiveData<Resource<List<FavoriteActor>>> favoriteActorsLive =
            new MutableLiveData<>();

    public MutableLiveData<String> getActorInfo() { return actorInfo; }
    public MutableLiveData<Integer> getActorMaxPage() { return actorMaxPage; }
    public MutableLiveData<String> getActorError() { return actorError; }
    public MutableLiveData<Resource<List<ActorLite>>> getActors() { return actorsLive; }
    public MutableLiveData<Resource<ActorProfile>> getActorDetail() { return actorDetailLive; }
    public MutableLiveData<List<VideoLite>> getActorVideos() { return actorVideos; }
    public MutableLiveData<Resource<List<FavoriteActor>>> getFavoriteActors() { return favoriteActorsLive; }

    /**
     * 重置本仓库所有数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetActor()} 做补充清理，不要覆写本方法。
     */
    public final void resetActor() {
        actorListVersion.incrementAndGet();
        actorDetailVersion.incrementAndGet();
        actorProfileVersion.incrementAndGet();
        favoriteActorVersion.incrementAndGet();
        actorProfileLoaded = false;             // 离开页面/换明星：下次进入重新加载 profile

        actorInfo.setValue("");
        actorMaxPage.setValue(1);
        actorsLive.setValue(Resource.success(new ArrayList<>()));
        actorDetailLive.setValue(Resource.success(new ActorProfile()));
        actorVideos.setValue(new ArrayList<>());
        favoriteActorsLive.setValue(Resource.success(new ArrayList<>()));

        onResetActor();
    }

    /**
     * 子类钩子：在 resetActor 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetActor() {
    }

    /**
     * 让 profile 加载标记失效：下次 page==1 时会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateActorProfile() {
        actorProfileLoaded = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /** 抓取演员列表。子类负责版本号推进、loading、请求、解析与结果投递。 */
    public abstract void fetchActors(String url);

    /**
     * 抓取演员详情与视频列表。
     *
     * @param url  详情接口地址
     * @param pageIndex 页码。仅 pageIndex == 1 且 profile 尚未成功加载过时，
     *             才抓取并发送 actorDetailLive；其余情况只发 actorVideos，
     *             不碰 actorDetailLive。从第 2 页返回第 1 页也不会重复拉取 profile。
     */
    public abstract void fetchActorDetail(String url, int pageIndex);

    /** 抓取收藏演员（本地数据库）。 */
    public abstract void fetchFavoriteActors();
}
