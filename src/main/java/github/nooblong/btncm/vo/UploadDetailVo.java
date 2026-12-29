package github.nooblong.btncm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import github.nooblong.btncm.entity.CidName;
import github.nooblong.btncm.entity.UploadDetail;
import github.nooblong.btncm.enums.MusicStatusEnum;
import github.nooblong.btncm.enums.UploadStatusTypeEnum;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 上传任务对外视图。
 */
@Data
public class UploadDetailVo {

    private Long id;
    private Long subscribeId;
    private String uploadName;
    private Long userId;
    @JsonFormat(pattern = "MM-dd HH:mm", timezone = "GMT+8")
    private Date createTime;
    @JsonFormat(pattern = "MM-dd HH:mm", timezone = "GMT+8")
    private Date updateTime;
    private Double offset;
    private Double beginSec;
    private Double endSec;
    private Integer bitrate;
    private Long voiceId;
    private Long voiceListId;
    private Long privacy;
    private MusicStatusEnum musicStatus;
    private Integer musicRetryTimes;
    private UploadStatusTypeEnum uploadStatus;
    private Integer uploadRetryTimes;
    private String bvid;
    private String cid;
    private String title;
    private Long useVideoCover;
    private Long crack;
    private Long priority;
    private String log;
    private Long instanceId;
    private String voiceListName;
    private String userName;
    private String statusDesc;
    private String mergeTitle;
    private String subscribeName;
    private List<CidName> cidNames;

    public static UploadDetailVo from(UploadDetail entity) {
        if (entity == null) {
            return null;
        }
        UploadDetailVo vo = new UploadDetailVo();
        vo.setId(entity.getId());
        vo.setSubscribeId(entity.getSubscribeId());
        vo.setUploadName(entity.getUploadName());
        vo.setUserId(entity.getUserId());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setOffset(entity.getOffset());
        vo.setBeginSec(entity.getBeginSec());
        vo.setEndSec(entity.getEndSec());
        vo.setBitrate(entity.getBitrate());
        vo.setVoiceId(entity.getVoiceId());
        vo.setVoiceListId(entity.getVoiceListId());
        vo.setPrivacy(entity.getPrivacy());
        vo.setMusicStatus(entity.getMusicStatus());
        vo.setMusicRetryTimes(entity.getMusicRetryTimes());
        vo.setUploadStatus(entity.getUploadStatus());
        vo.setUploadRetryTimes(entity.getUploadRetryTimes());
        vo.setBvid(entity.getBvid());
        vo.setCid(entity.getCid());
        vo.setTitle(entity.getTitle());
        vo.setUseVideoCover(entity.getUseVideoCover());
        vo.setCrack(entity.getCrack());
        vo.setPriority(entity.getPriority());
        vo.setLog(entity.getLog());
        vo.setInstanceId(entity.getInstanceId());
        vo.setVoiceListName(entity.getVoiceListName());
        vo.setUserName(entity.getUserName());
        vo.setStatusDesc(entity.getStatusDesc());
        vo.setMergeTitle(entity.getMergeTitle());
        vo.setSubscribeName(entity.getSubscribeName());
        vo.setCidNames(entity.getCidNames());
        return vo;
    }
}
