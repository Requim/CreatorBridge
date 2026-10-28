package cn.cqxy.newec.brand.service;

    
    


import cn.cqxy.newec.brand.dto.BatchUploadResult;
import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import cn.cqxy.newec.brand.vo.RichBrandMaterialLibVo;
import cn.cqxy.newec.common.base.mvc.BaseService;
import org.springframework.web.multipart.MultipartFile;

import java.io.Serializable;

/**
 * 素材库服务接口
 */
public interface RichBrandMaterialLibService extends BaseService<RichBrandMaterialLib,RichBrandMaterialLibVo> {
    RichBrandMaterialLib uploadFileToObs(MultipartFile file,String LibType);
    BatchUploadResult batchUploadFilesToObs(MultipartFile[] files, String libType);
    boolean removeById(Serializable id);
}

