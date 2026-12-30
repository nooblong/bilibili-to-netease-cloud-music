package github.nooblong.btncm.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.baomidou.mybatisplus.extension.toolkit.SimpleQuery;
import github.nooblong.btncm.bilibili.BilibiliVideoService;
import github.nooblong.btncm.bilibili.SimpleVideoInfo;
import github.nooblong.btncm.dto.UploadQueueRequest;
import github.nooblong.btncm.dto.UploadUpdateRequest;
import github.nooblong.btncm.entity.CidName;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.entity.Subscribe;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.entity.UploadDetail;
import github.nooblong.btncm.entity.UserVoicelist;
import github.nooblong.btncm.enums.UploadStatusTypeEnum;
import github.nooblong.btncm.exception.BusinessException;
import github.nooblong.btncm.service.UploadDetailService;
import github.nooblong.btncm.service.UserVoicelistService;
import github.nooblong.btncm.utils.JwtUtil;
import github.nooblong.btncm.vo.UploadDetailVo;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 单曲上传接口
 */
@RestController
@RequestMapping("/upload")
public class UploadDetailController {

    final UploadDetailService uploadDetailService;

    final BilibiliVideoService videoService;

    final UserVoicelistService userVoicelistService;

    public UploadDetailController(UploadDetailService uploadDetailService,
                                  BilibiliVideoService videoService,
                                  UserVoicelistService userVoicelistService) {
        this.uploadDetailService = uploadDetailService;
        this.videoService = videoService;
        this.userVoicelistService = userVoicelistService;
    }

    @GetMapping
    public Result<IPage<UploadDetailVo>> list(@RequestParam(name = "pageNo") int pageNo,
                                              @RequestParam(name = "pageSize") int pageSize,
                                              @RequestParam(name = "column", required = false) String column,
                                              @RequestParam(name = "orderBy", required = false) String orderBy,
                                              @RequestParam(required = false, name = "title") String title,
                                              @RequestParam(required = false, name = "voiceListId") String voiceListId,
                                              @RequestParam(required = false, name = "uploadName") String uploadName,
                                              @RequestParam(required = false, name = "username") String username,
                                              @RequestParam(required = false, name = "status") String status,
                                              @RequestParam(required = false, name = "musicStatus") String musicStatus) {
        // 列表查询允许未登录访问（“下载审核未通过”等工具页无需登录即可查看）
        List<SysUser> users = Db.list(SysUser.class);
        Map<Long, SysUser> longSysUserMap = SimpleQuery.list2Map(users, SysUser::getId, i -> i);
        Map<Long, Subscribe> subscribeMap = new HashMap<>();

        Page<UploadDetailVo> emptyPage = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<UploadDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StrUtil.isNotBlank(title), UploadDetail::getTitle, title);
        wrapper.like(StrUtil.isNotBlank(uploadName), UploadDetail::getUploadName, uploadName);
        if (StrUtil.isNotBlank(username)) {
            LambdaQueryWrapper<SysUser> like = Wrappers.lambdaQuery(SysUser.class).like(SysUser::getUsername, username);
            List<SysUser> list = SimpleQuery.list(like, i -> i);
            if (!list.isEmpty()) {
                wrapper.eq(UploadDetail::getUserId, list.get(0).getId());
            } else {
                return Result.ok("查询成功", emptyPage);
            }
        }
        List<Subscribe> subscribes = Db.list(Wrappers.lambdaQuery(Subscribe.class)
                .select(Subscribe::getUpName, Subscribe::getId));
        if (!subscribes.isEmpty()) {
            subscribeMap = SimpleQuery.list2Map(subscribes, Subscribe::getId, i -> i);
        }

        wrapper.like(StrUtil.isNotBlank(status), UploadDetail::getUploadStatus, status);
        wrapper.like(StrUtil.isNotBlank(musicStatus), UploadDetail::getMusicStatus, musicStatus);
        wrapper.eq(StrUtil.isNotBlank(voiceListId), UploadDetail::getVoiceListId, voiceListId);

        if (StrUtil.isNotBlank(column) && StrUtil.isNotBlank(orderBy)) {
            if (orderBy.equalsIgnoreCase("desc")) {
                if (column.equalsIgnoreCase("createTime")) {
                    wrapper.orderByDesc(UploadDetail::getCreateTime);
                } else if (column.equalsIgnoreCase("updateTime")) {
                    wrapper.orderByDesc(UploadDetail::getUpdateTime);
                }
            } else {
                if (column.equalsIgnoreCase("createTime")) {
                    wrapper.orderByAsc(UploadDetail::getCreateTime);
                } else if (column.equalsIgnoreCase("updateTime")) {
                    wrapper.orderByAsc(UploadDetail::getUpdateTime);
                }
            }
        } else {
            wrapper.orderByDesc(UploadDetail::getId);
        }

        IPage<UploadDetail> page = uploadDetailService.page(new Page<>(pageNo, pageSize), wrapper);
        Page<UploadDetailVo> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<UploadDetailVo> records = new ArrayList<>();
        for (UploadDetail record : page.getRecords()) {
            SysUser owner = longSysUserMap.get(record.getUserId());
            record.setUserName(owner == null ? "" : owner.getUsername());
            record.setStatusDesc(record.getUploadStatus() == null ? "" : record.getUploadStatus().getDesc());
            record.setMergeTitle(StrUtil.isNotBlank(record.getUploadName()) ? record.getUploadName() :
                    record.getTitle());
            Subscribe subscribe = subscribeMap.get(record.getSubscribeId());
            record.setSubscribeName(subscribe == null ? "单曲上传" : subscribe.getUpName());
            record.setLog("");
            records.add(UploadDetailVo.from(record));
        }
        voPage.setRecords(records);
        return Result.ok("查询成功", voPage);
    }

    @PostMapping
    public Result<String> addQueue(@RequestBody UploadQueueRequest request) {
        SysUser user = JwtUtil.verifierFromContext();
        Long userId = user.getId();
        boolean isAdmin = user.getIsAdmin() != null && user.getIsAdmin() == 1;
        List<UserVoicelist> userVoicelistList = userVoicelistService.lambdaQuery()
                .eq(UserVoicelist::getUserId, userId)
                .list();
        Map<Long, UserVoicelist> userVoicelistMap = new HashMap<>();
        for (UserVoicelist item : userVoicelistList) {
            userVoicelistMap.put(item.getVoicelistId(), item);
        }
        List<CidName> cidNames = request.getCidNames();
        if (cidNames == null || cidNames.isEmpty()) {
            throw new BusinessException("没有分p信息");
        }
        if (StrUtil.isBlank(request.getBvid())) {
            throw new BusinessException("bvid为空");
        }
        if (request.getVoiceListId() == null || request.getVoiceListId() == 0) {
            throw new BusinessException("voiceListId为空");
        }
        if (!userVoicelistMap.containsKey(request.getVoiceListId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权操作该播客");
        }
        SimpleVideoInfo simpleVideoInfo = videoService.getSimpleVideoInfoByBvidOrUrl(request.getBvid());
        for (CidName cidName : cidNames) {
            UploadDetail uploadDetail = new UploadDetail();
            uploadDetail.setBvid(simpleVideoInfo.getBvid());
            uploadDetail.setCid(cidName.getCid());
            uploadDetail.setVoiceListId(request.getVoiceListId());
            uploadDetail.setUseVideoCover(request.getUseVideoCover());
            uploadDetail.setBeginSec(request.getBeginSec());
            uploadDetail.setEndSec(request.getEndSec());
            uploadDetail.setOffset(request.getOffset());
            uploadDetail.setUploadName(cidName.getName());
            uploadDetail.setPrivacy(request.getPrivacy());
            uploadDetail.setPriority(isAdmin ? 200L : 10L);
            uploadDetail.setBitrate(request.getBitrate());
            uploadDetail.setUserId(userId);
            uploadDetail.setCrack(request.getCrack() == null ? 0L : request.getCrack());
            Db.save(uploadDetail);
        }
        return Result.ok("添加队列成功");
    }

    @PutMapping
    public Result<UploadDetailVo> update(@RequestBody UploadUpdateRequest request) {
        SysUser user = JwtUtil.verifierFromContext();
        if (request.getId() == null) {
            throw new BusinessException("id不能为空");
        }
        UploadDetail byId = uploadDetailService.getById(request.getId());
        requireOwner(user, byId);
        if (request.getUploadName() != null) {
            byId.setUploadName(request.getUploadName());
        }
        if (request.getTitle() != null) {
            byId.setTitle(request.getTitle());
        }
        if (request.getPriority() != null) {
            byId.setPriority(request.getPriority());
        }
        if (request.getBitrate() != null) {
            byId.setBitrate(request.getBitrate());
        }
        if (request.getPrivacy() != null) {
            byId.setPrivacy(request.getPrivacy());
        }
        if (request.getUseVideoCover() != null) {
            byId.setUseVideoCover(request.getUseVideoCover());
        }
        if (request.getBeginSec() != null) {
            byId.setBeginSec(request.getBeginSec());
        }
        if (request.getEndSec() != null) {
            byId.setEndSec(request.getEndSec());
        }
        if (request.getOffset() != null) {
            byId.setOffset(request.getOffset());
        }
        uploadDetailService.updateById(byId);
        return Result.ok("ok", UploadDetailVo.from(byId));
    }

    @GetMapping("/listVoicelist")
    public Result<IPage<UserVoicelist>> listVoicelist(@RequestParam(name = "username", required = false) String username,
                                                      @RequestParam(name = "pageNo", defaultValue = "1", required = false) Integer pageNo,
                                                      @RequestParam(name = "pageSize", defaultValue = "10", required = false) Integer pageSize) {
        JwtUtil.verifierFromContext();
        List<SysUser> userList = Db.list(Wrappers.lambdaQuery(SysUser.class)
                .eq(username != null, SysUser::getUsername, username));
        if (userList.isEmpty()) {
            return Result.ok("ok", new Page<>());
        }
        IPage<UserVoicelist> page = Db.page(new Page<>(pageNo, pageSize),
                Wrappers.lambdaQuery(UserVoicelist.class)
                        .in(UserVoicelist::getUserId, userList.stream().map(SysUser::getId).toList())
                        .orderByDesc(UserVoicelist::getVoicelistId));
        for (UserVoicelist userVoicelist : page.getRecords()) {
            long count = Db.count(Wrappers.lambdaQuery(UploadDetail.class)
                    .eq(UploadDetail::getVoiceListId, userVoicelist.getVoicelistId()));
            userVoicelist.setUploadCount((int) count);
            long count2 = Db.count(Wrappers.lambdaQuery(Subscribe.class)
                    .eq(Subscribe::getVoiceListId, userVoicelist.getVoicelistId()));
            userVoicelist.setSubscribeNum((int) count2);
        }
        return Result.ok("ok", page);
    }

    @GetMapping("/refreshVoiceList")
    public Result<String> refreshVoiceList() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        userVoicelistService.syncUserVoicelist(sysUser.getId());
        return Result.ok("ok");
    }

    @GetMapping("/getById")
    public Result<UploadDetailVo> get(@RequestParam(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        UploadDetail byId = uploadDetailService.getById(id);
        requireOwner(user, byId);
        return Result.ok("ok", UploadDetailVo.from(byId));
    }

    @GetMapping("/delete")
    public Result<Boolean> delete(@RequestParam(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        UploadDetail byId = uploadDetailService.getById(id);
        requireOwner(user, byId);
        uploadDetailService.removeById(id);
        return Result.ok("ok");
    }

    @GetMapping("/restartJob")
    public Result<String> restartJob(@RequestParam(name = "id") Long id) {
        SysUser sysUser = JwtUtil.verifierFromContext();
        UploadDetail byId = uploadDetailService.getById(id);
        requireOwner(sysUser, byId);
        byId.setUploadRetryTimes(0);
        byId.setMusicRetryTimes(0);
        byId.setLog("");
        byId.setUploadStatus(UploadStatusTypeEnum.WAIT);
        uploadDetailService.updateById(byId);
        return Result.ok("ok");
    }

    @GetMapping("/delAllWait")
    public Result<String> delAllWait(@RequestParam(name = "voicelistId", required = false) Long voiceListId) {
        SysUser sysUser = JwtUtil.verifierFromContext();
        uploadDetailService.remove(Wrappers.<UploadDetail>lambdaQuery()
                .eq(UploadDetail::getUserId, sysUser.getId())
                .eq(voiceListId != null, UploadDetail::getVoiceListId, voiceListId)
                .eq(UploadDetail::getUploadStatus, UploadStatusTypeEnum.WAIT));
        return Result.ok("ok");
    }

    @GetMapping("/getLog")
    public Result<String> getLog(@RequestParam(name = "id") Long id) {
        SysUser user = JwtUtil.verifierFromContext();
        UploadDetail byId = uploadDetailService.getById(id);
        requireOwner(user, byId);
        return Result.ok("ok", byId.getLog());
    }

    private void requireOwner(SysUser user, UploadDetail uploadDetail) {
        if (uploadDetail == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "上传任务不存在");
        }
        boolean admin = user != null && user.getIsAdmin() != null && user.getIsAdmin() == 1;
        if (!admin && !Objects.equals(uploadDetail.getUserId(), user.getId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权访问该上传任务");
        }
    }
}
