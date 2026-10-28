package cn.cqxy.newec.brand.dto;

import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.concurrent.Future;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/20 16:06
 * @description: TODO
 */
@Data
@AllArgsConstructor
public class FileUploadFuture {
    private  String fileName;
    private  Future<RichBrandMaterialLib> future;
}
