package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.tag.Tag;
import com.example.pornhelper.video.VideoLite;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 标签数据仓库抽象基类：统一持有标签列表 / 标签详情视频两条数据流的 LiveData、
 * 提示文案、作废版本号与 IO 线程池，并以抽象方法强制子类实现两个抓取入口。

 * 版本号语义：
 * tagListVersion    每次标签列表请求推进，作废旧列表结果
 * tagVideosVersion  每次标签详情请求推进，作废上一笔视频结果

 * 版本号通用检查模板：
 *   int v = xxxVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != xxxVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != xxxVersion.get()) return;  // 后台：写结果前再对号
 *       xxxLive.postValue(result);          // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryTagBase {

    protected static final String TAG = "RepoTag";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger tagListVersion = new AtomicInteger(0);
    protected final AtomicInteger tagVideosVersion = new AtomicInteger(0);

    /**
     * list最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedListMaxPage = false;

    /**
     * Video最大页数抓取的标志位，默认false,所以当抓取过最大页后，必须设为true。
     */
    protected volatile boolean isLoadedVideosMaxPage = false;

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「共 N 个标签」「暂时没有标签」），与 RepositoryCategoryBase.categoryInfo 对称 */
    protected final MutableLiveData<String> tagInfo = new MutableLiveData<>("");
    /** 标签列表最大页数 */
    protected final MutableLiveData<Integer> tagMaxPage = new MutableLiveData<>(1);
    /** 标签列表 / 详情错误事件（两条流共用） */
    protected final MutableLiveData<String> tagError = new MutableLiveData<>();
    /** 标签列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<Tag>>> tagListLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /**
     * 标签详情里的视频列表：裸数据流（无 loading 态），与标签列表拆开单独发送。
     * 首次进入若需要 loading，子类可在请求前自行 postValue(null) 或配合独立 loading 字段。
     */
    protected final MutableLiveData<Resource<List<VideoLite>>> tagVideosLive = new MutableLiveData<>(Resource.success(new ArrayList<>()));

    public MutableLiveData<String> getTagInfo() { return tagInfo; }
    public MutableLiveData<Integer> getTagMaxPage() { return tagMaxPage; }
    public MutableLiveData<String> getTagError() { return tagError; }
    public MutableLiveData<Resource<List<Tag>>> getTagListLive() { return tagListLive; }
    public MutableLiveData<Resource<List<VideoLite>>> getTagVideosLive() { return tagVideosLive; }

    /**
     * 重置本仓库有关list数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetTagList()} 做补充清理，不要覆写本方法。
     */
    public final void resetTagList() {
        tagListVersion.incrementAndGet();
        isLoadedListMaxPage = false;

        tagInfo.setValue("");
        tagMaxPage.setValue(1);
        tagListLive.setValue(Resource.success(new ArrayList<>()));

        onResetTagList();
    }

    /**
     * 子类钩子：在 resetTagList 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetTagList() {}

    /**
     * 重置本仓库detail数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetTagVideos()} 做补充清理，不要覆写本方法。
     */
    public final void resetTagDetail() {
        tagVideosVersion.incrementAndGet();
        isLoadedVideosMaxPage = false;

        tagInfo.setValue("");
        tagMaxPage.setValue(1);
        tagVideosLive.setValue(Resource.success(new ArrayList<>()));

        onResetTagVideos();
    }

    /**
     * 子类钩子：在 resetTagVideos 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetTagVideos() {}

    /**
     * 让 isLoadedListMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateTagListMaxPage() {
        isLoadedListMaxPage = false;
    }

    /**
     * 让 isLoadedVideosMaxPage 加载标记失效：下次会重新拉取。
     * 用于「下拉刷新」等需要强制重拉资料的场景。
     */
    public void invalidateTagVideosMaxPage() {
        isLoadedVideosMaxPage = false;
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取标签列表。
     * 子类负责：推进 tagListVersion、postValue(loading)、请求、解析、
     * 推进 tagMaxPage、更新 tagInfo、向 tagListLive 投递 success/error。
     *
     * @param url 标签列表接口地址
     */
    public abstract void fetchTags(String url);

    /**
     * 抓取标签详情下的视频列表。
     * 子类负责：推进 tagVideosVersion、请求、解析、向 tagVideosLive 投递结果。
     * 翻页应保持上一页 success 态（不闪 loading），首屏可视需要自行处理 loading。
     *
     * @param url       标签详情接口地址
     */
    public abstract void fetchTagDetail(String url);
}
