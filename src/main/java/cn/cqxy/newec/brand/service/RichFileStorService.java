package cn.cqxy.newec.brand.service;

    
    


import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import com.baomidou.mybatisplus.extension.service.IService;
import java.io.Serializable;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import cn.cqxy.newec.brand.entity.RichFileStor;
import cn.cqxy.newec.brand.vo.RichFileStorVo;
import org.springframework.web.multipart.MultipartFile;

/**
 * 富小易文件存储服务接口
 */
public interface RichFileStorService extends IService  <RichFileStor> {
    Map<String, Object> uploadFileToObs(MultipartFile file, String obsDirPrefix);
    boolean removeById(Long  id);
}

