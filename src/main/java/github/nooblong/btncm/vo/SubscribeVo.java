package github.nooblong.btncm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import github.nooblong.btncm.entity.IdName;
import github.nooblong.btncm.entity.Subscribe;
import github.nooblong.btncm.enums.SubscribeTypeEnum;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 订阅对外视图。列表接口中的日志统一置空，需查看日志时调用日志接口。
 */
@Data
public class SubscribeVo {

    private Long id;
    private String regName;
    private Long userId;
    private Long voiceListId;
    private String upId;
    private String upName;
    private String upImage;
    private String channelIds;
    private List<IdName> channelIdsList;
    private SubscribeTypeEnum type;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date processTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date updateTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date fromTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date toTime;
    private String keyWord;
    private Integer limitSec;
    private Integer minSec;
    private String videoOrder;
    private String remark;
    private Integer enable;
    private Integer crack;
    private Integer useVideoCover;
    private Integer checkPart;
    private Integer priority;
    private String log;
    private Integer lastTotalIndex;
    private Integer bitrate;
    private String typeDesc;
    private String userName;

    public static SubscribeVo from(Subscribe entity) {
        if (entity == null) {
            return null;
        }
        SubscribeVo vo = new SubscribeVo();
        vo.setId(entity.getId());
        vo.setRegName(entity.getRegName());
        vo.setUserId(entity.getUserId());
        vo.setVoiceListId(entity.getVoiceListId());
        vo.setUpId(entity.getUpId());
        vo.setUpName(entity.getUpName());
        vo.setUpImage(entity.getUpImage());
        vo.setChannelIds(entity.getChannelIds());
        vo.setChannelIdsList(entity.getChannelIdsList());
        vo.setType(entity.getType());
        vo.setProcessTime(entity.getProcessTime());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setFromTime(entity.getFromTime());
        vo.setToTime(entity.getToTime());
        vo.setKeyWord(entity.getKeyWord());
        vo.setLimitSec(entity.getLimitSec());
        vo.setMinSec(entity.getMinSec());
        vo.setVideoOrder(entity.getVideoOrder());
        vo.setRemark(entity.getRemark());
        vo.setEnable(entity.getEnable());
        vo.setCrack(entity.getCrack());
        vo.setUseVideoCover(entity.getUseVideoCover());
        vo.setCheckPart(entity.getCheckPart());
        vo.setPriority(entity.getPriority());
        vo.setLog(entity.getLog());
        vo.setLastTotalIndex(entity.getLastTotalIndex());
        vo.setBitrate(entity.getBitrate());
        vo.setTypeDesc(entity.getTypeDesc());
        vo.setUserName(entity.getUserName());
        return vo;
    }
}
