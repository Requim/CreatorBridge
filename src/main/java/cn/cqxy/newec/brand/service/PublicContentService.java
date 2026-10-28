package cn.cqxy.newec.brand.service;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicVo;
import cn.cqxy.newec.common.base.mvc.BaseService;
import cn.cqxy.newec.common.base.response.R;

import java.util.HashMap;
import java.util.List;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/30 11:13
 * @description: TODO
 */
public interface PublicContentService extends BaseService<RichBrandContentPublic, RichBrandContentPublicVo> {

    R<Object>  publicImage(RichBrandContentPublic params);
    R<Object>  publicVideo(RichBrandContentPublic params);
    R<Object>  publicImageTask(HashMap<String, Object> params);
    R<Object>  publicVideoTask(HashMap<String, Object> params);
    R<Object> getTopic(HashMap<String, Object> params);
    R<Object>  polishTitle(HashMap<String, Object> params);
    R<Object>  polishContent(HashMap<String, Object> params);
    List<String> getKeywordTopicExtract(HashMap<String, Object>  params);
    R<Object> publicVideoByDetailId(HashMap<String, Object> params);
    R<Object> publicImageByDetailId(HashMap<String, Object> params);
    R<Object> publicByDetailId(HashMap<String, Object> params);
}
