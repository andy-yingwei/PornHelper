package com.example.pornhelper.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.pornhelper.actor.ActorLite;
import com.example.pornhelper.actor.ActorProfile;
import com.example.pornhelper.category.Category;
import com.example.pornhelper.comic.ComicLite;
import com.example.pornhelper.portrait.PortraitLite;
import com.example.pornhelper.shortVideo.ShortVideo;
import com.example.pornhelper.studio.Studio;
import com.example.pornhelper.table.FavoriteActor;
import com.example.pornhelper.table.FavoriteVideo;
import com.example.pornhelper.tag.Tag;
import com.example.pornhelper.video.VideoLite;
import com.example.pornhelper.video.VideoProfile;
import com.example.staterecyclerview.Resource;

import java.util.List;

/**
 * 抽象 Model 基类：只负责把各 Repository 基类的 LiveData 与抓取入口统一暴露给页面。

 * 仓库注入规则：
 * 1. 可以只注入页面实际用到的 Repository，其余保持 null。
 * 2. 未注入的 Repository，对应 getXxx() 返回 null；对应 loadXxx()/resetXxx() 静默跳过。
 * 3. setXxxRepo() 应在页面第一次 observe() 之前调用；已经 observe 旧 LiveData 后再换仓库，
 *    页面必须重新 observe 新仓库的 LiveData。
 * 4. RepositoryVideoBase 与 RepositoryShortVideoBase 完全独立，没有继承关系：
 *    - videoRepo 只提供视频列表、视频详情、短剧 m3u8、收藏视频；
 *    - shortVideoRepo 单独提供精选短视频流；
 *    - 页面需要短视频时，单独注入 shortVideoRepo，短视频相关方法只访问 shortVideoRepo。
 */
public abstract class AbstractModel extends ViewModel {

    // ======================= 仓库字段（可空，按需注入） =======================

    /** 演员仓库，可为 null */
    protected RepositoryActorBase actorRepo;
    /** 视频仓库（只含视频 / 短剧 / 收藏流，不含短视频流），可为 null */
    protected RepositoryVideoBase videoRepo;
    /** 精选短视频仓库（独立于 videoRepo），可为 null */
    protected RepositoryShortVideoBase shortVideoRepo;
    /** 分类仓库，可为 null */
    protected RepositoryCategoryBase categoryRepo;
    /** 漫画仓库，可为 null */
    protected RepositoryComicBase comicRepo;
    /** 写真仓库，可为 null */
    protected RepositoryPortraitBase portraitRepo;
    /** 片商仓库，可为 null */
    protected RepositoryStudioBase studioRepo;
    /** 标签仓库，可为 null */
    protected RepositoryTagBase tagRepo;

    /**
     * 无参构造器：所有仓库初始为 null，子类可随后通过 setXxxRepo() 按需注入。
     * 与全参构造器二选一。
     */
    protected AbstractModel() {}

    /**
     * 全参构造器：不需要的仓库直接传 null。
     * 与无参构造器 + set 注入二选一。
     */
    protected AbstractModel(RepositoryActorBase actorRepo,
                            RepositoryVideoBase videoRepo,
                            RepositoryShortVideoBase shortVideoRepo,
                            RepositoryCategoryBase categoryRepo,
                            RepositoryComicBase comicRepo,
                            RepositoryPortraitBase portraitRepo,
                            RepositoryStudioBase studioRepo,
                            RepositoryTagBase tagRepo) {
        this.actorRepo = actorRepo;
        this.videoRepo = videoRepo;
        this.shortVideoRepo = shortVideoRepo;
        this.categoryRepo = categoryRepo;
        this.comicRepo = comicRepo;
        this.portraitRepo = portraitRepo;
        this.studioRepo = studioRepo;
        this.tagRepo = tagRepo;
    }

    // ======================= 仓库 set 方法 =======================

    /** 注入演员仓库；传 null 表示不使用 */
    public void setActorRepo(RepositoryActorBase actorRepo) {
        this.actorRepo = actorRepo;
    }

    /** 注入视频仓库（只含视频 / 短剧 / 收藏流）；传 null 表示不使用 */
    public void setVideoRepo(RepositoryVideoBase videoRepo) {
        this.videoRepo = videoRepo;
    }

    /** 注入精选短视频仓库；传 null 表示不使用 */
    public void setShortVideoRepo(RepositoryShortVideoBase shortVideoRepo) {
        this.shortVideoRepo = shortVideoRepo;
    }

    /** 注入分类仓库；传 null 表示不使用 */
    public void setCategoryRepo(RepositoryCategoryBase categoryRepo) {
        this.categoryRepo = categoryRepo;
    }

    /** 注入漫画仓库；传 null 表示不使用 */
    public void setComicRepo(RepositoryComicBase comicRepo) {
        this.comicRepo = comicRepo;
    }

    /** 注入写真仓库；传 null 表示不使用 */
    public void setPortraitRepo(RepositoryPortraitBase portraitRepo) {
        this.portraitRepo = portraitRepo;
    }

    /** 注入片商仓库；传 null 表示不使用 */
    public void setStudioRepo(RepositoryStudioBase studioRepo) {
        this.studioRepo = studioRepo;
    }

    /** 注入标签仓库；传 null 表示不使用 */
    public void setTagRepo(RepositoryTagBase tagRepo) {
        this.tagRepo = tagRepo;
    }

    // ======================= 仓库是否已注入 =======================

    public boolean hasActorRepo()      { return actorRepo != null; }
    public boolean hasVideoRepo()      { return videoRepo != null; }
    public boolean hasShortVideoRepo() { return shortVideoRepo != null; }
    public boolean hasCategoryRepo()   { return categoryRepo != null; }
    public boolean hasComicRepo()      { return comicRepo != null; }
    public boolean hasPortraitRepo()   { return portraitRepo != null; }
    public boolean hasStudioRepo()     { return studioRepo != null; }
    public boolean hasTagRepo()        { return tagRepo != null; }

    // ======================= 演员 =======================

    /** 演员页面提示文案；未注入演员仓库时返回 null */
    public LiveData<String> getActorInfo() {
        return actorRepo != null ? actorRepo.getActorInfo() : null;
    }

    /** 演员列表最大页数；未注入演员仓库时返回 null */
    public LiveData<Integer> getActorMaxPage() {
        return actorRepo != null ? actorRepo.getActorMaxPage() : null;
    }

    /** 演员错误流；未注入演员仓库时返回 null */
    public LiveData<String> getActorError() {
        return actorRepo != null ? actorRepo.getActorError() : null;
    }

    /** 演员列表；未注入演员仓库时返回 null */
    public LiveData<Resource<List<ActorLite>>> getActors() {
        return actorRepo != null ? actorRepo.getActorListLive() : null;
    }

    /** 演员详情；未注入演员仓库时返回 null */
    public LiveData<ActorProfile> getActorProfile() {
        return actorRepo != null ? actorRepo.getActorProfileLive() : null;
    }

    /** 演员详情下的视频列表；未注入演员仓库时返回 null */
    public MutableLiveData<Resource<List<VideoLite>>> getActorVideos() {
        return actorRepo != null ? actorRepo.getActorVideosLive() : null;
    }

    /** 收藏演员列表；未注入演员仓库时返回 null */
    public LiveData<Resource<List<FavoriteActor>>> getFavoriteActors() {
        return actorRepo != null ? actorRepo.getActorFavoriteLive() : null;
    }

    /** 重置演员仓库有关列表；未注入时跳过 */
    public void resetActors() {
        if (actorRepo != null) {
            actorRepo.resetActorList();
        }
    }

    /** 重置演员仓库有关详情；未注入时跳过 */
    public void resetActorDetail() {
        if (actorRepo != null) {
            actorRepo.resetActorDetail();
        }
    }

    /** 重置演员仓库有关收藏；未注入时跳过 */
    public void resetActorFavorite() {
        if (actorRepo != null) {
            actorRepo.resetActorFavorite();
        }
    }


    /** 让演员 profile 加载标记失效；未注入时跳过 */
    public void invalidateActorProfile() {
        if (actorRepo != null) {
            actorRepo.invalidateActorProfile();
        }
    }

    /** 让演员 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateActorListMaxPage() {
        if (actorRepo != null) {
            actorRepo.invalidateActorListMaxPage();
        }
    }

    /** 让演员 isLoadedVideosMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateActorVideosMaxPage() {
        if (actorRepo != null) {
            actorRepo.invalidateActorVideosMaxPage();
        }
    }

    /** 抓取演员列表；未注入时跳过 */
    public void loadActors(String url) {
        if (actorRepo != null) {
            actorRepo.fetchActors(url);
        }
    }

    /** 抓取演员详情与视频列表；未注入时跳过 */
    public void loadActorDetail(String url) {
        if (actorRepo != null) {
            actorRepo.fetchActorDetail(url);
        }
    }

    /** 抓取收藏演员；未注入时跳过 */
    public void loadFavoriteActors() {
        if (actorRepo != null) {
            actorRepo.fetchFavoriteActors();
        }
    }

    // ======================= 视频（不含短视频流） =======================

    /** 视频页面提示文案；未注入视频仓库时返回 null */
    public LiveData<String> getVideoInfo() {
        return videoRepo != null ? videoRepo.getVideoInfo() : null;
    }

    /** 视频列表最大页数；未注入视频仓库时返回 null */
    public LiveData<Integer> getVideoMaxPage() {
        return videoRepo != null ? videoRepo.getVideoMaxPage() : null;
    }

    /** 视频错误流；未注入视频仓库时返回 null */
    public LiveData<String> getVideoError() {
        return videoRepo != null ? videoRepo.getVideoError() : null;
    }

    /** 视频列表；未注入视频仓库时返回 null */
    public LiveData<Resource<List<VideoLite>>> getVideos() {
        return videoRepo != null ? videoRepo.getVideoListLive() : null;
    }

    /** 视频 / 短剧详情；未注入视频仓库时返回 null */
    public LiveData<VideoProfile> getVideoDetail() {
        return videoRepo != null ? videoRepo.getVideoDetailLive() : null;
    }

    /** 短剧每集 m3u8 地址；未注入视频仓库时返回 null */
    public LiveData<String> getM3u8() {
        return videoRepo != null ? videoRepo.getM3u8Live() : null;
    }

    /** 收藏视频列表；未注入视频仓库时返回 null */
    public LiveData<Resource<List<FavoriteVideo>>> getFavoriteVideos() {
        return videoRepo != null ? videoRepo.getFavoriteVideosLive() : null;
    }

    /** 重置视频仓库有关列表；未注入时跳过 */
    public void resetVideoList() {
        if (videoRepo != null) {
            videoRepo.resetVideoList();
        }
    }

    /** 让视频仓库 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateVideoListMaxPage() {
        if (videoRepo != null) {
            videoRepo.invalidateVideoListMaxPage();
        }
    }

    /** 重置视频仓库有关详情；未注入时跳过 */
    public void resetVideoDetail() {
        if (videoRepo != null) {
            videoRepo.resetVideoDetail();
        }
    }

    /** 重置视频仓库短剧 m3u8 流；未注入时跳过 */
    public void resetM3u8() {
        if (videoRepo != null) {
            videoRepo.resetM3u8();
        }
    }

    /** 重置视频仓库收藏流；未注入时跳过 */
    public void resetFavoriteVideos() {
        if (videoRepo != null) {
            videoRepo.resetFavoriteVideos();
        }
    }

    /** 抓取视频列表；未注入视频仓库时跳过 */
    public void loadVideos(String url) {
        if (videoRepo != null) {
            videoRepo.fetchVideos(url);
        }
    }

    /** 抓取视频播放详情；未注入视频仓库时跳过 */
    public void loadVideoDetail(String url) {
        if (videoRepo != null) {
            videoRepo.fetchVideoDetail(url);
        }
    }

    /** 抓取每集 m3u8 播放地址；未注入视频仓库时跳过 */
    public void loadM3u8(String url) {
        if (videoRepo != null) {
            videoRepo.fetchM3u8(url);
        }
    }

    /** 抓取收藏视频；未注入视频仓库时跳过 */
    public void loadFavoriteVideos() {
        if (videoRepo != null) {
            videoRepo.fetchFavoriteVideos();
        }
    }

    // ======================= 精选短视频（独立流） =======================

    /** 精选短视频列表；未注入短视频仓库时返回 null */
    public LiveData<List<ShortVideo>> getShortVideos() {
        return shortVideoRepo != null ? shortVideoRepo.getShortVideos() : null;
    }

    /** 短视频独立错误流；未注入短视频仓库时返回 null */
    public LiveData<String> getShortVideoError() {
        return shortVideoRepo != null ? shortVideoRepo.getShortVideoError() : null;
    }

    /** 短视频是否还有下一页；未注入短视频仓库时返回 false */
    public boolean hasMoreShortVideos() {
        return shortVideoRepo != null && shortVideoRepo.hasMoreShortVideos();
    }

    /** 重置短视频仓库；未注入时跳过 */
    public void resetShortVideos() {
        if (shortVideoRepo != null) {
            shortVideoRepo.resetShortVideo();
        }
    }

    /** 抓取精选短视频列表；未注入短视频仓库时跳过 */
    public void loadShortVideos(String url) {
        if (shortVideoRepo != null) {
            shortVideoRepo.fetchShortVideos(url);
        }
    }

    // ======================= 分类 =======================

    /** 分类页面提示文案；未注入分类仓库时返回 null */
    public LiveData<String> getCategoryInfo() {
        return categoryRepo != null ? categoryRepo.getCategoryInfo() : null;
    }

    /** 分类列表最大页数；未注入分类仓库时返回 null */
    public LiveData<Integer> getCategoryMaxPage() {
        return categoryRepo != null ? categoryRepo.getCategoryMaxPage() : null;
    }

    /** 分类错误流；未注入分类仓库时返回 null */
    public LiveData<String> getCategoryError() {
        return categoryRepo != null ? categoryRepo.getCategoryError() : null;
    }

    /** 分类列表；未注入分类仓库时返回 null */
    public LiveData<Resource<List<Category>>> getCategories() {
        return categoryRepo != null ? categoryRepo.getCategoryListLive() : null;
    }

    /** 分类详情视频列表；未注入分类仓库时返回 null */
    public LiveData<Resource<List<VideoLite>>> getCategoryVideos() {
        return categoryRepo != null ? categoryRepo.getCategoryVideosLive() : null;
    }

    /** 重置分类仓库有关列表；未注入时跳过 */
    public void resetCategories() {
        if (categoryRepo != null) {
            categoryRepo.resetCategoryList();
        }
    }

    /** 让分类仓库 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateCategoryListMaxPage() {
        if (categoryRepo != null) {
            categoryRepo.invalidateCategoryListMaxPage();
        }
    }

    /** 重置分类仓库有关详情视频；未注入时跳过 */
    public void resetCategoryDetail() {
        if (categoryRepo != null) {
            categoryRepo.resetCategoryDetail();
        }
    }

    /** 让分类仓库isLoadedVideosMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateCategoryVideosMaxPage() {
        if (categoryRepo != null) {
            categoryRepo.invalidateCategoryVideosMaxPage();
        }
    }

    /** 抓取分类列表；未注入时跳过 */
    public void loadCategories(String url) {
        if (categoryRepo != null) {
            categoryRepo.fetchCategories(url);
        }
    }

    /** 抓取分类详情视频列表；未注入时跳过 */
    public void loadCategoryDetail(String url) {
        if (categoryRepo != null) {
            categoryRepo.fetchCategoryDetail(url);
        }
    }

    // ======================= 漫画 =======================

    /** 漫画页面提示文案；未注入漫画仓库时返回 null */
    public LiveData<String> getComicInfo() {
        return comicRepo != null ? comicRepo.getComicInfo() : null;
    }

    /** 漫画列表最大页数；未注入漫画仓库时返回 null */
    public LiveData<Integer> getComicMaxPage() {
        return comicRepo != null ? comicRepo.getComicMaxPage() : null;
    }

    /** 漫画错误流；未注入漫画仓库时返回 null */
    public LiveData<String> getComicError() {
        return comicRepo != null ? comicRepo.getComicError() : null;
    }

    /** 漫画列表；未注入漫画仓库时返回 null */
    public LiveData<Resource<List<ComicLite>>> getComics() {
        return comicRepo != null ? comicRepo.getComicListLive() : null;
    }

    /** 漫画详情图片地址列表；未注
     * 入漫画仓库时返回 null */
    public LiveData<Resource<List<String>>> getComicImages() {
        return comicRepo != null ? comicRepo.getComicImagesLive() : null;
    }

    /** 重置漫画仓库有关列表；未注入时跳过 */
    public void resetComics() {
        if (comicRepo != null) {
            comicRepo.resetComicList();
        }
    }

    /** 让漫画仓库 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateComicListMaxPage() {
        if (comicRepo != null) {
            comicRepo.invalidateComicListMaxPage();
        }
    }


    /** 重置漫画仓库有关详情；未注入时跳过 */
    public void resetComicDetail() {
        if (comicRepo != null) {
            comicRepo.resetComicDetail();
        }
    }

    /** 让漫画仓库 isLoadedImagesMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateComicImagesMaxPage() {
        if (comicRepo != null) {
            comicRepo.invalidateComicImagesMaxPage();
        }
    }

    /** 抓取漫画列表；未注入时跳过 */
    public void loadComics(String url) {
        if (comicRepo != null) {
            comicRepo.fetchComics(url);
        }
    }

    /** 抓取漫画详情图片列表；未注入时跳过 */
    public void loadComicDetail(String url) {
        if (comicRepo != null) {
            comicRepo.fetchComicDetail(url);
        }
    }

    // ======================= 写真 =======================

    /** 写真页面提示文案；未注入写真仓库时返回 null */
    public LiveData<String> getPortraitInfo() {
        return portraitRepo != null ? portraitRepo.getPortraitInfo() : null;
    }

    /** 写真列表最大页数；未注入写真仓库时返回 null */
    public LiveData<Integer> getPortraitMaxPage() {
        return portraitRepo != null ? portraitRepo.getPortraitMaxPage() : null;
    }

    /** 写真错误流；未注入写真仓库时返回 null */
    public LiveData<String> getPortraitError() {
        return portraitRepo != null ? portraitRepo.getPortraitError() : null;
    }

    /** 写真列表；未注入写真仓库时返回 null */
    public LiveData<Resource<List<PortraitLite>>> getPortraits() {
        return portraitRepo != null ? portraitRepo.getPortraitListLive() : null;
    }

    /** 写真详情图片地址列表；未注入写真仓库时返回 null */
    public LiveData<Resource<List<String>>> getPortraitImages() {
        return portraitRepo != null ? portraitRepo.getPortraitImagesLive() : null;
    }

    /** 重置写真仓库有关列表；未注入时跳过 */
    public void resetPortraits() {
        if (portraitRepo != null) {
            portraitRepo.resetPortraitList();
        }
    }

    /** 让写真仓库 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidatePortraitListMaxPage() {
        if (portraitRepo != null) {
            portraitRepo.invalidatePortraitListMaxPage();
        }
    }

    /** 重置写真仓库有关详情；未注入时跳过 */
    public void resetPortraitDetail() {
        if (portraitRepo != null) {
            portraitRepo.resetPortraitDetail();
        }
    }

    /** 让写真仓库 isLoadedImagesMaxPage 加载标记失效；未注入时跳过 */
    public void invalidatePortraitImagesMaxPage() {
        if (portraitRepo != null) {
            portraitRepo.invalidatePortraitImagesMaxPage();
        }
    }

    /** 抓取写真列表；未注入时跳过 */
    public void loadPortraits(String url) {
        if (portraitRepo != null) {
            portraitRepo.fetchPortraits(url);
        }
    }

    /** 抓取写真详情图片列表；未注入时跳过 */
    public void loadPortraitDetail(String url, int pageIndex) {
        if (portraitRepo != null) {
            portraitRepo.fetchPortraitDetail(url);
        }
    }

    // ======================= 片商 =======================

    /** 片商页面提示文案；未注入片商仓库时返回 null */
    public LiveData<String> getStudioInfo() {
        return studioRepo != null ? studioRepo.getStudioInfo() : null;
    }

    /** 片商列表最大页数；未注入片商仓库时返回 null */
    public LiveData<Integer> getStudioMaxPage() {
        return studioRepo != null ? studioRepo.getStudioMaxPage() : null;
    }

    /** 片商错误流；未注入片商仓库时返回 null */
    public LiveData<String> getStudioError() {
        return studioRepo != null ? studioRepo.getStudioError() : null;
    }

    /** 片商列表；未注入片商仓库时返回 null */
    public LiveData<Resource<List<Studio>>> getStudios() {
        return studioRepo != null ? studioRepo.getStudioListLive() : null;
    }

    /** 片商详情视频列表；未注入片商仓库时返回 null */
    public LiveData<Resource<List<VideoLite>>> getStudioVideos() {
        return studioRepo != null ? studioRepo.getStudioVideosLive() : null;
    }

    /** 重置片商仓库有关列表；未注入时跳过 */
    public void resetStudios() {
        if (studioRepo != null) {
            studioRepo.resetStudioList();
        }
    }

    /** 让片商仓库 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateStudioListMaxPage() {
        if (studioRepo != null) {
            studioRepo.invalidateStudioListMaxPage();
        }
    }

    /** 重置片商仓库有关详情视频；未注入时跳过 */
    public void resetStudioDetail() {
        if (studioRepo != null) {
            studioRepo.resetStudioDetail();
        }
    }

    /** 让片商仓库 isLoadedVideosMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateStudioVideosMaxPage() {
        if (studioRepo != null) {
            studioRepo.invalidateStudioVideosMaxPage();
        }
    }

    /** 抓取片商列表；未注入时跳过 */
    public void loadStudios(String url) {
        if (studioRepo != null) {
            studioRepo.fetchStudios(url);
        }
    }

    /** 抓取片商详情视频列表；未注入时跳过 */
    public void loadStudioDetail(String url) {
        if (studioRepo != null) {
            studioRepo.fetchStudioDetail(url);
        }
    }

    // ======================= 标签 =======================

    /** 标签页面提示文案；未注入标签仓库时返回 null */
    public LiveData<String> getTagInfo() {
        return tagRepo != null ? tagRepo.getTagInfo() : null;
    }

    /** 标签列表最大页数；未注入标签仓库时返回 null */
    public LiveData<Integer> getTagMaxPage() {
        return tagRepo != null ? tagRepo.getTagMaxPage() : null;
    }

    /** 标签错误流；未注入标签仓库时返回 null */
    public LiveData<String> getTagError() {
        return tagRepo != null ? tagRepo.getTagError() : null;
    }

    /** 标签列表；未注入标签仓库时返回 null */
    public LiveData<Resource<List<Tag>>> getTags() {
        return tagRepo != null ? tagRepo.getTagListLive() : null;
    }

    /** 标签详情视频列表；未注入标签仓库时返回 null */
    public LiveData<Resource<List<VideoLite>>> getTagVideos() {
        return tagRepo != null ? tagRepo.getTagVideosLive() : null;
    }

    /** 重置标签仓库有关列表；未注入时跳过 */
    public void resetTags() {
        if (tagRepo != null) {
            tagRepo.resetTagList();
        }
    }

    /** 让标签仓库 isLoadedListMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateTagListMaxPage() {
        if (tagRepo != null) {
            tagRepo.invalidateTagListMaxPage();
        }
    }

    /** 重置标签仓库有关详情视频；未注入时跳过 */
    public void resetTagDetail() {
        if (tagRepo != null) {
            tagRepo.resetTagDetail();
        }
    }

    /** 让标签仓库 isLoadedVideosMaxPage 加载标记失效；未注入时跳过 */
    public void invalidateTagVideosMaxPage() {
        if (tagRepo != null) {
            tagRepo.invalidateTagVideosMaxPage();
        }
    }

    /** 抓取标签列表；未注入时跳过 */
    public void loadTags(String url) {
        if (tagRepo != null) {
            tagRepo.fetchTags(url);
        }
    }

    /** 抓取标签详情视频列表；未注入时跳过 */
    public void loadTagDetail(String url) {
        if (tagRepo != null) {
            tagRepo.fetchTagDetail(url);
        }
    }
}
