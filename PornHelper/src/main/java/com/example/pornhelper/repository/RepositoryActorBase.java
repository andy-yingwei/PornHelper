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
    protected final AtomicInteger actorProfileVersion = new AtomicInteger(0);
    protected final AtomicInteger actorVideosVersion = new AtomicInteger(0);
    protected final AtomicInteger actorFavoriteVersion = new AtomicInteger(0);

    /**
     * profile 是否已成功加载。
     * profile 是页面级资源，一个明星只需成功拉取一次：
     * 从第 2 页返回第 1 页时不应重复拉取。失败不置 true，允许下次重试。
     * volatile：入口在主线程读、成功投递在 IO 线程写、resetActorList 在主线程写。
     */
    protected volatile boolean isLoadedProfile = false;

    /**
     * list最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedListMaxPage = false;

    /**
     * Video最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedVideosMaxPage = false;


    // ===== 各数据流状态 =====
    protected final MutableLiveData<String> actorInfo = new MutableLiveData<>("");
    protected final MutableLiveData<Integer> actorMaxPage = new MutableLiveData<>(1);
    protected final MutableLiveData<String> actorError = new MutableLiveData<>();
    protected final MutableLiveData<Resource<List<ActorLite>>> actorListLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));
    protected final MutableLiveData<Resource<ActorProfile>> actorProfileLive = new MutableLiveData<>(Resource.success(new ActorProfile()));
    protected final MutableLiveData<List<VideoLite>> actorVideosLive = new MutableLiveData<>(new ArrayList<>());
    protected final MutableLiveData<Resource<List<FavoriteActor>>> actorFavoriteLive = new MutableLiveData<>();

    public MutableLiveData<String> getActorInfo() { return actorInfo; }
    public MutableLiveData<Integer> getActorMaxPage() { return actorMaxPage; }
    public MutableLiveData<String> getActorError() { return actorError; }
    public MutableLiveData<Resource<List<ActorLite>>> getActorListLive() { return actorListLive; }
    public MutableLiveData<Resource<ActorProfile>> getActorProfileLive() { return actorProfileLive; }
    public MutableLiveData<List<VideoLite>> getActorVideosLive() { return actorVideosLive; }
    public MutableLiveData<Resource<List<FavoriteActor>>> getActorFavoriteLive() { return actorFavoriteLive; }

    /**
     * 重置本仓库所有与list有关的数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetActorActorList()} 做补充清理，不要覆写本方法。
     */
    public final void resetActorList() {
        actorListVersion.incrementAndGet();
        isLoadedListMaxPage = false;

        actorInfo.setValue("");
        actorMaxPage.setValue(1);
        actorListLive.setValue(Resource.success(new ArrayList<>()));

        onResetActorActorList();
    }

    /**
     * 子类钩子：在 resetActorList 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetActorActorList() {}


    /**
     * 重置本仓库所有与Detail有关的数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetActorDetail()} 做补充清理，不要覆写本方法。
     */
    public final void resetActorDetail() {
        actorProfileVersion.incrementAndGet();
        actorVideosVersion.incrementAndGet();
        isLoadedProfile = false;
        isLoadedVideosMaxPage = false;

        actorInfo.setValue("");
        actorMaxPage.setValue(1);
        actorProfileLive.setValue(Resource.success(new ActorProfile()));
        actorVideosLive.setValue(new ArrayList<>());

        onResetActorDetail();
    }

    /**
     * 子类钩子：在 resetActorDetail 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetActorDetail() {}

    /**
     * 重置本仓库所有与favorite有关的数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetActorFavorite()} 做补充清理，不要覆写本方法。
     */
    public final void resetActorFavorite() {
        actorFavoriteVersion.incrementAndGet();

        actorInfo.setValue("");
        actorMaxPage.setValue(1);
        actorFavoriteLive.setValue(Resource.success(new ArrayList<>()));

        onResetActorFavorite();
    }

    /**
     * 子类钩子：在 resetActorFavorite 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetActorFavorite() {}

    /**
     * 让 profile 加载标记失效：下次 page==1 时会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateActorProfile() {
        isLoadedProfile = false;
    }

    /**
     * 让 isLoadedListMaxPage 加载标记失效：下次重新拉取最大页。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateActorListMaxPage() {
        isLoadedListMaxPage = false;
    }


    /**
     * 让 isLoadedVideosMaxPage 加载标记失效：下次重新拉取最大页。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateActorVideosMaxPage() {
        isLoadedVideosMaxPage = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /** 抓取演员列表。子类负责版本号推进、loading、请求、解析与结果投递。 */
    public abstract void fetchActors(String url);

    /**
     * 抓取演员详情与视频列表。
     */
    public abstract void fetchActorDetail(String url);

    /** 抓取收藏演员（本地数据库）。 */
    public abstract void fetchFavoriteActors();
}
