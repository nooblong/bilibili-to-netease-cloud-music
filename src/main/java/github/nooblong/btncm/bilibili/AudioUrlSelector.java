package github.nooblong.btncm.bilibili;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import github.nooblong.btncm.enums.AudioQualityEnum;
import github.nooblong.btncm.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * 从 B 站 DASH 音频列表中选择最佳音质的音频节点。
 */
@Slf4j
public final class AudioUrlSelector {

    private AudioUrlSelector() {
    }

    public static List<JsonNode> selectBestAudios(ArrayNode audios) {
        if (audios == null) {
            throw new BusinessException("获取不到下载链接1");
        }
        int max = 0;
        boolean hasHiRes = false;
        for (JsonNode audio : audios) {
            int id = audio.path("id").asInt();
            if (id > max) {
                max = id;
            }
            if (id == AudioQualityEnum.HI_RES.getCode()) {
                hasHiRes = true;
            }
        }
        log.info("当前视频是否存在hi-res: {}", hasHiRes);
        if (max == 0) {
            throw new BusinessException("获取不到下载链接1");
        }
        List<JsonNode> selected = new ArrayList<>();
        for (JsonNode audio : audios) {
            int id = audio.path("id").asInt();
            if (hasHiRes ? id == AudioQualityEnum.HI_RES.getCode() : id == max) {
                selected.add(audio);
            }
        }
        return selected;
    }
}
