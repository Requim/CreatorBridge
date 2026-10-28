package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.mapper.RichBrandContentPublicDetailsMapper;
import cn.cqxy.newec.brand.mapper.account.RichBrandAccountMapper;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicDetailsVo;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestBody;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * (RichBrandContentPublicDetails)表服务实现类
 *
 * @author makejava
 * @since 2026-01-05 20:37:07
 */
@Service
public class RichBrandContentPublicDetailsServiceImpl extends BaseServiceImpl<RichBrandContentPublicDetails, RichBrandContentPublicDetailsVo> 
    implements RichBrandContentPublicDetailsService {

    @Resource
    private RichBrandContentPublicDetailsMapper richBrandContentPublicDetailsMapper;
    @Resource
    private RichBrandAccountMapper richBrandAccountMapper;

    public RichBrandContentPublicDetailsServiceImpl(RichBrandContentPublicDetailsMapper  mapper) {
        super(mapper);
        Set<String> allowedFields = new HashSet<>();
        allowedFields.add("t.heat");
        this.addAllowedFields(allowedFields);
    }

    public RichBrandContentPublicDetailsVo getInfoById(Serializable id){
       return richBrandContentPublicDetailsMapper.getInfoById( id);
    }



    public void batchUpdateByPlatformContentIdWithBatch(List<RichBrandContentPublicDetails> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        int BATCH_SIZE=500;
        // 分批执行更新
        for (int i = 0; i < list.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, list.size());
            List<RichBrandContentPublicDetails> batchList = list.subList(i, end);
            // 调用Mapper的批量更新方法
            richBrandContentPublicDetailsMapper.batchUpdateByPlatformContentId(batchList);
        }
    }

    public List<HashMap<String, Object>> selectWithAccountCookie(List<String> platformContentIds, String platformType){
        return richBrandContentPublicDetailsMapper.selectWithAccountCookie(  platformContentIds,platformType);
    }

}
