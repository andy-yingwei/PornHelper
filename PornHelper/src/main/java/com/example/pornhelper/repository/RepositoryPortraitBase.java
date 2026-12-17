package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.portrait.PortraitLite;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 写真数据仓库抽象基类：统一持有写真列表 / 写真图片两条数据流的 LiveData、
 * 提示文案、作废版本号与 IO 线程池，并以抽象方法强制子类实现两个抓取入口。

 * 版本号语义：
 * portraitListVersion    每次写真列表请求推进，作废旧列表结果
 * portraitImagesVersion  每次写真详情请求推进，作废上一笔图片结果

 * 版本号通用检查模板：
 *   int v = xxxVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != xxxVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != xxxVersion.get()) return;  // 后台：写结果前再对号
 *       xxxLive.postValue(result);          // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryPortraitBase {

    protected static final String TAG = "RepoPortrait";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger portraitListVersion = new AtomicInteger(0);
    protected final AtomicInteger portraitImagesVersion = new AtomicInteger(0);

    /**
     * 写真列表最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedListMaxPage = false;

    /**
     * 写真详情最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedImagesMaxPage = false;

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「共 N 套写真」「暂无写真」），与 Actor/Category/Comic 侧对称 */
    protected final MutableLiveData<String> portraitInfo = new MutableLiveData<>("");
    /** 写真列表最大页数 */
    protected final MutableLiveData<Integer> portraitMaxPage = new MutableLiveData<>(1);
    /** 写真列表 / 详情错误事件（两条流共用） */
    protected final MutableLiveData<String> portraitError = new MutableLiveData<>();
    /** 写真列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<PortraitLite>>> portraitListLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /**
     * 写真详情图片地址列表：裸数据流（无 loading 态）。
     * 首次进入若需要 loading，子类可在请求前自行 postValue(null) 或配合独立 loading 字段。
     */
    protected final MutableLiveData<Resource<List<String>>> portraitImagesLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));

    public MutableLiveData<String> getPortraitInfo() { return portraitInfo; }
    public MutableLiveData<Integer> getPortraitMaxPage() { return portraitMaxPage; }
    public MutableLiveData<String> getPortraitError() { return portraitError; }
    public MutableLiveData<Resource<List<PortraitLite>>> getPortraitListLive() { return portraitListLive; }
    public MutableLiveData<Resource<List<String>>> getPortraitImagesLive() { return portraitImagesLive; }

    /**
     * 重置本仓库有关list数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetPortraitList()} 做补充清理，不要覆写本方法。
     */
    public final void resetPortraitList() {
        portraitListVersion.incrementAndGet();
        isLoadedListMaxPage = false;

        portraitInfo.setValue("");
        portraitMaxPage.setValue(1);
        portraitListLive.setValue(Resource.success(new ArrayList<>()));

        onResetPortraitList();
    }

    /**
     * 子类钩子：在 resetPortraitList 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetPortraitList() {}

    /**
     * 重置本仓库detail数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetPortraitImages()} 做补充清理，不要覆写本方法。
     */
    public final void resetPortraitDetail() {
        portraitImagesVersion.incrementAndGet();
        isLoadedImagesMaxPage = false;

        portraitInfo.setValue("");
        portraitMaxPage.setValue(1);
        portraitImagesLive.setValue(Resource.success(new ArrayList<>()));

        onResetPortraitImages();
    }

    /**
     * 子类钩子：在 resetPortraitDetail 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetPortraitImages() {}

    /**
     * 让 isLoadedListMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidatePortraitListMaxPage() {
        isLoadedListMaxPage = false;
    }

    /**
     * 让 isLoadedImagesMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidatePortraitImagesMaxPage() {
        isLoadedImagesMaxPage = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取写真列表。
     * 子类负责：推进 portraitListVersion、postValue(loading)、请求、解析、
     * 推进 portraitMaxPage、更新 portraitInfo、向 portraitListLive 投递 success/error。
     *
     * @param url 写真列表接口地址
     */
    public abstract void fetchPortraits(String url);

    /**
     * 抓取写真详情下的图片地址列表。
     * 子类负责：推进 portraitImagesVersion、请求、解析、向 portraitImagesLive 投递结果。
     * 翻页/翻套应保持上一批图片可读（不闪 loading），首屏可视需要自行处理 loading。
     *
     * @param url       写真详情接口地址
     */
    public abstract void fetchPortraitDetail(String url);
}