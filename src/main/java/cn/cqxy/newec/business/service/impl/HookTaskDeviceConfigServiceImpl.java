package cn.cqxy.newec.business.service.impl;

import cn.cqxy.newec.business.dto.KeyWordTaskSummary;
import cn.cqxy.newec.business.dto.ReplyCountDto;
import cn.cqxy.newec.business.dto.TypeUidRequest;
import cn.cqxy.newec.business.entity.ChatScriptLibrary;
import cn.cqxy.newec.business.entity.HookTaskDeviceConfig;
import cn.cqxy.newec.business.entity.UidAppAccountSendRecord;
import cn.cqxy.newec.business.entity.UidDevice;
import cn.cqxy.newec.business.mapper.HighHookMapper;
import cn.cqxy.newec.business.mapper.HookTaskDeviceConfigMapper;
import cn.cqxy.newec.business.mapper.UidDeviceMapper;
import cn.cqxy.newec.business.service.DeviceService;
import cn.cqxy.newec.business.service.HookTaskDeviceConfigService;
import cn.cqxy.newec.business.vo.ChatScriptLibraryVo;
import cn.cqxy.newec.business.vo.DeviceMsgVo;
import cn.cqxy.newec.business.vo.UidDeviceVo;
import cn.cqxy.newec.common.base.page.Pagination;
import cn.cqxy.newec.common.base.page.RequestPage;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.BrandUtils;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class HookTaskDeviceConfigServiceImpl implements HookTaskDeviceConfigService {

    @Resource
    private HookTaskDeviceConfigMapper hookTaskDeviceConfigMapper;
    @Resource
    private UidDeviceMapper uidDeviceMapper;

    @Transactional
    @Override
    public int updateTaskDeviceConfigByDeviceId(String taskId, String deviceId, String status) {
        if (StrUtil.isNotBlank( status) && status.equals("1")){
            LambdaUpdateWrapper<HookTaskDeviceConfig> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(HookTaskDeviceConfig::getTaskId, taskId);
            updateWrapper.eq(HookTaskDeviceConfig::getDeviceId, deviceId);
            return   hookTaskDeviceConfigMapper.delete(updateWrapper);
        } else if (StrUtil.isNotBlank( status) && status.equals("0")) {
            HookTaskDeviceConfig hookTaskDeviceConfig = new HookTaskDeviceConfig();
            hookTaskDeviceConfig.setDeviceId(deviceId);
            hookTaskDeviceConfig.setTaskId(taskId);
            hookTaskDeviceConfig.setStatus(status);
            //加上判断对应的的任务id 和设备id 是否存在
            boolean exists = uidDeviceMapper.exists(new QueryWrapper<UidDevice>().eq("uid", SecurityUtil.getCurrentUserAccount()).eq("device_id", deviceId));
            if (!exists){
                throw new RuntimeException("设备不存在");
            }
            LambdaUpdateWrapper<HookTaskDeviceConfig> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(HookTaskDeviceConfig::getTaskId, taskId);
            updateWrapper.eq(HookTaskDeviceConfig::getDeviceId, deviceId);
            hookTaskDeviceConfigMapper.delete(updateWrapper);
            return  hookTaskDeviceConfigMapper.insert(hookTaskDeviceConfig);
        }
        return 0;
    }
}
