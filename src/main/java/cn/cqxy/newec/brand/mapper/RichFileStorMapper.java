package cn.cqxy.newec.brand.mapper;

    
    


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichFileStor;
import cn.cqxy.newec.brand.bo.RichFileStorQuery;
import cn.cqxy.newec.brand.vo.RichFileStorVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;


/**
 * 富小易文件存储Mapper接口
 */
@Mapper
public interface RichFileStorMapper extends BaseMapper <RichFileStor> {


}

