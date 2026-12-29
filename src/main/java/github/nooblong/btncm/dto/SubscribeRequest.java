package github.nooblong.btncm.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import github.nooblong.btncm.entity.IdName;
import github.nooblong.btncm.enums.SubscribeTypeEnum;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 创建/编辑订阅时允许提交的字段白名单。
 */
@Data
public class SubscribeRequest {

    private String upId;
    private String upName;
    private SubscribeTypeEnum type;
    private String regName;
    private Long voiceListId;
    private String channelIds;
    private List<IdName> channelIdsList;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date processTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date fromTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date toTime;
    private String keyWord;
    private Integer minSec;
    private Integer limitSec;
    private String videoOrder;
    private String remark;
    private Integer enable;
    private Integer useVideoCover;
    private Integer checkPart;
    private Integer priority;
    private Integer bitrate;
}
