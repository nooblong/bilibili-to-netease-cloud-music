package github.nooblong.btncm.dto;

import github.nooblong.btncm.entity.CidName;
import lombok.Data;

import java.util.List;

/**
 * 创建单曲上传任务时允许提交的字段白名单。
 */
@Data
public class UploadQueueRequest {

    private String bvid;
    private List<CidName> cidNames;
    private Long voiceListId;
    private Long useVideoCover;
    private Double beginSec;
    private Double endSec;
    private Double offset;
    private Long privacy;
    private Integer bitrate;
    private Long crack;
}
