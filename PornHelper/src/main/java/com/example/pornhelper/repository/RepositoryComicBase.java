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
 * comicDetailVersion  每次漫画详情请求推进，作废上一笔图片结果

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
    protected final AtomicInteger comicDetailVersion = new AtomicInteger(0);

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「共 N 部漫画」「暂无漫画」），与 Actor/Category 侧对称 */
    protected final MutableLiveData<String> comicInfo = new MutableLiveData<>("");
    /** 漫画列表最大页数 */
    protected final MutableLiveData<Integer> comicMaxPage = new MutableLiveData<>(1);
    /** 漫画列表 / 详情错误事件（两条流共用） */
    protected final MutableLiveData<String> comicError = new MutableLiveData<>();
    /** 漫画列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<ComicLite>>> comicsLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /**
     * 漫画详情图片地址列表：裸数据流（无 loading 态）。
     * 首次进入若需要 loading，子类可在请求前自行 postValue(null) 或配合独立 loading 字段。
     */
    protected final MutableLiveData<List<String>> comicImages =
            new MutableLiveData<>(new ArrayList<>());

    public MutableLiveData<String> getComicInfo() { return comicInfo; }
    public MutableLiveData<Integer> getComicMaxPage() { return comicMaxPage; }
    public MutableLiveData<String> getComicError() { return comicError; }
    public MutableLiveData<Resource<List<ComicLite>>> getComics() { return comicsLive; }
    public MutableLiveData<List<String>> getComicImages() { return comicImages; }

    /**
     * 重置本仓库所有数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetComic()} 做补充清理，不要覆写本方法。
     */
    public final void resetComic() {
        comicListVersion.incrementAndGet();
        comicDetailVersion.incrementAndGet();

        comicInfo.setValue("");
        comicMaxPage.setValue(1);
        comicsLive.setValue(Resource.success(new ArrayList<>()));
        comicImages.setValue(new ArrayList<>());

        onResetComic();
    }

    /**
     * 子类钩子：在 resetComic 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetComic() {
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取漫画列表。
     * 子类负责：推进 comicListVersion、postValue(loading)、请求、解析、
     * 推进 comicMaxPage、更新 comicInfo、向 comicsLive 投递 success/error。
     *
     * @param url 漫画列表接口地址
     */
    public abstract void fetchComics(String url);

    /**
     * 抓取漫画详情的图片地址列表。
     * 子类负责：推进 comicDetailVersion、请求、解析、向 comicImages 投递结果。
     * 翻页/翻话应保持上一批图片可读（不闪 loading），首屏可视需要自行处理 loading。
     *
     * @param url  漫画详情接口地址
     */
    public abstract void fetchComicDetail(String url);
}
