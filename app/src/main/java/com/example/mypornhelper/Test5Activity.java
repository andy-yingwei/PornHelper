package com.example.mypornhelper;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pornhelper.comic.ComicLite;
import com.example.pornhelper.comic.ComicLiteAdapter;
import com.example.pornhelper.comic.ComicLiteConfig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Test5Activity extends AppCompatActivity {

    private ComicLiteAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test5);

        RecyclerView rv = findViewById(R.id.rv);

        ComicLiteConfig config = ComicLiteConfig.defaultConfig(this);

        adapter = new ComicLiteAdapter(fakeData(), config);
        adapter.enableLog("ComicLite");

        adapter.setOnItemClickListener((item, position) -> {
            Toast.makeText(this,
                    item.getTitle() + "  [" + item.getLatestChapter() + "]  位置=" + position,
                    Toast.LENGTH_SHORT).show();
        });

        rv.setLayoutManager(new GridLayoutManager(this, 2));
        rv.setAdapter(adapter);
    }

    private List<ComicLite> fakeData() {
        List<ComicLite> list = new ArrayList<>();

        // 1. 全字段：连载中
        list.add(new ComicLite("c001", "一人之下", "https://picsum.photos/id/1015/400/560",
                "米二", "连载中", "128", "第128话",
                new ArrayList<>(Arrays.asList("热血", "奇幻", "动作")),
                "2026-11-20", "9.2", "1.2亿", false, "url1"));

        // 2. 已完结、无评分无人气（信息条只剩 2 条）
        list.add(new ComicLite("c002", "镖人", "https://picsum.photos/id/1025/400/560",
                "许先哲", "已完结", "72", "第72话",
                new ArrayList<>(Arrays.asList("武侠", "历史")),
                "2025-08-11", "", "", false, "url2"));

        // 3. 无封面（验证 coverView GONE 分支）
        list.add(new ComicLite("c003", "无封面的漫画", "",
                "某某", "连载中", "45", "第45话",
                new ArrayList<>(Arrays.asList("恋爱")),
                "2026-10-02", "8.7", "3200万", false, "url3"));

        // 4. tags 传 null（验证 setter 兜底，getTags() 不返回 null）
        list.add(new ComicLite("c004", "标签为 null", "https://picsum.photos/id/1035/400/560",
                "某某", "暂停", "30", "第30话",
                null,
                "2026-01-15", "7.5", "800万", false, "url4"));

        // 5. 只有标题（空信息条，不崩）
        list.add(new ComicLite("c005", "只有标题", "", "", "", "", "",
                new ArrayList<>(), "", "", "", false, "url5"));

        // 6. 与 c001 同名不同 id（验证 comicId+url 双键判同）
        list.add(new ComicLite("c006", "一人之下", "https://picsum.photos/id/1043/400/560",
                "米二", "连载中", "12", "第12话",
                new ArrayList<>(Arrays.asList("热血", "悬疑")),
                "2026-11-25", "8.9", "5600万", false, "url6"));

        // 7. url 为 null（验证 areItemsTheSame 退化成只比 comicId）
        list.add(new ComicLite("c007", "无 URL 的漫画", "https://picsum.photos/id/1062/400/560",
                "某某", "连载中", "8", "第8话",
                new ArrayList<>(Arrays.asList("日常", "搞笑", "治愈", "校园")),
                "2026-11-01", "9.0", "210万", false, null));

        return list;
    }

    public void onToggleCoverClick(View view) {
        adapter.setWithCover(!adapter.isWithCover());
    }

    public void onInsertClick(View view) {
        ComicLite c = new ComicLite("c_new_" + System.currentTimeMillis(), "新插入的漫画",
                "https://picsum.photos/id/1080/400/560", "动态插入", "连载中", "1", "第1话",
                new ArrayList<>(Arrays.asList("新作")), "2026-11-27", "6.0", "0", false, "url_new");

        List<ComicLite> newList = new ArrayList<>(adapter.getCurrentList());
        newList.add(0, c);
        adapter.updateData(newList);
    }

    public void onClearClick(View view) {
        adapter.updateData(new ArrayList<>());
    }

    public void onModeNormalClick(View view) {
        adapter.clearAuthParams();
        adapter.updateData(new ArrayList<>(adapter.getCurrentList()));
        Toast.makeText(this, "普通模式", Toast.LENGTH_SHORT).show();
    }

    public void onModeAesClick(View view) {
        adapter.setAesKeyIv("test_key_16byte", "test_iv_16byte_");
        adapter.updateData(new ArrayList<>(adapter.getCurrentList()));
        Toast.makeText(this, "AES 模式", Toast.LENGTH_SHORT).show();
    }
}
