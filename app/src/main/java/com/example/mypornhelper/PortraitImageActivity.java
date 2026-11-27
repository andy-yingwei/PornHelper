package com.example.mypornhelper;

import android.os.Bundle;
import android.text.TextUtils;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mypornhelper.R;
import com.example.pornhelper.portrait.PortraitImageAdapter;
import com.example.pornhelper.portrait.PortraitImageConfig;

import java.util.ArrayList;
import java.util.List;

public class PortraitImageActivity extends AppCompatActivity {

    public static final String EXTRA_TITLE = "portrait_title";
    public static final String EXTRA_URLS  = "portrait_urls";

    private PortraitImageAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_portrait_image);

        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (!TextUtils.isEmpty(title)) setTitle(title);

        List<String> urls = getIntent().getStringArrayListExtra(EXTRA_URLS);
        if (urls == null) urls = new ArrayList<>();

        RecyclerView rv = findViewById(R.id.rv);
        PortraitImageConfig config = PortraitImageConfig.defaultConfig(this);

        adapter = new PortraitImageAdapter(urls, config);
        adapter.setOnItemClickListener((url, position) -> {
            // TODO: 点击图片 → 大图预览
        });

        rv.setLayoutManager(new GridLayoutManager(this, 1));
        rv.setAdapter(adapter);
    }

    /** 三路切换透传给 Adapter */
    public void setAesKeyIv(String key, String iv) {
        adapter.setAesKeyIv(key, iv);
        adapter.updateData(new ArrayList<>(adapter.getCurrentList()));
    }

    public void setCookiesHeaders(java.util.Map<String, String> cookies,
                                  java.util.Map<String, String> headers) {
        adapter.setCookiesHeaders(cookies, headers);
        adapter.updateData(new ArrayList<>(adapter.getCurrentList()));
    }

    public void clearAuthParams() {
        adapter.clearAuthParams();
        adapter.updateData(new ArrayList<>(adapter.getCurrentList()));
    }
}