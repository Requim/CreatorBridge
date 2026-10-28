package cn.cqxy.newec.common.base.mvc;

import cn.cqxy.newec.common.base.page.Pagination;
import cn.cqxy.newec.common.base.page.RequestPage;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.*;


/**
 * @author 12515
 * @version 1.0
 * @date 2025/9/25 11:11
 * @description: TODO
 */
public  class BaseController<T extends BaseEntity,  VO extends Vo,S extends BaseService<T, VO>> {
    protected final S service;

    protected BaseController(S service) {
        this.service = service;
    }

    @PostMapping
    public R<Object> save(@Valid @RequestBody T entity) {
      //  entity.setCreateId(UserContextUtil.getCurrentUserId());
        Boolean res = service.save(entity);
        if (res) {
            return R.ok(service.getById(entity.getId()));
        }
        return R.ok(false);
    }

    @DeleteMapping("/{id}")
    public R<Boolean> remove(@PathVariable String id) {
        if (StrUtil.isBlank(id)) {
            return R.fail(BaseEnums.FAILURE_PARAMS,"ID不能为空");
        }
        boolean success = service.removeById(id);
        return R.ok(success);
    }

    @PutMapping
    public R<Boolean> update(@Valid @RequestBody T entity) {
        //entity.setUpdateId(UserContextUtil.getCurrentUserId());
        return R.ok(service.updateById(entity));
    }


    @GetMapping("/{id}")
    public R<T> getById(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    @GetMapping("/listAll")
    public R<List<T>> listAll() {
        return R.ok(service.list());
    }


    @PostMapping("/batch")
    public R<Boolean> saveBatch(@Valid @RequestBody List<@Valid T> entities) {
        return R.ok(service.saveBatch(entities));
    }

    @PostMapping("/pageByQuery")
    public R<Map<String, Object>> pageByQuery(@RequestBody RequestPage<Map<String,Object>> requestParams) {
        Pagination pagination = requestParams.getPagination();

        Map<String, Object> filter = requestParams.getFilter();


//        if (!UserContextUtil.isAdmin()) {
//            filter.put("createId", UserContextUtil.getCurrentUserId());
//        }
        return R.ok(service.pageByQuery(pagination.getPage(), pagination.getSize(), requestParams.getFilter(),requestParams.getSorter()));

    }

    public <T> Map<String, Object> convertPropertyToColumn(Class<T> entityClass, Map<String, Object> updates) {
        // 1. 获取 MyBatis-Plus 的 TableInfo（包含字段映射）
        TableInfo tableInfo = TableInfoHelper.getTableInfo(entityClass);
        // 3. 驼峰转下划线（适用于所有 key）
        Map<String, Object> dbUpdates = new HashMap<>();
        for (Map.Entry<String, Object> entry : updates.entrySet()) {
            String property = entry.getKey(); // Java 属性名，如 "companyName"
            Object value = entry.getValue();

            // 跳过 null（根据业务决定是否保留）
             if (value == null) continue;

            String columnName=null;

            // 2. 尝试从 TableInfo 中找对应字段
            if (tableInfo != null) {
                // MyBatis-Plus 3.4+ 支持 getFieldList()
                TableFieldInfo tableFieldInfo = tableInfo.getFieldList().stream()
                        .filter(field -> property.equals(field.getProperty()))
                        .findFirst()
                        .orElse(null);
                if (tableFieldInfo!= null){
                    if (String.class.equals(tableFieldInfo.getPropertyType()) && value instanceof String){
                        columnName=tableFieldInfo.getColumn();
                    }
                }
            } else {
                columnName = null;
            }
            // 3. 如果没找到（比如字段没被 MP 管理），fallback 到驼峰转下划线
            if (columnName == null) {
                columnName = StrUtil.toUnderlineCase(property);
            }

            dbUpdates.put(columnName, value);
        }

        return dbUpdates;
    }

}
