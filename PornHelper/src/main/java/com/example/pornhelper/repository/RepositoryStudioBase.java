package com.example.pornhelper.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.pornhelper.studio.Studio;
import com.example.pornhelper.video.VideoLite;
import com.example.staterecyclerview.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 片商数据仓库抽象基类：统一持有片商列表 / 片商详情视频两条数据流的 LiveData、
 * 提示文案、作废版本号与 IO 线程池，并以抽象方法强制子类实现两个抓取入口。

 * 版本号语义：
 * studioListVersion    每次片商列表请求推进，作废旧列表结果
 * studioDetailVersion  每次片商详情请求推进，作废上一笔视频结果

 * 版本号通用检查模板：
 *   int v = xxxVersion.incrementAndGet();   // 主线程领号
 *   IO.execute(() -> {
 *       if (v != xxxVersion.get()) return;  // 后台：干活前对号
 *       ... 耗时操作 ...
 *       if (v != xxxVersion.get()) return;  // 后台：写结果前再对号
 *       xxxLive.postValue(result);          // 号还相等 → 是最新请求，落地
 *   });
 */
public abstract class RepositoryStudioBase {

    protected static final String TAG = "RepoStudio";

    /** 进程级固定池（static）：任务作废靠版本号，不靠 shutdown */
    protected static final ExecutorService IO = Executors.newFixedThreadPool(4);

    // ===== 各数据流作废锁（AtomicInteger：原子自增 + 原子读） =====
    protected final AtomicInteger studioListVersion = new AtomicInteger(0);
    protected final AtomicInteger studioDetailVersion = new AtomicInteger(0);

    // ===== 各数据流状态 =====
    /** 页面提示文案（如「共 N 个片商」「暂时没有片商」），与 RepositoryCategoryBase.categoryInfo 对称 */
    protected final MutableLiveData<String> studioInfo = new MutableLiveData<>("");
    /** 片商列表最大页数 */
    protected final MutableLiveData<Integer> studioMaxPage = new MutableLiveData<>(1);
    /** 片商列表 / 详情错误事件（两条流共用） */
    protected final MutableLiveData<String> studioError = new MutableLiveData<>();
    /** 片商列表：带 loading / error 态 */
    protected final MutableLiveData<Resource<List<Studio>>> studiosLive =
            new MutableLiveData<>(Resource.success(new ArrayList<>()));
    /**
     * 片商详情里的视频列表：裸数据流（无 loading 态），与片商列表拆开单独发送。
     * 首次进入若需要 loading，子类可在请求前自行 postValue(null) 或配合独立 loading 字段。
     */
    protected final MutableLiveData<List<VideoLite>> studioVideos =
            new MutableLiveData<>(new ArrayList<>());

    public MutableLiveData<String> getStudioInfo() { return studioInfo; }
    public MutableLiveData<Integer> getStudioMaxPage() { return studioMaxPage; }
    public MutableLiveData<String> getStudioError() { return studioError; }
    public MutableLiveData<Resource<List<Studio>>> getStudios() { return studiosLive; }
    public MutableLiveData<List<VideoLite>> getStudioVideos() { return studioVideos; }

    /**
     * 重置本仓库所有数据流与作废锁。必须从主线程调用（页面 onDestroyView / onDestroy 满足）。
     * 子类若持有额外状态，覆写 {@link #onResetStudio()} 做补充清理，不要覆写本方法。
     */
    public final void resetStudio() {
        studioListVersion.incrementAndGet();
        studioDetailVersion.incrementAndGet();

        studioInfo.setValue("");
        studioMaxPage.setValue(1);
        studiosLive.setValue(Resource.success(new ArrayList<>()));
        studioVideos.setValue(new ArrayList<>());

        onResetStudio();
    }

    /**
     * 子类钩子：在 resetStudio 末尾、主线程回调，用于重置子类额外持有的 LiveData/状态。
     * 默认空实现。
     */
    protected void onResetStudio() {
    }

    /* ================= 抓取入口（子类实现具体网络/解析逻辑） ================= */

    /**
     * 抓取片商列表。
     * 子类负责：推进 studioListVersion、postValue(loading)、请求、解析、
     * 推进 studioMaxPage、更新 studioInfo、向 studiosLive 投递 success/error。
     *
     * @param url 片商列表接口地址
     */
    public abstract void fetchStudios(String url);

    /**
     * 抓取片商详情下的视频列表。
     * 子类负责：推进 studioDetailVersion、请求、解析、向 studioVideos 投递结果。
     * 翻页应保持上一页 success 态（不闪 loading），首屏可视需要自行处理 loading。
     *
     * @param url  片商详情接口地址
     */
    public abstract void fetchStudioDetail(String url);
}
