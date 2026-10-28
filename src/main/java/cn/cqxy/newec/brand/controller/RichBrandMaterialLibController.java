package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.dto.BatchUploadResult;
import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import cn.cqxy.newec.brand.service.RichBrandMaterialLibService;
import cn.cqxy.newec.brand.vo.RichBrandMaterialLibVo;

import cn.cqxy.newec.common.base.mvc.BaseController;
import cn.cqxy.newec.common.base.page.Pagination;
import cn.cqxy.newec.common.base.page.RequestPage;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;


/**
 * 素材库(RichBrandMaterialLib)表控制层
 *
 * @author makejava
 * @since 2025-12-25 19:27:41
 */
@Slf4j
@RestController
@RequestMapping("/brand/content/MaterialLib")
public class RichBrandMaterialLibController extends BaseController<RichBrandMaterialLib, RichBrandMaterialLibVo,RichBrandMaterialLibService> {

    public RichBrandMaterialLibController(RichBrandMaterialLibService service) {
        super(service);
    }

    @PostMapping("/pageByQuery")
    public R<Map<String, Object>> pageByQuery(@RequestBody RequestPage<Map<String,Object>> requestParams) {
        Pagination pagination = requestParams.getPagination();

        Map<String, Object> filter = requestParams.getFilter();
        if (!filter.containsKey("libType") || StrUtil.isBlank(filter.get("libType").toString()) ){
             return R.fail(BaseEnums.FAILURE_PARAMS,"请选择素材库类型");
        }
        return R.ok(service.pageByQuery(pagination.getPage(), pagination.getSize(), requestParams.getFilter(),requestParams.getSorter()));

    }

    @PutMapping
    public R<Boolean> update(@Valid @RequestBody RichBrandMaterialLib entity) {
        entity.setLibType(null);
        LambdaUpdateWrapper<RichBrandMaterialLib> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(RichBrandMaterialLib::getId,entity.getId());
        updateWrapper.eq(RichBrandMaterialLib::getIsTemplate,"0");

        return R.ok(service.update(entity, updateWrapper));
    }

    @DeleteMapping("/{id}")
    public R<Boolean> remove(@PathVariable String id) {
        if (StrUtil.isBlank(id)) {
            return R.fail(BaseEnums.FAILURE_PARAMS,"ID不能为空");
        }
        boolean success = service.removeById(id);
        return R.ok(success);
    }

    /**
     * @param file 上传文件
     * @return java.lang.Object
     * @Description 上传文件(不覆盖)
     * @Author Her
     * @Date 2021/2/1 15:54
     **/
    @RequestMapping(value = "/uploadFileToObs")
    public R<RichBrandMaterialLib> uploadFileToObs(@RequestPart(value = "file") MultipartFile file,@RequestParam(value = "libType") String libType) {
        try {
            RichBrandMaterialLib richBrandMaterialLib =service.uploadFileToObs(file,libType);
            return R.ok(richBrandMaterialLib);
        } catch (Exception e) {
            log.error("上传文件失败",e);
            return R.fail();
        }

    }

    @RequestMapping(value = "/batchUploadFilesToObs")
    public R<BatchUploadResult> batchUploadFilesToObs(@RequestPart(value = "files") MultipartFile[] files,@RequestParam(value = "libType") String libType) {
        try {
            BatchUploadResult batchUploadResult = service.batchUploadFilesToObs(files, libType);
            return R.ok(batchUploadResult);
        } catch (Exception e) {
            log.error("上传文件失败",e);
            return R.fail();
        }

    }

}

