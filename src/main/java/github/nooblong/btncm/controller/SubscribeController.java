package github.nooblong.btncm.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.baomidou.mybatisplus.extension.toolkit.SimpleQuery;
import com.fasterxml.jackson.databind.JsonNode;
import github.nooblong.btncm.bilibili.BilibiliFullVideo;
import github.nooblong.btncm.bilibili.BilibiliUserService;
import github.nooblong.btncm.bilibili.BilibiliVideoService;
import github.nooblong.btncm.bilibili.FavoriteIterator;
import github.nooblong.btncm.bilibili.SimpleVideoInfo;
import github.nooblong.btncm.bilibili.UpIterator;
import github.nooblong.btncm.dto.SubscribeRequest;
import github.nooblong.btncm.entity.IdName;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.entity.Subscribe;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.entity.UploadDetail;
import github.nooblong.btncm.entity.UserVoicelist;
import github.nooblong.btncm.enums.SubscribeTypeEnum;
import github.nooblong.btncm.enums.UserVideoOrderEnum;
import github.nooblong.btncm.enums.VideoOrderEnum;
import github.nooblong.btncm.exception.AuthException;
import github.nooblong.btncm.exception.BusinessException;
import github.nooblong.btncm.job.UploadJob;
import github.nooblong.btncm.service.SubscribeService;
import github.nooblong.btncm.service.UploadDetailService;
import github.nooblong.btncm.service.UserVoicelistService;
import github.nooblong.btncm.utils.CommonUtil;
import github.nooblong.btncm.utils.JwtUtil;
import github.nooblong.btncm.vo.SubscribeVo;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 订阅接口
 */
@RestController
@RequestMapping("/subscribe")
public class SubscribeController {

    final BilibiliVideoService videoService;
    final BilibiliUserService userService;
    final UploadDetailService uploadDetailService;
    final SubscribeService subscribeService;
    final UserVoicelistService userVoicelistService;

    public SubscribeController(BilibiliVideoService videoService,
                               BilibiliUserService userService,
                               UploadDetailService uploadDetailService,
                               SubscribeService subscribeService,
                               UserVoicelistService userVoicelistService) {
        this.videoService = videoService;
        this.userService = userService;
        this.uploadDetailService = uploadDetailService;
        this.subscribeService = subscribeService;
        this.userVoicelistService = userVoicelistService;
    }

    @GetMapping
    public Result<IPage<SubscribeVo>> list(@RequestParam(name = "pageNo") int pageNo,
                                           @RequestParam(name = "pageSize") int pageSize,
                                           @RequestParam(name = "column", required = false) String column,
                                           @RequestParam(name = "orderBy", required = false) String orderBy,
                                           @RequestParam(name = "username", required = false) String username,
                                           @RequestParam(name = "status", required = false) Integer status,
                                           @RequestParam(name = "voiceListId", required = false) Long voiceListId) {
        JwtUtil.verifierFromContext();
        List<SysUser> users = Db.list(SysUser.class);
        Map<Long, SysUser> longSysUserMap = SimpleQuery.list2Map(users, SysUser::getId, i -> i);

        Long selectUserId = null;
        if (StrUtil.isNotBlank(username)) {
            List<SysUser> selectUser = Db.list(Wrappers.lambdaQuery(SysUser.class).eq(SysUser::getUsername, username));
            if (selectUser.isEmpty()) {
                return Result.ok("ok", new Page<>(pageNo, pageSize));
            }
            selectUserId = selectUser.get(0).getId();
        }

        LambdaQueryWrapper<Subscribe> wrapper = Wrappers.lambdaQuery(Subscribe.class)
                .eq(selectUserId != null, Subscribe::getUserId, selectUserId)
                .eq(voiceListId != null, Subscribe::getVoiceListId, voiceListId)
                .eq(status != null, Subscribe::getEnable, status);

        if (StrUtil.isNotBlank(column) && StrUtil.isNotBlank(orderBy)) {
            if (orderBy.equalsIgnoreCase("desc")) {
                if (column.equalsIgnoreCase("updateTime")) {
                    wrapper.orderByDesc(Subscribe::getUpdateTime);
                }
            } else {
                if (column.equalsIgnoreCase("updateTime")) {
                    wrapper.orderByAsc(Subscribe::getUpdateTime);
                }
            }
        } else {
            wrapper.orderByDesc(Subscribe::getUpdateTime);
        }

        IPage<Subscribe> rawPage = Db.page(new Page<>(pageNo, pageSize), wrapper);
        Page<SubscribeVo> voPage = new Page<>(rawPage.getCurrent(), rawPage.getSize(), rawPage.getTotal());
        List<SubscribeVo> records = new ArrayList<>();
        for (Subscribe subscribe : rawPage.getRecords()) {
            subscribe.setTypeDesc(subscribe.getType() == null ? "" : subscribe.getType().getDesc());
            SysUser owner = longSysUserMap.get(subscribe.getUserId());
            subscribe.setUserName(owner == null ? "" : owner.getUsername());
            subscribe.setLog("");
            records.add(SubscribeVo.from(subscribe));
        }
        voPage.setRecords(records);
        return Result.ok("ok", voPage);
    }

    @PutMapping("/{id}")
    public Result<SubscribeVo> edit(@RequestBody SubscribeRequest request, @PathVariable(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        Subscribe byId = Db.getById(id, Subscribe.class);
        requireOwner(user, byId);
        if (request.getVoiceListId() != null) {
            requireVoicelistOwner(user, request.getVoiceListId());
        }
        Subscribe update = new Subscribe();
        update.setId(id);
        update.setUpId(request.getUpId());
        update.setUpName(request.getUpName());
        update.setType(request.getType());
        update.setRegName(request.getRegName());
        update.setVoiceListId(request.getVoiceListId());
        update.setChannelIds(request.getChannelIds());
        update.setProcessTime(request.getProcessTime());
        update.setFromTime(request.getFromTime());
        update.setToTime(request.getToTime());
        update.setKeyWord(request.getKeyWord());
        update.setMinSec(request.getMinSec());
        update.setLimitSec(request.getLimitSec());
        update.setVideoOrder(request.getVideoOrder());
        update.setRemark(request.getRemark());
        update.setEnable(request.getEnable());
        update.setUseVideoCover(request.getUseVideoCover());
        update.setCheckPart(request.getCheckPart());
        update.setPriority(request.getPriority());
        update.setBitrate(request.getBitrate());
        Db.updateById(update);
        return Result.ok("ok", SubscribeVo.from(Db.getById(id, Subscribe.class)));
    }

    @PostMapping
    public Result<SubscribeVo> add(@RequestBody SubscribeRequest request) {
        SysUser user = JwtUtil.verifierFromContext();
        Long voiceListId = request.getVoiceListId();
        if (voiceListId == null) {
            throw new BusinessException("voiceListId不能为空");
        }
        requireVoicelistOwner(user, voiceListId);
        if (StrUtil.isBlank(request.getUpId())) {
            throw new BusinessException("UP主ID不能为空");
        }
        Subscribe subscribe = new Subscribe();
        subscribe.setUserId(user.getId());
        subscribe.setVoiceListId(voiceListId);
        subscribe.setUpId(request.getUpId());
        subscribe.setType(request.getType());
        subscribe.setRegName(request.getRegName());
        subscribe.setProcessTime(request.getProcessTime());
        subscribe.setFromTime(request.getFromTime());
        subscribe.setToTime(request.getToTime());
        subscribe.setKeyWord(request.getKeyWord());
        subscribe.setMinSec(request.getMinSec());
        subscribe.setLimitSec(request.getLimitSec());
        subscribe.setVideoOrder(request.getVideoOrder());
        subscribe.setRemark(request.getRemark());
        subscribe.setEnable(request.getEnable());
        subscribe.setUseVideoCover(request.getUseVideoCover());
        subscribe.setCheckPart(request.getCheckPart());
        subscribe.setPriority(request.getPriority());
        subscribe.setBitrate(request.getBitrate());
        subscribe.setChannelIds(request.getChannelIds());
        List<IdName> channelIdsList = request.getChannelIdsList();
        if (channelIdsList != null && !channelIdsList.isEmpty()) {
            List<String> sList = new ArrayList<>();
            channelIdsList.forEach(channelId -> sList.add(channelId.getId()));
            subscribe.setChannelIds(CommonUtil.toCommaSeparatedString(sList));
        }
        JsonNode userInfo = userService.getUserInfo(subscribe.getUpId());
        subscribe.setUpImage(userInfo.get("data").get("face").asText());
        subscribe.setUpName(userInfo.get("data").get("name").asText());
        if (channelIdsList != null && !channelIdsList.isEmpty()) {
            List<String> sList = new ArrayList<>();
            channelIdsList.forEach(channelId -> sList.add(channelId.getName()));
            String commaSeparatedString = CommonUtil.toCommaSeparatedString(sList);
            subscribe.setUpName(subscribe.getUpName() + "(" + commaSeparatedString + ")");
        }
        Db.save(subscribe);
        return Result.ok("ok", SubscribeVo.from(subscribe));
    }

    @DeleteMapping("{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<SubscribeVo> delete(@PathVariable(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        Subscribe byId = Db.getById(id, Subscribe.class);
        requireOwner(user, byId);
        Db.removeById(byId);
        Db.remove(Wrappers.lambdaQuery(UploadDetail.class)
                .eq(UploadDetail::getSubscribeId, byId.getId())
                .eq(UploadDetail::getUploadStatus, "WAIT"));
        return Result.ok("ok", SubscribeVo.from(byId));
    }

    @GetMapping("/{id}")
    public Result<SubscribeVo> subscribeList(@PathVariable(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        Subscribe byId = Db.getById(id, Subscribe.class);
        requireOwner(user, byId);
        return Result.ok("ok", SubscribeVo.from(byId));
    }

    @GetMapping("/checkMyUpJob")
    public Result<String> checkMyUpJob(@RequestParam("voicelistId") Long voiceListId) {
        SysUser sysUser = JwtUtil.verifierFromContext();
        subscribeService.checkAndSave(sysUser.getId(), voiceListId);
        return Result.ok("ok");
    }

    @GetMapping("/test")
    public Result<List<String>> test(@RequestParam("subscribeId") Long subscribeId) {
        SysUser user = JwtUtil.verifierFromContext();
        int times = 10;
        Subscribe subscribe = Db.getById(subscribeId, Subscribe.class);
        requireOwner(user, subscribe);
        List<UploadDetail> uploadDetails = new ArrayList<>();
        List<String> result = new ArrayList<>();
        if (subscribe.getType() == SubscribeTypeEnum.UP) {
            UpIterator upIterator = new UpIterator(videoService, userService,
                    subscribe.getUpId(), subscribe.getKeyWord(),
                    subscribe.getLimitSec(), subscribe.getMinSec(), VideoOrderEnum.valueOf(subscribe.getVideoOrder()),
                    UserVideoOrderEnum.PUBDATE, subscribe.getCheckPart() == 1,
                    subscribe.getLastTotalIndex(), subscribe.getChannelIds(), new AtomicInteger(-1));
            uploadDetails = subscribeService.testProcess(subscribe, upIterator, times);
        }
        if (subscribe.getType() == SubscribeTypeEnum.FAVORITE) {
            String favIds = subscribe.getChannelIds();
            List<String> favIdList = CommonUtil.toList(favIds);
            for (String favId : favIdList) {
                FavoriteIterator favIterator = new FavoriteIterator(favId, videoService, userService,
                        subscribe.getLimitSec(), subscribe.getMinSec(), subscribe.getCheckPart() == 1);
                List<UploadDetail> partDetails = subscribeService.testProcess(subscribe, favIterator, times);
                uploadDetails.addAll(partDetails);
            }
        }
        for (UploadDetail uploadDetail : uploadDetails) {
            SimpleVideoInfo video = new SimpleVideoInfo();
            video.setBvid(uploadDetail.getBvid());
            video.setCid(uploadDetail.getCid());
            BilibiliFullVideo fullVideo = videoService.getFullVideoBySimpleVideo(video);
            String regName = subscribe.getRegName();
            String s = UploadJob.handleUploadName(regName, uploadDetail, fullVideo);
            result.add(s);
        }
        return Result.ok("ok", result);
    }

    @GetMapping("/getLog")
    public Result<String> getLog(@RequestParam(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        Subscribe byId = subscribeService.getById(id);
        requireOwner(user, byId);
        return Result.ok("ok", byId.getLog());
    }

    private void requireVoicelistOwner(SysUser user, Long voiceListId) {
        List<UserVoicelist> list = userVoicelistService.lambdaQuery()
                .eq(UserVoicelist::getUserId, user.getId())
                .eq(UserVoicelist::getVoicelistId, voiceListId).list();
        if (list.isEmpty()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权操作该播客");
        }
    }

    private void requireOwner(SysUser user, Subscribe subscribe) {
        if (user == null) {
            throw new AuthException();
        }
        if (subscribe == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "订阅不存在");
        }
        if (isAdmin(user)) {
            return;
        }
        if (!Objects.equals(subscribe.getUserId(), user.getId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权访问该订阅");
        }
    }

    static boolean isAdmin(SysUser user) {
        return user != null && user.getIsAdmin() != null && user.getIsAdmin() == 1;
    }
}
