package com.example.pornhelper.tag;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pornhelper.R;
import com.example.pornhelper.helper.DebugLog;

import java.util.ArrayList;
import java.util.List;

/**
 * 标签横向列表 Adapter（纯文字版，无图标加载）
 * 数据：List<Tag>
 * UI 参数：TagConfig

 * 设计约定：
 * 1. XML 给底线，Config 给覆盖，Adapter 做合并
 * 2. Config 为 null 时，使用默认 TagConfig（Builder 全默认值）
 * 3. 标签文字由 Tag.chineseName 提供
 * 4. 描边画在 TextView 上（GradientDrawable.stroke），不碰 CardView

 * ======================
 * 日志规则：
 * ======================
 * 1. DebugLog 全局开关：DebugLog.enableLog()（由别处开启，本类不代开）
 * 2. TagAdapter 文件级（static）开关：TagAdapter.enableLog(tag)
 * 3. 两者都为 true 才打印：全局闸由 DebugLog.d/w/e 内部判定，
 *    本类只判文件级 enabled
 * 4. 所有日志都走 DebugLog 的方法（d / e / w ...）

 * ======================
 * 架构说明：
 * ======================
 * 继承 ListAdapter<Tag, TagAdapter.ViewHolder>
 * 内部使用 DiffUtil.ItemCallback 自动计算差异并局部刷新

 * ======================
 * 使用范例：
 * ======================
 * <pre>
 * // 1. 构建配置（所有颜色使用 @ColorInt，尺寸单位见字段注释）
 * TagConfig cfg = new TagConfig.Builder()
 *
 *         // 卡片
 *         .itemBackground(0xFF000000)
 *         .itemCornerRadius(0)
 *
 *         // 文字
 *         .textColor(0xFF938F99)
 *         .textSize(12)
 *
 *         // 描边
 *         .strokeColors(0xFF938F99)
 *         .strokeWidth(1)
 *
 *         .build();
 *
 * // 2. 创建 Adapter（config 为 null 时自动使用默认配置）
 * TagAdapter adapter = new TagAdapter(tagList, cfg);
 *
 * // 3. 开启日志（可选；enableLog 是 static，全局闸需别处调 DebugLog.enableLog()）
 * TagAdapter.enableLog("Tag");
 *
 * // 4. 设置点击监听（接口是 click(Tag, int)，两个参数）
 * adapter.setListener((tag, pos) -> {
 *     // 处理点击事件，如跳转标签详情页
 * });
 *
 * // 5. 绑定到 RecyclerView
 * recyclerView.setAdapter(adapter);
 *
 * // 6. 数据更新（全量，DiffUtil 自动计算差异并局部刷新）
 * adapter.updateData(newList);
 * </pre>
 *
 * ============================================================
 * [本批 4 个文件没有图片三路加载，也没有数据库操作]
 *   Glide / ImageLoader / LoadOption / AesOption / RequestOptions /
 *   CenterCrop / RoundedCorners / loadAesBitmap / TripleImageLoader
 *   命中数均为 0 → 不引入 TripleImageLoader。
 *   LitePal / DAO / where / deleteAll / save 等命中数为 0
 *   （TagAdapter 里的 trim() 只是 enableLog 的 tag 判空，不是数据库）
 *   → safeTrim 条件不成立，本批无需补。
 *   上一轮已按 FavoriteActorDAO 对齐过的 FavoriteStudioDAO 不在本批，
 *   不重复改动。
 *
 * [本次改动]
 *  1) [必修] 点击回调原来先 getItem(pos) 并打日志，再判
 *     pos != RecyclerView.NO_POSITION：holder 已 detach 或异步提交期间
 *     pos == -1 时，getItem(-1) 先抛 IndexOutOfBoundsException，
 *     守卫根本走不到。改为先判 NO_POSITION 与 pos < getItemCount()，
 *     再取对象。
 *  2) [冗余] config 是 final 不可变，把与 position 无关的静态项移到
 *     onCreateViewHolder 的 applyStaticStyle() 设一次：
 *     Card 背景/圆角、文字色/字号、药丸描边、点击监听。
 *     原来每次 onBind 都重复设一遍相同的值。
 *  3) config == null 兜底由 new TagConfig.Builder().build()
 *     改调 TagConfig.defaultConfig()，配合 Config 的改动，
 *     默认值只有一个真相源。
 *  4) 修正使用范例 3 组硬错误：
 *     - 原第 1 步就 new TagAdapter(tagList, cfg)，但 cfg 到第 2 步才定义，
 *       且第 3 步又用同名变量 adapter 声明了一次 → 照抄编译不过；
 *     - 调用了不存在的 refreshPositionData(position)（代码区 0 次），
 *       position 也是未定义变量；注释「全量 / 单条」但只有全量方法；
 *     - enableLog 实际是 static，原范例用 adapter.enableLog(...) 且注释
 *       写「实例级开关」，改成 TagAdapter.enableLog(...) 并修正日志规则。
 *  5) 修正 enableLog / disableLog 的 Javadoc：
 *     「实例级开关」实际是 static 字段；disableLog() 是实例方法但修改的是
 *     static 字段，属原始设计，签名保持不变，只把描述改准确。
 *  6) 删掉 onBind Javadoc 的「所有逻辑与原版完全一致」——本次改动后
 *     已不成立。
 *  7) 补 DIFF 注释：url 为 null 的项一律返回 false（详见下方「保持不动」）。
 *
 * [有意保持、不擅自改]
 *  - enableLog() 不调用 DebugLog.enableLog()：类注释「日志规则」明确写
 *    全局开关由别处开启，DebugLog.d 内部已有 `if (!logEnabled) return`，
 *    所以 onBind 只判 enabled 与「双重控制」等价。与 MagnetAdapter /
 *    PlaySourceAdapter 那两轮口径一致，只修注释文字。
 *  - areItemsTheSame 只认 old.url 非空且 equals(new.url)；url 为 null 的项
 *    一律返回 false，每次刷新会被当成不同 item（移除+插入动画）。
 *    这是既有行为，改成 equals 全字段回退属于 item 身份判定变更，
 *    需你拍板，本次不动。
 *  - instanceof GradientDrawable gd 是 Java 16+ 模式匹配，
 *    build.gradle 的 sourceCompatibility 未给，沿用前几批口径不改。
 *    @drawable/bg_pill_outline 资源未提供，「运行时是否真是
 *    GradientDrawable」不下结论，instanceof 判断原样保留。
 *  - strokeColors 字段/方法名是复数但表示单个 @ColorInt，命名语义略怪，
 *    属 public API，不擅自改名。
 *
 * 对外 public API 零增减。
 * ============================================================
 */
public class TagAdapter extends ListAdapter<Tag, TagAdapter.ViewHolder> {

    /* ==================== 日志控制 ==================== */
    private static final String DEFAULT_TAG = "TagAdapter";
    private static DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private static boolean enabled = false;

    /**
     * 开启 TagAdapter 日志，传入自定义 tag，为 null 或空时自动使用默认 tag。
     * 日志受全局 DebugLog 开关和文件级（static）开关双重控制。
     */
    public static void enableLog(String tag) {
        enabled = true;
        debugLog = new DebugLog((tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG);
    }

    /**
     * 关闭 TagAdapter 文件级（static）日志开关，不影响 DebugLog 全局开关。
     * 本方法是实例方法，但修改的是 static 字段，属原始设计，签名保持不变。
     */
    public void disableLog() {
        enabled = false;
    }

    /* ==================== DiffUtil ==================== */

    /**
     * DiffUtil 回调，负责判断两个 Tag 是否为同一条数据以及内容是否相同。
     * areItemsTheSame 使用 url 作为唯一标识判断是否为同一项。
     * areContentsTheSame 委托给 Tag.isContentSame() 进行全字段比对。
     */
    private static final DiffUtil.ItemCallback<Tag> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Tag>() {

                /**
                 * 判断是否为同一条数据，使用 url 字段做唯一标识。
                 * 仅当 old url 非null且与 new url 相等才认为是同一项；
                 * url 为 null 的项一律返回 false（既有行为，见类注释）。
                 */
                @Override
                public boolean areItemsTheSame(@NonNull Tag oldItem, @NonNull Tag newItem) {
                    return oldItem.getUrl() != null
                            && oldItem.getUrl().equals(newItem.getUrl());
                }

                /**
                 * 判断同一项的内容是否发生变化，
                 * 委托给 Tag.isContentSame() 进行全字段比对。
                 */
                @Override
                public boolean areContentsTheSame(@NonNull Tag oldItem, @NonNull Tag newItem) {
                    return oldItem.isContentSame(newItem);
                }
            };

    /* ==================== 数据与配置 ==================== */

    private final TagConfig config;
    private ItemListener itemListener;

    /**
     * 唯一构造器。config 为 null 时自动使用全套默认 TagConfig。
     * 内部初始化 ListAdapter 并提交初始数据列表。
     */
    public TagAdapter(List<Tag> tagList, TagConfig config) {
        super(DIFF_CALLBACK);
        this.config = (config == null) ? TagConfig.defaultConfig() : config;
        submitList(tagList == null ? new ArrayList<>() : new ArrayList<>(tagList));
    }

    /* ==================== ViewHolder ==================== */

    /**
     * ViewHolder 持有 item 布局中的各个 View 引用，
     * 包括 CardView 和标签文本 TextView。
     */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        CardView item;
        TextView tagView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            item = itemView.findViewById(R.id.item);
            tagView = itemView.findViewById(R.id.tagView);
        }
    }

    /**
     * 创建 ViewHolder，加载 adapter_tag 布局并实例化 ViewHolder。
     * 由 final config 驱动、与 position 无关的样式和监听在这里一次性设置。
     */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_tag, parent, false);
        ViewHolder holder = new ViewHolder(view);
        applyStaticStyle(parent.getContext(), holder);
        return holder;
    }

    /** config 不可变，这些属性对每个 holder 都相同，无需每次 onBind 重设。 */
    private void applyStaticStyle(@NonNull Context ctx, @NonNull ViewHolder holder) {
        // ---------------- Card 背景 / 圆角 ----------------
        holder.item.setCardBackgroundColor(config.itemBackground);
        holder.item.setRadius(dp2px(ctx, config.itemCornerRadius));

        // ---------------- 文字颜色 / 字号 ----------------
        holder.tagView.setTextColor(config.textColor);
        holder.tagView.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.textSize);

        // ---------------- 描边（GradientDrawable）----------------
        // 依赖 adapter_tag.xml 的 @drawable/bg_pill_outline 运行时
        // 确实是 GradientDrawable；该资源文件未提供，保持原判断不猜。
        if (holder.tagView.getBackground() instanceof GradientDrawable gd) {
            gd.setStroke(
                    dp2px(ctx, config.strokeWidth),
                    config.strokeColors
            );
        }

        // ---------------- 点击 ----------------
        // setOnClickListener 本身会把 CardView 置为 clickable，无需显式调用
        holder.item.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            // [必修] 先判有效位置再取对象，避免 pos == -1 时崩溃
            if (pos == RecyclerView.NO_POSITION || pos >= getItemCount()) {
                return;
            }
            Tag t = getItem(pos);
            // 日志：点击事件（DebugLog.d 内部还会判全局闸）
            if (enabled) {
                debugLog.d(getClass().getSimpleName() + " 点击了 位置=" + pos
                        + "  数据=" + t.toLogString());
            }
            if (itemListener != null) {
                itemListener.click(t, pos);
            }
        });
    }

    /**
     * 绑定数据到 ViewHolder。只处理与 position 相关的内容：
     * 绑定日志与标签文字（Tag.chineseName）。
     */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Tag tag = getItem(position);

        // 日志：绑定数据（DebugLog.d 内部还会判全局闸）
        if (enabled) {
            debugLog.d(getClass().getSimpleName() + " 绑定数据 位置=" + position
                    + "  数据=" + tag.toLogString());
        }

        // ---------------- 文字内容 ----------------
        holder.tagView.setText(tag.getChineseName());
    }

    /* ==================== 数据更新 ==================== */

    /**
     * 更新全部数据。通过 submitList 提交新列表，
     * DiffUtil 自动计算差异并局部刷新，无需手动调用 notifyDataSetChanged。
     */
    public void updateData(@Nullable List<Tag> list) {
        if (enabled) {
            int size = (list != null) ? list.size() : 0;
            debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);
        }
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    /* ==================== 接口 ==================== */

    /**
     * 点击监听接口，定义标签被点击时的回调方法。
     */
    public interface ItemListener {

        /**
         * 点击标签时触发的回调。
         *
         * @param tag      标签实体类对象
         * @param position 点击位置
         */
        void click(Tag tag, int position);
    }

    /**
     * 设置点击监听，传入实现 ItemListener 接口的对象。
     */
    public void setListener(ItemListener l) {
        this.itemListener = l;
    }

    /* ==================== 工具方法 ==================== */

    /**
     * 将 dp 单位转换为 px，用于动态设置 stroke 宽度、圆角等。
     */
    private static int dp2px(Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}
