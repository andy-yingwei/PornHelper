package com.example.mypornhelper;

import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.util.UnstableApi;

import com.example.pornhelper.dao.FavoriteShortVideoDAO;
import com.example.pornhelper.helper.DebugLog;
import com.example.pornhelper.shortVideo.ShortVideo;
import com.example.pornhelper.shortVideo.ShortVideoFeedView;
import com.example.pornhelper.shortVideo.ShortViewConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * 横屏全屏切换测试页。
 *
 * 全屏逻辑已全部内置到 ShortVideoFeedView，本页只剩：
 *   配置注入（含两个图标 res）+ 业务回调 + 喂数据 + 返回键转发。
 */
@UnstableApi
public class Test4Activity extends AppCompatActivity {

    private static final String TAG = "Test";

    private ShortVideoFeedView feed;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test4);

        DebugLog.enableLog();
        FavoriteShortVideoDAO.enableLog(TAG);

        feed = findViewById(R.id.feed);
        feed.setLifecycleOwner(this);
        feed.enableLog(TAG);
        feed.setPreloadWindow(4);

        feed.setConfig(new ShortViewConfig.Builder()
                // ---- 上一轮：右栏只留收藏 ----
                .setShowRightActions(true)
                .setShowAvatar(false)
                .setShowLike(false)
                .setShowComment(false)
                .setShowFavorite(true)
                .setShowShare(false)
                .setIconSizeDp(32)
                .setFavoriteIconRes(R.drawable.ic_star1)
                .setFavoritedIconRes(R.drawable.ic_star2)
                // ---- 本轮：横屏全屏，纯图标、无文字 ----
                // ★ 这两个名字是你给的；若 res/drawable 里还没有，
                //   要么加同名资源，要么换成你工程里已有的图标名。
                //   传 0（或不注入）→ 全屏能力静默关闭，不会崩、不会冒出文字按钮。
                .setFullscreenEnterIconRes(R.drawable.ic_rotate)
                .setFullscreenExitIconRes(R.drawable.ic_portrait_rotate)
                .setFullscreenAutoHideMs(2000)
                .setFullscreenSwipeToExit(true)
                .setFullscreenHideStatusBar(true)
                // ---- 基础外观 ----
                .setShowProgressBar(true)
                .setShowCover(true)
                .setCoverArtworkMode(ShortViewConfig.COVER_ARTWORK_FILL)
                .build());

        feed.getAdapter().setOnFavoriteActionListener((item, willFav) ->
                Toast.makeText(Test4Activity.this,
                        willFav ? "收藏成功" : "取消收藏", Toast.LENGTH_SHORT).show());

        feed.getAdapter().setOnItemClickListener((item, position) ->
                Toast.makeText(Test4Activity.this,
                        "点击第 " + position + " 条：" + item.getTitle(), Toast.LENGTH_SHORT).show());

        feed.getAdapter().setOnTagClickListener((item, position, tag) ->
                Toast.makeText(Test4Activity.this,
                        "第 " + position + " 条的标签：" + tag, Toast.LENGTH_SHORT).show());

        feed.setOnErrorListener((position, message) ->
                Toast.makeText(Test4Activity.this,
                        "播放出错 pos=" + position + " → " + message, Toast.LENGTH_LONG).show());

        // ⚠️ setOnVideoPlayCallback / setOnProgressScrubListener 由 FeedView 内部占用，不要覆盖

        feed.submitList(buildTestVideos());
    }

    /** 返回键兜底：横屏时先退回竖屏 Feed，不直接 finish */
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (feed.handleBackPressed()) return;
        super.onBackPressed();
    }

    /** 视频与封面沿用原来的两条测试数据，一字未改 */
    private List<ShortVideo> buildTestVideos() {
        List<ShortVideo> list = new ArrayList<>();

        list.add(new ShortVideo(
                "test_001",
                "https://www.w3schools.com/html/mov_bbb.mp4",
                "https://gips3.baidu.com/it/u=3886271102,3123389489&fm=3028&app=3028&f=JPEG&fmt=auto?w=1280&h=960",
                "测试视频 1",
                java.util.Arrays.asList("测试", "mp4")
        ));

        list.add(new ShortVideo(
                "test_002",
                "https://vjs.zencdn.net/v/oceans.mp4",
                "https://gips1.baidu.com/it/u=3874647369,3220417986&fm=3028&app=3028&f=JPEG&fmt=auto?w=720&h=1280",
                "测试视频 2",
                java.util.Arrays.asList("测试", "oceans")
        ));

        return list;
    }
}
