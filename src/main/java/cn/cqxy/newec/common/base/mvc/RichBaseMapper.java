package cn.cqxy.newec.common.base.mvc;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

import java.util.Map;


public interface RichBaseMapper<T extends BaseEntity, VO extends Vo>  extends BaseMapper<T> {
    Page<VO> selectPageByQuery(Page<VO> page, @Param("query") Map<String, Object> query, @Param("orderByClause") String orderByClause);
}
