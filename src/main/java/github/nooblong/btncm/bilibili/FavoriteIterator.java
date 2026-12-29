package github.nooblong.btncm.bilibili;

import github.nooblong.btncm.enums.VideoOrderEnum;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * 收藏夹迭代器
 */
@Slf4j
public class FavoriteIterator implements Iterator<SimpleVideoInfo> {

    private final String favoriteId;
    private final BilibiliVideoService videoService;
    private final BilibiliUserService userService;
    private final int limitSec;
    private final int minSec;
    private int index;
    private SimpleVideoInfo[] videos;
    private int page = 1;
    private int hasNextPage;
    private final boolean checkPart;
    List<SimpleVideoInfo> insidePartList = new ArrayList<>();

    public FavoriteIterator(String favoriteId,
                            BilibiliVideoService videoService,
                            BilibiliUserService userService,
                            int limitSec,
                            int minSec,
                            boolean checkPart) {
        this.favoriteId = favoriteId;
        this.videoService = videoService;
        this.userService = userService;
        this.limitSec = limitSec;
        this.minSec = minSec;
        this.checkPart = checkPart;
    }

    public void lazyInit() {
        if (videos == null) {
            log.debug("favorite初始化集合:");
            IteratorCollectionTotalList<SimpleVideoInfo> favoriteVideoListFromBilibili = userService.getFavoriteVideoListFromBilibili(
                    favoriteId,
                    page);
            videos = favoriteVideoListFromBilibili.getData().toArray(new SimpleVideoInfo[0]);
            hasNextPage = favoriteVideoListFromBilibili.getTotalNum();
        }
    }

    @Override
    public boolean hasNext() {
        lazyInit();
        if (index == videos.length && hasNextPage != 0) {
            log.debug("favorite收藏夹还有下一页");
            IteratorCollectionTotalList<SimpleVideoInfo> favoriteVideoListFromBilibili = userService.getFavoriteVideoListFromBilibili(
                    favoriteId,
                    ++page);
            videos = favoriteVideoListFromBilibili.getData().toArray(new SimpleVideoInfo[0]);
            hasNextPage = favoriteVideoListFromBilibili.getTotalNum();
            index = 0;
            return true;
        }
        return index < videos.length;
    }

    @Override
    public SimpleVideoInfo next() {
        log.debug("favorite当前位置: {}", index);
        SimpleVideoInfo result;
        if (hasNext()) {
            if (!insidePartList.isEmpty()) {
                SimpleVideoInfo remove = insidePartList.remove(0);
                log.debug("simple当前位置:多part内部: {}, cid: {}", remove.getTitle(), remove.getCid());
                return remove;
            }
            result = videos[index];
            index++;
            if (result.getDuration() > limitSec && !checkPart) {
                log.debug("favorite歌曲:{} 时长:{} 超过了限制:{} - {}", result.getTitle(), result.getDuration(), minSec, limitSec);
                return next();
            }
            if (checkPart) {
                BilibiliFullVideo fullVideo = videoService.getFullVideoByBvidOrUrl(result.getBvid());
                if (fullVideo.getHasMultiPart()) {
                    log.debug("simple检测到多p视频: {}", fullVideo.getTitle());
                    // 多p视频不要直接返回，从p1开始返回
                    // 对part内做时间限制
                    try {

                        Iterator<SimpleVideoInfo> partIterator = new PartIterator(
                                videoService,
                                limitSec,
                                minSec,
                                VideoOrderEnum.PUB_NEW_FIRST_THEN_OLD,
                                fullVideo.getBvid());
                        while (partIterator.hasNext()) {
                            SimpleVideoInfo next = partIterator.next();
                            insidePartList.add(next);
                        }
                    } catch (ArrayIndexOutOfBoundsException e) {
                        // ignore
                    }
                    SimpleVideoInfo remove = insidePartList.remove(0);
                    log.debug("simple多p视频第一次返回: {}", remove.getPartName());
                    return remove;
                }
            }
            return result;
        }
        throw new ArrayIndexOutOfBoundsException();
    }
}
