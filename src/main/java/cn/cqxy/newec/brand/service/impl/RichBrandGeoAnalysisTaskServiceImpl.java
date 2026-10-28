package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandGeoAnalysisTask;
import cn.cqxy.newec.brand.mapper.RichBrandGeoAnalysisTaskMapper;
import cn.cqxy.newec.brand.service.RichBrandGeoAnalysisTaskService;
import cn.cqxy.newec.brand.vo.RichBrandGeoAnalysisTaskVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.Serializable;
import java.util.Collection;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.HashMap;
import java.util.Map;

/**
 * 竞品分析任务表(RichBrandGeoAnalysisTask)表服务实现类
 *
 * @author makejava
 * @since 2026-01-07 17:34:22
 */
@Service
public class RichBrandGeoAnalysisTaskServiceImpl extends BaseServiceImpl<RichBrandGeoAnalysisTask, RichBrandGeoAnalysisTaskVo> 
    implements RichBrandGeoAnalysisTaskService {
    
    public RichBrandGeoAnalysisTaskServiceImpl(RichBrandGeoAnalysisTaskMapper  mapper) {
        super(mapper);
    }
    
    
}
