package cn.cqxy.newec.brand.dto;

import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import lombok.Data;

import java.util.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/20 16:08
 * @description: TODO
 */
@Data
public class BatchUploadResult {
    // 成功上传的物料库记录
    private List<RichBrandMaterialLib> successList ;
    // 失败的文件信息（文件名 -> 失败原因）
    private Map<String, String> failMap  ;
    public BatchUploadResult() {
        successList = new ArrayList<>();
        failMap = new HashMap<>();
    }

    // 添加成功项
    public void addSuccessItem(RichBrandMaterialLib item) {
        successList.add(item);
    }

    // 添加失败项
    public void addFailItem(String fileName, String reason) {
        String key = Optional.ofNullable(fileName).orElse("未知文件");
        failMap.put(key, reason);
    }

    // 获取成功列表
    public List<RichBrandMaterialLib> getSuccessList() {
        return successList;
    }

    // 获取失败映射
    public Map<String, String> getFailMap() {
        return failMap;
    }

    // 快捷判断是否全部成功
    public boolean isAllSuccess() {
        return failMap.isEmpty();
    }

    // 获取失败数量
    public int getFailCount() {
        return failMap.size();
    }

    // 获取成功数量
    public int getSuccessCount() {
        return successList.size();
    }

}
