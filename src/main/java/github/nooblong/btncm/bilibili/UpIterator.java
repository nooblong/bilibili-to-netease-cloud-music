package github.nooblong.btncm.bilibili;

import github.nooblong.btncm.enums.UserVideoOrderEnum;
import github.nooblong.btncm.enums.VideoOrderEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.Assert;

import java.util.concurrent.atomic.AtomicInteger;


/**
 * up主迭代器
 */
@Slf4j
public class UpIterator extends SimplePageIterator {
    private final String keyWord;
    private final UserVideoOrderEnum userVideoOrder;
    private final BilibiliUserService userService;
    String upId;
    // 从第几页的第1/最后开始遍历
    int lastTotalIndexUp = 1;


    public UpIterator(BilibiliVideoService videoService,
                      BilibiliUserService userService,
                      String upId,
                      String keyWord,
                      int limitSec,
                      int minSec,
                      VideoOrderEnum videoOrder,
                      UserVideoOrderEnum userVideoOrder,
                      boolean checkPart,
                      Integer lastTotalIndex,
                      String channelIds,
                      AtomicInteger counter) {
        super(videoService, limitSec, minSec, videoOrder, checkPart, lastTotalIndex, channelIds, counter);
        this.userService = userService;
        this.upId = upId;
        this.keyWord = keyWord;
        this.userVideoOrder = userVideoOrder;
        if (lastTotalIndex > 0) {
            this.lastTotalIndexUp = lastTotalIndex;
        }
        Assert.isTrue(videoOrder == VideoOrderEnum.PUB_NEW_FIRST_THEN_OLD ||
                videoOrder == VideoOrderEnum.PUB_OLD_FIRST_THEN_NEW, "Up主迭代器不支持该排序类型");
    }

    @Override
    SimpleVideoInfo[] getNextPage(int currentPn, int pageSize) {
        return userService.getUpVideoListFromBilibili(upId, pageSize, currentPn + 1,
                userVideoOrder, keyWord).getData().toArray(new SimpleVideoInfo[0]);
    }

    @Override
    SimpleVideoInfo[] getPreviousPage(int currentPn, int pageSize) {
        return userService.getUpVideoListFromBilibili(upId, pageSize, currentPn - 1,
                userVideoOrder, keyWord).getData().toArray(new SimpleVideoInfo[0]);
    }

    public void lazyInit() {
        if (this.videos == null) {
            log.debug("up初始化集合:");
            // 第一次初始化
            // 先查总数
            if (videoOrder == VideoOrderEnum.PUB_NEW_FIRST_THEN_OLD) {
                IteratorCollectionTotalList<SimpleVideoInfo> upVideoListFromBilibili = userService.getUpVideoListFromBilibili(upId, pageSize,
                        lastTotalIndexUp,
                        userVideoOrder, keyWord);
                videos = upVideoListFromBilibili.getData().toArray(new SimpleVideoInfo[0]);
                upVideosTotalNum = upVideoListFromBilibili.getTotalNum();
                this.totalIndex += (lastTotalIndexUp - 1) * pageSize;
                this.currentPageNo = lastTotalIndexUp;
                log.debug("up获取总数和第一页: {}", upVideoListFromBilibili.getTotalNum());
            } else {
                if (upVideosTotalNum == 0) {
                    IteratorCollectionTotalList<SimpleVideoInfo> toGetCount = userService.getUpVideoListFromBilibili(upId, pageSize,
                            1,
                            userVideoOrder, keyWord);
                    log.debug("up先获取一遍总数: {}", toGetCount.getTotalNum());
                    upVideosTotalNum = toGetCount.getTotalNum();
                }
                IteratorCollectionTotalList<SimpleVideoInfo> upVideoListFromBilibili = userService.getUpVideoListFromBilibili(upId, pageSize,
                        (upVideosTotalNum / pageSize) + 1 - lastTotalIndexUp + 1,
                        userVideoOrder, keyWord);
                if (lastTotalIndexUp == 2) {
                    this.totalIndex += upVideosTotalNum % pageSize;
                } else if (lastTotalIndexUp > 2) {
                    this.totalIndex += (upVideosTotalNum % pageSize) + ((lastTotalIndexUp - 2) * pageSize);
                }
                this.currentPageNo = (upVideosTotalNum / pageSize) + 1 - lastTotalIndexUp + 1;
                videos = upVideoListFromBilibili.getData().toArray(new SimpleVideoInfo[0]);
                upVideosTotalNum = upVideoListFromBilibili.getTotalNum();
            }
        }
    }
}
