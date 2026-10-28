package cn.cqxy.newec.handler;

import cn.cqxy.newec.utils.SecurityUtil;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

/**
 * @author: lin3fei@126.com
 * @date: 2024-09-26
 */
@Component
@Slf4j
public class MybatisPlusHandler implements MetaObjectHandler {

    /**
     * 插入元对象字段填充（用于插入时对公共字段的填充）
     *
     * @param metaObject 元对象
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        log.debug("开始插入填充");
        //Long userId = LoginUserUtil.getCurrentUserId();
        Long userId = SecurityUtil.getCurrentUserId();
//        if (userId != null) {
//            this.strictInsertFill(metaObject, "createdId", Long.class, userId);
//        }
        if (userId != null &&  metaObject.hasSetter("createdId")) {
            this.strictInsertFill(metaObject, "createdId", Long.class, userId);
        }
        if (userId != null &&  metaObject.hasSetter("createdBy")) {
            this.strictInsertFill(metaObject, "createdBy", Long.class, userId);
        }
    }

    /**
     * 更新元对象字段填充（用于更新时对公共字段的填充）
     *
     * @param metaObject 元对象
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        log.debug("开始更新填充");
        Long userId =SecurityUtil.getCurrentUserId();
//        if (userId != null) {
//            this.strictUpdateFill(metaObject, "updatedId", Long.class, userId);
//        }
        if (userId != null && metaObject.hasSetter("updatedId")) {
            metaObject.setValue("updatedId", userId);
        }
        if (userId != null && metaObject.hasSetter("updateBy")) {
            metaObject.setValue("updateBy", userId);
        }

    }
}
