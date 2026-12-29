package github.nooblong.btncm.bilibili;

import github.nooblong.btncm.enums.VideoOrderEnum;
import lombok.extern.slf4j.Slf4j;

import java.util.Iterator;

/**
 * 多p视频迭代器
 */
@Slf4j
public class PartIterator implements Iterator<SimpleVideoInfo> {

    final BilibiliVideoService videoService;
    int limitSec;
    int minSec;
    VideoOrderEnum videoOrder;
    SimpleVideoInfo[] videos;
    int index;
    int upVideosTotalNum;
    String bvid;

    public PartIterator(BilibiliVideoService videoService, int limitSec, int minSec, VideoOrderEnum videoOrder, String bvid) {
        this.videoService = videoService;
        this.limitSec = limitSec;
        this.minSec = minSec;
        this.videoOrder = videoOrder;
        this.bvid = bvid;
    }

    @Override
    public boolean hasNext() {
        lazyInit();
        return index < videos.length;
    }

    @Override
    public SimpleVideoInfo next() {
        SimpleVideoInfo result;
        if (hasNext()) {
            if (videoOrder == VideoOrderEnum.PUB_NEW_FIRST_THEN_OLD) {
                result = videos[index];
            } else {
                // 倒序遍历
                result = videos[videos.length - 1 - index];
            }
            index++;
            if (result.getDuration() > limitSec || result.getDuration() < minSec) {
                log.info("part超过限制时长: 歌曲:{} 时长:{} 超过了限制:{} - {}",
                        result.getPartName(), result.getDuration(), minSec, limitSec);
                return next();
            }
            log.info("part: {}, 位置: {}, 总数:{}", result.getPartName(), index, upVideosTotalNum);
            return result;
        }
        throw new ArrayIndexOutOfBoundsException();
    }

    public void lazyInit() {
        if (this.videos == null) {
            log.info("初始化集合:");
            // 第一次初始化
            // 先查总数
            IteratorCollectionTotalList<SimpleVideoInfo> partVideosFromBilibili = videoService.getPartVideosFromBilibili(bvid);
            videos = partVideosFromBilibili.getData().toArray(new SimpleVideoInfo[0]);
            upVideosTotalNum = partVideosFromBilibili.getTotalNum();
        }
    }
}
