package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.comic.ComicLite;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 漫画数据仓库抽象基类：统一持有漫画列表 / 漫画图片两条数据流的 LiveData、
 * 提示文案、作废版本号与 IO 线程池，并以抽象方法强制子类实现两个抓取入口。

 * 版本号语义：
 * comicListVersion    每次漫画列表请求推进，作废旧列表结果
 * comicImagesVersion  每次漫画详情请求推进，作废上一笔图片结果

 * 版本号通用检查模板：
 *   int v = xxxVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != xxxVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != xxxVersion.get()) return;  // 后台：写结果前再对号
 *       xxxLive.postValue(result);          // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryComicBase {

    protected static final String TAG = "RepoComic";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger comicListVersion = new AtomicInteger(0);
    protected final AtomicInteger comicImagesVersion = new AtomicInteger(0);

    /**
     * 漫画列表最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedListMaxPage = false;

    /**
     * 漫画详情最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedImagesMaxPage = false;

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「共 N 部漫画」「暂无漫画」），与 Actor/Category 侧对称 */
    protected final MutableLiveData<String> comicInfo = new MutableLiveData<>("");
    /** 漫画列表最大页数 */
    protected final MutableLiveData<Integer> comicMaxPage = new MutableLiveData<>(1);
    /** 漫画列表 / 详情错误事件（两条流共用） */
    protected final MutableLiveData<String> comicError = new MutableLiveData<>();
    /** 漫画列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<ComicLite>>> comicListLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /**
     * 漫画详情图片地址列表：裸数据流（无 loading 态）。
     * 首次进入若需要 loading，子类可在请求前自行 postValue(null) 或配合独立 loading 字段。
     */
    // 字段
    protected final MutableLiveData<Resource<List<String>>> comicImagesLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));


    public MutableLiveData<String> getComicInfo() { return comicInfo; }
    public MutableLiveData<Integer> getComicMaxPage() { return comicMaxPage; }
    public MutableLiveData<String> getComicError() { return comicError; }
    public MutableLiveData<Resource<List<ComicLite>>> getComicListLive() { return comicListLive; }
    public MutableLiveData<Resource<List<String>>> getComicImagesLive() { return comicImagesLive; }


    /**
     * 重置本仓库有关list数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetComicList()} 做补充清理，不要覆写本方法。
     */
    public final void resetComicList() {
        comicListVersion.incrementAndGet();
        isLoadedListMaxPage = false;

        comicInfo.setValue("");
        comicMaxPage.setValue(1);
        comicListLive.setValue(Resource.success(new ArrayList<>()));

        onResetComicList();
    }

    /**
     * 子类钩子：在 resetComicList 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetComicList() {}

    /**
     * 重置本仓库detail数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetComicImages()} 做补充清理，不要覆写本方法。
     */
    public final void resetComicDetail() {
        comicImagesVersion.incrementAndGet();
        isLoadedImagesMaxPage = false;

        comicInfo.setValue("");
        comicMaxPage.setValue(1);
        comicImagesLive.setValue(Resource.success(new ArrayList<>()));

        onResetComicImages();
    }

    /**
     * 子类钩子：在 resetComicDetail 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetComicImages() {}

    /**
     * 让 isLoadedListMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateComicListMaxPage() {
        isLoadedListMaxPage = false;
    }

    /**
     * 让 isLoadedImagesMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateComicImagesMaxPage() {
        isLoadedImagesMaxPage = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取漫画列表。
     * 子类负责：推进 comicListVersion、postValue(loading)、请求、解析、
     * 推进 comicMaxPage、更新 comicInfo、向 comicListLive 投递 success/error。
     *
     * @param url 漫画列表接口地址
     */
    public abstract void fetchComics(String url);

    /**
     * 抓取漫画详情下的图片地址列表。
     * 子类负责：推进 comicImagesVersion、请求、解析、向 comicImagesLive 投递结果。
     * 翻页/翻话应保持上一批图片可读（不闪 loading），首屏可视需要自行处理 loading。
     *
     * @param url       漫画详情接口地址
     */
    public abstract void fetchComicDetail(String url);
}
