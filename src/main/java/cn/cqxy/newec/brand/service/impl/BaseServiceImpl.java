package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.common.base.mvc.BaseEntity;
import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import cn.cqxy.newec.common.base.mvc.BaseService;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.cqxy.newec.common.base.mvc.Vo;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.beans.BeanUtils;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/10/16 17:50
 * @description: TODO
 */
public abstract class BaseServiceImpl<T extends BaseEntity, VO extends Vo> extends ServiceImpl<RichBaseMapper<T , VO >, T> implements BaseService<T, VO> {

    protected final RichBaseMapper<T, VO> mapper;

    public BaseServiceImpl(RichBaseMapper<T, VO> mapper) {
        this.mapper = mapper;
    }


    private static final Set<String> ALLOWED_FIELDS = ConcurrentHashMap.newKeySet();

    static {
        // 初始化默认字段
        ALLOWED_FIELDS.addAll(Arrays.asList(
                "id", "created_time", "updated_time","t.id", "t.created_time", "t.updated_time"
        ));
    }

    public void addAllowedFields(Set<String> allowedFields) {
        ALLOWED_FIELDS.addAll(allowedFields);
    }

    @Override
    public Map<String, Object> pageByQuery(int pageNum, int pageSize,  Map<String,Object> mapQuery,TreeMap<String, String> sorter ) {
        // 创建分页对象
        Page<VO> page = new Page<>(pageNum, pageSize);
        // 调用Mapper的自定义分页方法
        if (mapQuery!=null){
            if (!mapQuery.containsKey("createdId")) {
                if (SecurityUtil.getCurrentUserId()!=null) {
                    mapQuery.put("createdId", SecurityUtil.getCurrentUserId());
                }
            }
        }

        //排序字段和排序方式
        String orderByClause="";

        if (sorter != null && !sorter.isEmpty()) {
            StringBuilder orderBy = new StringBuilder("ORDER BY ");
            for (Map.Entry<String, String> entry : sorter.entrySet()) {
                String field = entry.getKey().trim();
                String direction = entry.getValue().trim().toUpperCase();

                // 1. 校验字段是否在白名单
                if (!ALLOWED_FIELDS.contains(field)) {
                    throw new IllegalArgumentException("非法排序字段: " + field);
                }

                // 2. 校验排序方式
                if (!"ASC".equals(direction) && !"DESC".equals(direction)) {
                    throw new IllegalArgumentException("非法排序方式: " + direction);
                }

                // 3. 安全拼接
                orderBy.append(field).append(" ").append(direction).append(", ");
            }

            // 去掉最后一个逗号
            if (orderBy.length() > 9) { // "ORDER BY ".length() == 9
                orderBy.setLength(orderBy.length() - 2);
            } else {
                orderBy.setLength(0); // 没有合法排序条件
            }
            // 最终 SQL 片段
            orderByClause = orderBy.toString();
            System.out.println(orderByClause);
        }

        Page<VO> result = baseMapper.selectPageByQuery(page, mapQuery,orderByClause);
        if (mapQuery != null
                && mapQuery.containsKey("autoDict")
                && mapQuery.get("autoDict").equals(true)) {
            // 自动字典翻译 ===
           // DictFieldResolver.resolveDictFields(result.getRecords());
        }
        // 封装为通用返回结果
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("total", result.getTotal());
        resultMap.put("totalPage", result.getPages());
        resultMap.put("page", result.getCurrent());
        resultMap.put("size", result.getSize());
        resultMap.put("list", result.getRecords());
        return resultMap;
    }




    // 抽象方法，由子类实现转换逻辑
//    protected abstract <VO> List<VO> convertToVO(List<T> list);
//
//    public <VO> List<VO> listVO() {
//        List<T> list = this.list();
//        return convertToVO(list);
//    }
    protected <VO> VO convertToVO(T t, Class<VO> voClass) {
        if (t == null || voClass == null) {
            return null;
        }
        VO vo = BeanUtils.instantiateClass(voClass); // 创建 VO 实例
        BeanUtils.copyProperties(t, vo);
        return vo;
    }
    protected <VO> List<VO> convertToVO(List<T> list, Class<VO> voClass) {
        if (list == null || voClass == null) {
            return new ArrayList<>();
        }
        List<VO> voList = new ArrayList<>();
        for (T entity : list) {
            VO vo = BeanUtils.instantiateClass(voClass); // 创建 VO 实例
            BeanUtils.copyProperties(entity, vo);        // 复制同名字段
            voList.add(vo);
        }
        return voList;
    }
}
