package cn.cqxy.newec.common.base.mvc;

import com.baomidou.mybatisplus.extension.service.IService;

import java.util.Map;
import java.util.TreeMap;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/10/16 17:49
 * @description: TODO
 */
public interface BaseService<T extends BaseEntity,VO extends Vo> extends IService<T> {
    Map<String, Object> pageByQuery(int pageNum, int pageSize, Map<String,Object> query, TreeMap<String, String> sorter );
}
