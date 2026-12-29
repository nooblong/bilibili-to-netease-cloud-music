package github.nooblong.btncm.bilibili;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import github.nooblong.btncm.bilibiliapi.BilibiliApiClient;
import github.nooblong.btncm.bilibiliapi.Credential;
import github.nooblong.btncm.enums.UserVideoOrderEnum;
import github.nooblong.btncm.exception.BusinessException;
import github.nooblong.btncm.utils.CommonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * B 站用户、投稿、合集、收藏夹、表情等数据查询能力。
 */
@Slf4j
@Service
public class BilibiliUserService {

    private final BilibiliApiClient apiClient;
    private final BilibiliCredentialManager credentialManager;

    public BilibiliUserService(BilibiliApiClient apiClient, BilibiliCredentialManager credentialManager) {
        this.apiClient = apiClient;
        this.credentialManager = credentialManager;
    }

    private ObjectNode wrap(JsonNode data) {
        return apiClient.getApi().wrapResult(data);
    }

    /**
     * 获取用户收藏夹列表
     */
    public JsonNode getUserFavoriteList(String uid) {
        JsonNode response = wrap(apiClient.favoriteList().getVideoFavoriteList(uid, credentialManager.current()));
        if (response == null || response.path("code").asInt() == -1) {
            throw new BusinessException("获取用户收藏列表失败");
        }
        return response;
    }

    /**
     * 获取收藏夹内视频
     */
    public IteratorCollectionTotal getFavoriteVideos(String mediaId, int page) {
        JsonNode response = wrap(apiClient.favoriteList().getVideoFavoriteListContent(mediaId, page,
                credentialManager.currentOrAnonymous()));
        if (response == null || !response.path("data").has("medias")) {
            throw new BusinessException("获取收藏夹视频失败");
        }
        return new IteratorCollectionTotal().setData((ArrayNode) response.get("data").get("medias"))
                .setTotalNum(response.get("data").get("has_more").asBoolean() ? 1 : 0);
    }

    /**
     * 获取 up 主投稿
     */
    public IteratorCollectionTotal getUpVideos(String upId, int ps, int pn, UserVideoOrderEnum userVideoOrder,
                                               String keyWord) {
        Credential credential = credentialManager.currentOrAnonymous();
        JsonNode response;
        try {
            response = wrap(apiClient.user().getVideos(upId, ps, pn, userVideoOrder.getValue(),
                    StrUtil.isEmpty(keyWord) ? null : keyWord, credential));
        } catch (Exception e) {
            log.warn("获取UP投稿失败，尝试不带凭据重试: {}", e.getMessage());
            response = wrap(apiClient.user().getVideos(upId, ps, pn, userVideoOrder.getValue(),
                    StrUtil.isEmpty(keyWord) ? null : keyWord, new Credential()));
        }
        if (response == null) {
            throw new BusinessException("获取Up视频返回为空");
        }
        if (response.path("code").asInt() != 0) {
            throw new BusinessException("获取Up视频失败");
        }
        return new IteratorCollectionTotal()
                .setData((ArrayNode) response.get("data").get("list").get("vlist"))
                .setTotalNum(response.get("data").get("page").get("count").asInt());
    }

    /**
     * 获取 up 主合集列表
     */
    public JsonNode getUpChannels(String upId) {
        JsonNode response = wrap(apiClient.user().getChannels(upId, credentialManager.currentOrAnonymous()));
        if (response == null) {
            throw new BusinessException("获取Up合集列表失败");
        }
        if (response.path("code").asInt() == -1) {
            throw new BusinessException("获取Up合集失败");
        }
        return response;
    }

    /**
     * 获取用户信息
     */
    public JsonNode getUserInfo(String upId) {
        Credential credential = credentialManager.currentOrAnonymous();
        JsonNode response;
        try {
            response = wrap(apiClient.user().getUserInfo(upId, credential));
        } catch (Exception e) {
            response = null;
        }
        if (response == null || response.path("code").asInt() == -1) {
            response = wrap(apiClient.user().getUserInfo(upId, new Credential()));
        }
        if (response == null) {
            throw new BusinessException("获取Up信息失败");
        }
        if (response.path("code").asInt() == -1) {
            throw new BusinessException("获取Up信息失败");
        }
        return response;
    }

    /**
     * 获取 up 主视频列表并解析为 SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getUpVideoListFromBilibili(String upId, int ps, int pn,
                                                                                   UserVideoOrderEnum userVideoOrder,
                                                                                   String keyWord) {
        IteratorCollectionTotal collectionTotal = getUpVideos(upId, ps, pn, userVideoOrder, keyWord);
        List<SimpleVideoInfo> data = new ArrayList<>();
        collectionTotal.getData().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(CommonUtil.parseStrTime(jsonNode.get("length").asText()))
                    .setBvid(jsonNode.get("bvid").asText())
                    .setCreateTime(jsonNode.get("created").asLong())
                    .setTitle(jsonNode.get("title").asText());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(collectionTotal.getTotalNum());
        return result;
    }

    /**
     * 根据收藏夹 id 获取视频列表并封装为 SimpleVideoInfo
     */
    public IteratorCollectionTotalList<SimpleVideoInfo> getFavoriteVideoListFromBilibili(String favoriteId, int page) {
        IteratorCollectionTotal favoriteVideos = getFavoriteVideos(favoriteId, page);
        List<SimpleVideoInfo> data = new ArrayList<>();
        favoriteVideos.getData().forEach(jsonNode -> {
            SimpleVideoInfo simpleVideoInfo = new SimpleVideoInfo()
                    .setDuration(jsonNode.get("duration").asInt())
                    .setBvid(jsonNode.get("bvid").asText())
                    .setCreateTime(jsonNode.get("fav_time").asLong())
                    .setTitle(jsonNode.get("title").asText());
            data.add(simpleVideoInfo);
        });
        IteratorCollectionTotalList<SimpleVideoInfo> result = new IteratorCollectionTotalList<>();
        result.setData(data).setTotalNum(favoriteVideos.getTotalNum());
        return result;
    }

    /**
     * 获取 b 站所有表情列表
     */
    public JsonNode getAllEmoji() {
        JsonNode data = apiClient.emoji().getAllEmoji(credentialManager.current());
        if (data == null) {
            throw new BusinessException("获取emoji信息失败");
        }
        return data;
    }

    /**
     * 获取 b 站表情详情
     */
    public JsonNode getEmojiDetail(String emojiId) {
        JsonNode data = apiClient.emoji().getEmojiDetail(emojiId);
        if (data == null) {
            throw new BusinessException("获取emojiDetail信息失败");
        }
        return data;
    }
}
