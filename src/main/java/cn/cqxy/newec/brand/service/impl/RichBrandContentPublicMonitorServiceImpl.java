package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.mapper.RichBrandContentPublicDetailsMapper;
import cn.cqxy.newec.brand.mapper.account.RichBrandAccountMapper;
import cn.cqxy.newec.brand.service.RichBrandContentPublicMonitorService;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;

/**
 *  表服务实现类
 */
@Service
public class RichBrandContentPublicMonitorServiceImpl
    implements RichBrandContentPublicMonitorService {

    @Resource
    private RichBrandContentPublicDetailsMapper richBrandContentPublicDetailsMapper;
    @Resource
    private RichBrandAccountMapper richBrandAccountMapper;

    public R<Object> statistics (HashMap<String,Object> params) {
        String platformType = (String) params.get("platformType");
        String time = (String) params.get("time");
        if (platformType == null  ) {
            return R.fail("参数错误");
        }
        if (time.equals("day")) {
            HashMap<String, Object> res = new HashMap<>();
            //作品的相关点赞等数据
            HashMap<String, Object> publicDetailsMap = richBrandContentPublicDetailsMapper.dayGrowthRate(platformType, SecurityUtil.getCurrentUserId());
            //账号粉丝
            HashMap<String, Object> accountMap = richBrandAccountMapper.dayGrowthRate(platformType, SecurityUtil.getCurrentUserId());
            if (publicDetailsMap == null) {
                publicDetailsMap=new HashMap<>();
                publicDetailsMap.put("total_shared", 0);
                publicDetailsMap.put("total_like", 0);
                publicDetailsMap.put("total_comments", 0);
                publicDetailsMap.put("inc_shared", 0);
                publicDetailsMap.put("inc_like", 0);
                publicDetailsMap.put("inc_comments", 0);
                publicDetailsMap.put("shared_growth_rate", 0);
                publicDetailsMap.put("like_growth_rate", 0);
                publicDetailsMap.put("comments_growth_rate", 0);
            }
            if (accountMap == null) {
                accountMap=new HashMap<>();
                accountMap.put("total_fans", 0);
                accountMap.put("inc_fans", 0);
                accountMap.put("fans_growth_rate", 0);
            }
            res.putAll(publicDetailsMap);
            res.putAll(accountMap);
            return R.ok("成功", res);
        }
        LocalDate date = null;
        if (time.equals("week")) {
            date = LocalDate.now().minusWeeks(1);
        } else if (time.equals("month")) {
            date = LocalDate.now().minusMonths(1);
        }
        HashMap<String,Object> res=new HashMap<>();
        //作品的相关点赞等数据
        HashMap<String, Object> publicDetailsMap = richBrandContentPublicDetailsMapper.selectGrowthByDate(platformType, SecurityUtil.getCurrentUserId(), date);
       //账号粉丝相关数据
        HashMap<String, Object> accountMap = richBrandAccountMapper.selectGrowthByDate(platformType, SecurityUtil.getCurrentUserId(), date);
        if (publicDetailsMap == null) {
            publicDetailsMap=new HashMap<>();
            publicDetailsMap.put("total_shared", 0);
            publicDetailsMap.put("total_like", 0);
            publicDetailsMap.put("total_comments", 0);
            publicDetailsMap.put("inc_shared", 0);
            publicDetailsMap.put("inc_like", 0);
            publicDetailsMap.put("inc_comments", 0);
//            publicDetailsMap.put("shared_growth_rate", 0);
//            publicDetailsMap.put("like_growth_rate", 0);
//            publicDetailsMap.put("comments_growth_rate", 0);
        }
        if (accountMap == null) {
            accountMap=new HashMap<>();
            accountMap.put("total_fans", 0);
            accountMap.put("inc_fans", 0);
           // accountMap.put("fans_growth_rate", 0);
        }
        res.putAll(publicDetailsMap);
        res.putAll(accountMap);
        return R.ok("成功",res);

    }

}
