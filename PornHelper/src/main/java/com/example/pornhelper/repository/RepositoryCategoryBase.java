package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.category.Category;
import com.example.pornhelper.video.VideoLite;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 分类数据仓库抽象基类：统一持有分类列表 / 分类详情视频两条数据流的 LiveData、
 * 提示文案、作废版本号与 IO 线程池，并以抽象方法强制子类实现两个抓取入口。

 * 版本号语义：
 * categoryListVersion    每次分类列表请求推进，作废旧列表结果
 * categoryDetailVersion  每次分类详情请求推进，作废上一笔视频结果

 * 版本号通用检查模板：
 *   int v = xxxVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != xxxVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != xxxVersion.get()) return;  // 后台：写结果前再对号
 *       xxxLive.postValue(result);          // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryCategoryBase {

    protected static final String TAG = "RepoCategory";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger categoryListVersion = new AtomicInteger(0);
    protected final AtomicInteger categoryVideosVersion = new AtomicInteger(0);

    /**
     * list最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedListMaxPage = false;

    /**
     * Video最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedVideosMaxPage = false;

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「共 N 个分类」「暂时没有分类」），与 RepositoryActorBase.actorInfo 对称 */
    protected final MutableLiveData<String> categoryInfo = new MutableLiveData<>("");
    /** 分类列表最大页数 */
    protected final MutableLiveData<Integer> categoryMaxPage = new MutableLiveData<>(1);
    /** 分类列表 / 详情错误事件（两条流共用） */
    protected final MutableLiveData<String> categoryError = new MutableLiveData<>();
    /** 分类列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<Category>>> categoryListLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /**
     * 分类详情里的视频列表：带 loading / error 态。
     * 与 categoryListLive 拆开单独发送；首屏 loading 由子类在请求前 postValue(Resource.loading())。
     */
    protected final MutableLiveData<Resource<List<VideoLite>>> categoryVideosLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));

    public MutableLiveData<String> getCategoryInfo() { return categoryInfo; }
    public MutableLiveData<Integer> getCategoryMaxPage() { return categoryMaxPage; }
    public MutableLiveData<String> getCategoryError() { return categoryError; }
    public MutableLiveData<Resource<List<Category>>> getCategoryListLive() { return categoryListLive; }
    public MutableLiveData<Resource<List<VideoLite>>> getCategoryVideosLive() { return categoryVideosLive; }

    /**
     * 重置本仓库有关list数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetCategoryList()} 做补充清理，不要覆写本方法。
     */
    public final void resetCategoryList() {
        categoryListVersion.incrementAndGet();
        isLoadedListMaxPage = false;

        categoryInfo.setValue("");
        categoryMaxPage.setValue(1);
        categoryListLive.setValue(Resource.success(new ArrayList<>()));

        onResetCategoryList();
    }

    /**
     * 子类钩子：在 resetCategoryList 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetCategoryList() {}


    /**
     * 重置本仓库detail数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetCategoryVideos()} 做补充清理，不要覆写本方法。
     */
    public final void resetCategoryDetail() {
        categoryVideosVersion.incrementAndGet();
        isLoadedVideosMaxPage = false;

        categoryInfo.setValue("");
        categoryMaxPage.setValue(1);
        categoryVideosLive.setValue(Resource.success(new ArrayList<>()));

        onResetCategoryVideos();
    }

    /**
     * 子类钩子：在 resetCategoryVideos 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetCategoryVideos() {}



    /**
     * 让 isLoadedListMaxPages 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateCategoryListMaxPage() {
        isLoadedListMaxPage = false;
    }


    /**
     * 让 isLoadedVideosMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateCategoryVideosMaxPage() {
        isLoadedVideosMaxPage = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取分类列表。
     * 子类负责：推进 categoryListVersion、postValue(loading)、请求、解析、
     * 推进 categoryMaxPage、更新 categoryInfo、向 categoryListLive 投递 success/error。
     *
     * @param url 分类列表接口地址
     */
    public abstract void fetchCategories(String url);

    /**
     * 抓取分类详情下的视频列表。
     * 子类负责：推进 categoryVideosVersion、postValue(loading)、请求、解析、
     * 向 categoryVideosLive 投递 success/error。
     * 翻页应保持上一页 success 态（不闪 loading），首屏可视需要自行处理 loading。
     *
     * @param url  分类详情接口地址
     */
    public abstract void fetchCategoryDetail(String url);
}
