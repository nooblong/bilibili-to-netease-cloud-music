package github.nooblong.btncm.controller;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import github.nooblong.btncm.dto.ChangePasswordRequest;
import github.nooblong.btncm.dto.ChangeUsernameRequest;
import github.nooblong.btncm.entity.SysUser;
import github.nooblong.btncm.entity.Result;
import github.nooblong.btncm.service.IUserService;
import github.nooblong.btncm.utils.JwtUtil;
import github.nooblong.btncm.utils.PasswordUtil;
import github.nooblong.btncm.vo.UserVo;
import github.nooblong.btncm.vo.UploadDetailVo;
import jakarta.validation.Valid;
import github.nooblong.btncm.enums.UploadStatusTypeEnum;
import github.nooblong.btncm.bilibili.BilibiliCredentialManager;
import github.nooblong.btncm.entity.*;
import github.nooblong.btncm.netmusic.NetMusicClient;
import github.nooblong.btncm.service.AfdOrderService;
import github.nooblong.btncm.service.SubscribeService;
import github.nooblong.btncm.service.UploadDetailService;
import github.nooblong.btncm.service.UserVoicelistService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 系统状态接口
 */
@RestController
@RequestMapping("/sys")
public class SystemController {

    final BilibiliCredentialManager credentialManager;
    final NetMusicClient netMusicClient;
    final UploadDetailService uploadDetailService;
    final IUserService userService;
    final AfdOrderService afdOrderService;
    final SubscribeService subscribeService;
    final UserVoicelistService userVoicelistService;

    public SystemController(BilibiliCredentialManager credentialManager,
                            NetMusicClient netMusicClient,
                            UploadDetailService uploadDetailService,
                            IUserService userService,
                            AfdOrderService afdOrderService,
                            SubscribeService subscribeService,
                            UserVoicelistService userVoicelistService) {
        this.credentialManager = credentialManager;
        this.netMusicClient = netMusicClient;
        this.uploadDetailService = uploadDetailService;
        this.userService = userService;
        this.afdOrderService = afdOrderService;
        this.subscribeService = subscribeService;
        this.userVoicelistService = userVoicelistService;
    }

    @GetMapping("/sysInfo")
    public Result<SysInfo> sysInfo() {
        SysInfo sysInfo = new SysInfo();
        long count = userService
                .lambdaQuery().isNotNull(SysUser::getNetCookies)
                .ne(SysUser::getNetCookies, "").count();
        sysInfo.setLogin163Num((int) count);
        Integer visitTimes = userService.visitTimes();
        sysInfo.setVisitTimes(visitTimes);
        Integer visitToday = userService.visitToday();
        sysInfo.setVisitToday(visitToday);
        Integer visitTodayTimes = userService.visitTodayTimes();
        sysInfo.setVisitTodayTimes(visitTodayTimes);
        List<AfdOrder> orderList = afdOrderService.list(Wrappers.lambdaQuery(AfdOrder.class)
                .isNotNull(AfdOrder::getOutCreateTime));
        sysInfo.setAfdOrders(orderList);
        // 添加上传统计信息
        sysInfo.setTodayUploadNum(uploadDetailService.getTodayUploadNum().intValue());
        sysInfo.setTodayUploadSuccessNum(uploadDetailService.getTodayUploadSuccessNum().intValue());
        sysInfo.setTotalUploadNum(uploadDetailService.getTotalUploadNum().intValue());
        sysInfo.setTodayUploadUserNum(uploadDetailService.getTodayUploadUserNum().intValue());
        sysInfo.setTodayHasNewUploadSubscribe(uploadDetailService.getTodayHasNewUploadSubscribe().intValue());
        sysInfo.setEnabledSubscribeNum(uploadDetailService.getEnabledSubscribeNum().intValue());
        sysInfo.setEnabledSubscribeUserNum(uploadDetailService.getEnabledSubscribeUserNum().intValue());
        try {
            credentialManager.current();
            sysInfo.setBiliLogin(true);
        } catch (Exception e) {
            sysInfo.setBiliLogin(false);
        }

        try {
            SysUser sysUser = JwtUtil.verifierFromContext();
            sysInfo.setLogin(true);
            sysInfo.setExpireTime(sysUser.getExpire());
            sysInfo.setAfdId(StrUtil.isBlank(sysUser.getAfdUserId()) ? "-" : sysUser.getAfdUserId());
            sysInfo.setRemaining(sysUser.getRemaining());
            List<AfdOrder> myOrder =
                    orderList.stream().filter(i -> i.getUserId().equals(sysUser.getId())).toList();
            sysInfo.setMyOrders(myOrder);
        } catch (Exception e) {
            sysInfo.setExpireTime(DateUtil.parse("2000-01-01 00:00:00"));
            sysInfo.setLogin(false);
        }

        return Result.ok("ok", sysInfo);
    }

    @GetMapping("/queueInfo")
    public Result<IPage<UploadDetailVo>> queueInfo(@RequestParam(name = "pageNo") int pageNo,
                                                   @RequestParam(name = "pageSize") int pageSize) {
        LambdaQueryWrapper<UploadDetail> queryWrapper = Wrappers.lambdaQuery(UploadDetail.class)
                .eq(UploadDetail::getUploadStatus, UploadStatusTypeEnum.WAIT.name())
                .orderByDesc(UploadDetail::getPriority)
                .orderByAsc(UploadDetail::getCreateTime);
        LambdaQueryWrapper<UploadDetail> queryWrapper2 = Wrappers.lambdaQuery(UploadDetail.class)
                .eq(UploadDetail::getUploadStatus, UploadStatusTypeEnum.PROCESSING.name())
                .orderByDesc(UploadDetail::getPriority)
                .orderByAsc(UploadDetail::getCreateTime);
        IPage<UploadDetail> page = uploadDetailService.page(new Page<>(pageNo, pageSize), queryWrapper);
        List<UploadDetail> list2 = uploadDetailService.list(queryWrapper2);
        if (!list2.isEmpty()) {
            list2.forEach(i -> {
                i.setUploadName(StrUtil.isNotBlank(i.getUploadName()) ? "处理中: " + i.getUploadName() : null);
                i.setTitle(StrUtil.isNotBlank(i.getTitle()) ? "处理中: " + i.getTitle() : null);
            });
            ArrayList<UploadDetail> uploadDetails = new ArrayList<>(page.getRecords());
            uploadDetails.addAll(0, list2);
            page.setRecords(uploadDetails);
        }
        page.getRecords().forEach(record -> {
            record.setMergeTitle(StrUtil.isNotBlank(record.getUploadName()) ? record.getUploadName() :
                    record.getTitle());
            record.setLog(null);
        });
        Page<UploadDetailVo> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(page.getRecords().stream().map(UploadDetailVo::from).toList());
        return Result.ok("ok", voPage);
    }

    @GetMapping("/log")
    public Result<String> log() {
        SysUser sysUser;
        try {
            sysUser = JwtUtil.verifierFromContext();
            sysUser.setVisitTimes(sysUser.getVisitTimes() + 1);
            if (sysUser.getVisitToday() == 0) {
                sysUser.setVisitToday(1);
            }
            sysUser.setVisitTodayTimes(sysUser.getVisitTodayTimes() + 1);
            Db.updateById(sysUser);
            return Result.ok("ok");
        } catch (Exception ignored) {

        }
        return Result.ok("ok");
    }

    @GetMapping("/generateOrder")
    public Result<String> generateOrder() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        String orderId = afdOrderService.generateOrder(sysUser.getId());
        return Result.ok("success", orderId);
    }

    @GetMapping("/refreshAll")
    public Result<String> refreshAll() {
        JwtUtil.verifierFromContext();
        afdOrderService.updateData();
        afdOrderService.updateUser();
        return Result.ok("ok");
    }

    @GetMapping("/listMyUser")
    public Result<List<UserVo>> listMyUser() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        List<UserVo> res = new ArrayList<>();
        if (sysUser != null) {
            Map<String, String> neteaseCookieMap = userService.getNeteaseCookieMap(sysUser.getId());
            if (neteaseCookieMap != null && neteaseCookieMap.containsKey("MUSIC_A_T")) {
                String musicAT = neteaseCookieMap.get("MUSIC_A_T");
                if (StrUtil.isNotBlank(musicAT)) {
                    List<SysUser> list = userService.lambdaQuery().like(SysUser::getNetCookies, musicAT)
                            .list();
                    for (SysUser user : list) {
                        UserVo vo = new UserVo();
                        vo.setId(user.getId());
                        vo.setExpire(user.getExpire());
                        vo.setUsername(user.getUsername());
                        res.add(vo);
                    }
                }
            }
        }
        return Result.ok("ok", res);
    }

    @GetMapping("/deleteMyUser")
    @Transactional(rollbackFor = Exception.class)
    public Result<String> deleteMyUser() {
        SysUser sysUser = JwtUtil.verifierFromContext();
        userService.removeById(sysUser.getId());
        subscribeService.lambdaUpdate()
                .eq(Subscribe::getUserId, sysUser.getId())
                .set(Subscribe::getEnable, 0);
        List<UserVoicelist> list = userVoicelistService.lambdaQuery()
                .eq(UserVoicelist::getUserId, sysUser.getId()).list();
        userVoicelistService.removeByIds(list.stream().map(UserVoicelist::getId).toList());
        return Result.ok("ok");
    }

    @PostMapping("/changeUsername")
    public Result<String> changeUsername(@Valid @RequestBody ChangeUsernameRequest request) {
        SysUser user = JwtUtil.verifierFromContext();
        Long count = userService.lambdaQuery()
                .eq(SysUser::getUsername, request.getUsername())
                .ne(SysUser::getId, user.getId())
                .count();
        if (count > 0) {
            return Result.fail("用户名已存在");
        }
        user.setUsername(request.getUsername());
        Db.updateById(user);
        return Result.ok("ok");
    }

    @PostMapping("/changePassword")
    public Result<String> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        SysUser user = JwtUtil.verifierFromContext();
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(PasswordUtil.encode(request.getPassword()));
        userService.updateById(update);
        return Result.ok("ok");
    }

}
