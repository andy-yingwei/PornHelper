package com.example.mypornhelper;

import android.content.Intent;
import android.os.Bundle;
import android.os.Parcel;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pornhelper.portrait.PortraitLite;
import com.example.pornhelper.portrait.PortraitLiteAdapter;
import com.example.pornhelper.portrait.PortraitLiteConfig;
import com.example.pornhelper.comic.ComicLite;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Test3Activity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test3);

        RecyclerView rv = findViewById(R.id.rv);

        PortraitLiteConfig config = new PortraitLiteConfig.Builder()
                .copyFrom(PortraitLiteConfig.defaultConfig(this))
                .coverHeight(300)
                .build();

        PortraitLiteAdapter adapter = new PortraitLiteAdapter(fakeData(), config);
        adapter.setOnItemClickListener((item, position) -> {
            Intent intent = new Intent(this, PortraitImageActivity.class);
            intent.putExtra(PortraitImageActivity.EXTRA_TITLE, item.getTitle());
            intent.putExtra(PortraitImageActivity.EXTRA_URLS, fakeImages());
            startActivity(intent);
        });

        rv.setLayoutManager(new GridLayoutManager(this, 2));
        rv.setAdapter(adapter);
    }

    private List<PortraitLite> fakeData() {
        List<PortraitLite> list = new ArrayList<>();

        list.add(new PortraitLite("1", "夏日海边写真", "https://picsum.photos/id/1015/400/600",
                "东京企划", "2026-08-12", "120", "9.2", "3.5万", false, "url1"));
        list.add(new PortraitLite("2", "和风室内私房", "https://picsum.photos/id/1025/400/600",
                "大和文化", "2026-07-03", "86", "", "", false, "url2"));
        list.add(new PortraitLite("3", "无封面的写真", "",
                "", "", "45", "8.7", "1.2万", false, "url3"));
        list.add(new PortraitLite("4", "只有标题", "", "", "", "", "", "", false, "url4"));
        list.add(new PortraitLite("5", "夏日海边写真", "https://picsum.photos/id/1043/400/600",
                "东京企划", "2026-09-20", "98", "8.9", "2.1万", false, "url5"));

        return list;
    }

    private ArrayList<String> fakeImages() {
        return new ArrayList<>(Arrays.asList(
                "https://picsum.photos/id/1015/600/800",
                "https://picsum.photos/id/1025/600/800",
                "https://picsum.photos/id/1035/600/800",
                "https://picsum.photos/id/1043/600/800",
                "https://picsum.photos/id/1062/600/800",
                "https://picsum.photos/id/1074/600/800"
        ));
    }
}
