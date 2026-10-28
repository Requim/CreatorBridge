package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.dto.BatchUploadResult;
import cn.cqxy.newec.brand.dto.FileUploadFuture;
import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import cn.cqxy.newec.brand.mapper.account.RichBrandMaterialLibMapper;
import cn.cqxy.newec.brand.service.RichBrandMaterialLibService;
import cn.cqxy.newec.brand.service.RichFileStorService;
import cn.cqxy.newec.brand.vo.RichBrandMaterialLibVo;
import cn.cqxy.newec.common.PublicEnums;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.Serializable;
import java.util.*;
import java.util.concurrent.*;

/**
 * 素材库(RichBrandMaterialLib)表服务实现类
 *
 * @author makejava
 * @since 2025-12-25 19:27:41
 */
@Service
public class RichBrandMaterialLibServiceImpl extends BaseServiceImpl<RichBrandMaterialLib, RichBrandMaterialLibVo>
    implements RichBrandMaterialLibService {
    
    public RichBrandMaterialLibServiceImpl(RichBrandMaterialLibMapper  mapper) {
        super(mapper);
    }
    @Autowired
    RichFileStorService richFileStorService;

    private static final String OBS_DIR_PREFIX = "rich-material/";

    // 批量上传超时时间（单位：秒）
    private static final long BATCH_UPLOAD_TIMEOUT = 300;

    @Override
    public RichBrandMaterialLib uploadFileToObs(MultipartFile file,String LibType) {
// 1. 空文件校验
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("文件不能为空");
        }

        // 2. 文件名校验
        String originalFilename = file.getOriginalFilename();
        if (!StringUtils.hasText(originalFilename)) {
            throw new IllegalArgumentException("文件名无效");
        }
        PublicEnums.MaterialLibType materialLibType = PublicEnums.MaterialLibType.fromCode(LibType);
        // 3. 校验文件类型（扩展名 + MIME）
        validateFileType(file);
        Map<String, Object> fileStor = richFileStorService.uploadFileToObs(file, OBS_DIR_PREFIX);
        RichBrandMaterialLib richFileStor = new RichBrandMaterialLib();
        richFileStor.setFileId(Long.valueOf(fileStor.getOrDefault("id", "").toString()));
        richFileStor.setFileUrl(fileStor.getOrDefault("url","").toString());
        richFileStor.setFileName(originalFilename);
        richFileStor.setLibType(materialLibType.getCode());

        save(richFileStor);
      return   richFileStor;
    }

    public BatchUploadResult batchUploadFilesToObs(MultipartFile[] files, String libType) {
        // 1. 前置全局校验
        BatchUploadResult result = new BatchUploadResult();
        if (files == null || files.length == 0) {
            result.addFailItem(null, "批量上传失败：文件数组为空");
            return result;
        }
        // 校验物料库类型
        PublicEnums.MaterialLibType materialLibType = PublicEnums.MaterialLibType.fromCode(libType);


        // 2. 创建虚拟线程池（Java 21+ 特性，轻量级、高并发）
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            // 存储每个文件的上传任务Future
            List<FileUploadFuture> futureList = new ArrayList<>();

            // 3. 遍历文件，提交批量上传任务
            for (MultipartFile file : files) {
                String originalFilename = file.getOriginalFilename();
                // 提前过滤空文件/无效文件名（减少线程任务提交）
                if ( file.isEmpty()) {
                    result.addFailItem(originalFilename, "文件为空");
                    continue;
                }
                if (!StringUtils.hasText(originalFilename)) {
                    result.addFailItem(null, "文件名无效");
                    continue;
                }

                // 提交单个文件上传的虚拟线程任务
                Future<RichBrandMaterialLib> future = executor.submit(() -> {
                    // 单个文件上传逻辑（复用原有单文件逻辑）
                    return uploadFileToObs(file, materialLibType.getCode());
                });
                futureList.add(new FileUploadFuture(originalFilename, future));
            }

            // 4. 等待所有任务完成（带超时控制）
            try {
                // 等待所有任务执行，最多等待指定超时时间
                for (FileUploadFuture futureItem : futureList) {
                    String fileName = futureItem.getFileName();
                    Future<RichBrandMaterialLib> future = futureItem.getFuture();

                    try {
                        // 获取任务结果（非阻塞，超时已通过线程池控制）
                        RichBrandMaterialLib lib = future.get(BATCH_UPLOAD_TIMEOUT, TimeUnit.SECONDS);
                        result.addSuccessItem(lib);
                    } catch (ExecutionException e) {
                        // 任务执行异常（如文件类型校验失败、OBS上传失败）
                        String errorMsg = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
                        log.error("文件上传失败：" + fileName + "（错误信息：" + errorMsg + "）");
                        result.addFailItem(fileName, "上传失败：" + errorMsg);
                    } catch (TimeoutException e) {
                        // 单个文件上传超时
                        future.cancel(true); // 取消超时任务
                        result.addFailItem(fileName, "上传超时（超时时间：" + BATCH_UPLOAD_TIMEOUT + "秒）");
                        log.error(fileName+"上传超时", e);
                    } catch (Exception e) {
                        // 其他异常（如中断）
                        result.addFailItem(fileName, "上传异常：" + e.getMessage());
                        log.error(fileName+"上传异常", e);
                    }
                }
            } catch (Exception e) {
                result.addFailItem(null, "批量处理异常：" + e.getMessage());
                log.error("批量处理异常", e);
            }

        } catch (Exception e) {
            result.addFailItem(null, "线程池初始化/关闭异常：" + e.getMessage());
           log.error("批量任务,线程池异常", e);
        }

        return result;
    }




    @Override
    @Transactional
    public  boolean removeById(Serializable id){
        RichBrandMaterialLib richFileStor = getById(id);
        if (richFileStor == null){
            return false ;
        }
        richFileStorService.removeById(richFileStor.getFileId());
        return super.removeById(id);
    }

    // ====== 辅助方法：文件类型校验 ======
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "bmp", "webp",     // 图片
            "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm", // 视频
            // 音频 👇 新增
            "mp3", "wav", "ogg", "oga", "aac", "m4a", "flac", "wma"
    );

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            // 图片
            "image/jpeg", "image/png", "image/gif", "image/bmp", "image/webp",
            // 视频
            "video/mp4", "video/avi", "video/quicktime", "video/x-ms-wmv",
            "video/x-flv", "video/x-matroska", "video/webm",
            // 音频 👇 新增
            "audio/mpeg",        // .mp3
            "audio/wav",         // .wav
            "audio/ogg",         // .ogg, .oga
            "audio/aac",         // .aac
            "audio/mp4",         // .m4a (注意：和视频 mp4 同 MIME，但内容不同)
            "audio/flac",        // .flac
            "audio/opus"         // .opus (可选，现代浏览器支持)
    );

    private void validateFileType(MultipartFile file) {
        String filename = file.getOriginalFilename();
        String extension = Optional.ofNullable(filename)
                .filter(f -> f.contains("."))
                .map(f -> f.substring(f.lastIndexOf(".") + 1).toLowerCase())
                .orElse("");

        // 校验扩展名
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("不支持的文件格式，请上传图片或视频文件（如 JPG、PNG、MP4 等）");
        }

        // 校验 MIME 类型（浏览器可伪造，仅作初步过滤）
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("文件类型不合法，请上传有效的图片或视频");
        }

        // 【可选但强烈推荐】校验文件头（Magic Number）防止伪装
//        try {
//            byte[] header = new byte[10];
//            file.getInputStream().read(header);
//            if (!isValidFileHeader(header, extension)) {
//                throw new IllegalArgumentException("文件内容与扩展名不匹配，可能存在风险");
//            }
//            // 重置流指针（重要！否则后续读取会出错）
//            file.getInputStream().reset();
//        } catch (IOException e) {
//            throw new RuntimeException("文件读取失败", e);
//        }
    }

    // 文件头校验（Magic Number）
    private boolean isValidFileHeader(byte[] header, String extension) {
        // 图片
        if ("jpg".equals(extension) || "jpeg".equals(extension)) {
            return header.length >= 3 &&
                    header[0] == (byte) 0xFF && header[1] == (byte) 0xD8 && header[2] == (byte) 0xFF;
        }
        if ("png".equals(extension)) {
            return header.length >= 8 &&
                    header[0] == (byte) 0x89 && header[1] == (byte) 0x50 && header[2] == (byte) 0x4E &&
                    header[3] == (byte) 0x47 && header[4] == (byte) 0x0D && header[5] == (byte) 0x0A &&
                    header[6] == (byte) 0x1A && header[7] == (byte) 0x0A;
        }
        if ("gif".equals(extension)) {
            return header.length >= 6 &&
                    Arrays.equals(Arrays.copyOfRange(header, 0, 6), "GIF87a".getBytes()) ||
                    Arrays.equals(Arrays.copyOfRange(header, 0, 6), "GIF89a".getBytes());
        }
        if ("bmp".equals(extension)) {
            return header.length >= 2 && header[0] == 0x42 && header[1] == 0x4D; // "BM"
        }

        // 视频（简化校验，部分格式无固定头）
        if ("mp4".equals(extension)) {
            // MP4 通常以 ftyp 开头（在偏移 4 字节后）
            return header.length >= 12 &&
                    header[4] == 0x66 && header[5] == 0x74 && header[6] == 0x79 && header[7] == 0x70;
        }
        // 其他视频格式（如 avi, mov）也可扩展，此处略

        // 未知或无法校验的格式，保守放行（依赖前面的扩展名+MIME）
        return true;
    }
}
