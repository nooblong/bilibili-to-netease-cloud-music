package github.nooblong.btncm.dto;

import lombok.Data;

/**
 * 修改上传任务时允许提交的可编辑字段。
 */
@Data
public class UploadUpdateRequest {

    private Long id;
    private String uploadName;
    private String title;
    private Long priority;
    private Integer bitrate;
    private Long privacy;
    private Long useVideoCover;
    private Double beginSec;
    private Double endSec;
    private Double offset;
}
