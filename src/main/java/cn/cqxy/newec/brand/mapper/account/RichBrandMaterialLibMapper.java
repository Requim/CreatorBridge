package cn.cqxy.newec.brand.mapper.account;

    
    


import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichBrandMaterialLib;
import cn.cqxy.newec.brand.bo.RichBrandMaterialLibQuery;
import cn.cqxy.newec.brand.vo.RichBrandMaterialLibVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;


/**
 * 素材库Mapper接口
 */
@Mapper
public interface RichBrandMaterialLibMapper extends RichBaseMapper<RichBrandMaterialLib,RichBrandMaterialLibVo> {

/**
     * 自定义SQL分页查询 - 基于注解方式
     *
     * @param page 分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    @Select("""
        <script>
        SELECT t.`id`, t.`lib_type`, t.`file_name`, t.`file_id`, t.`file_url`, t.`file_cover_id`, t.`file_cover_url`,
               t.`remarks`,t.`is_template`,t.`gender`, t.`created_id`, t.`created_time`, t.`updated_id`, t.`updated_time` 
        FROM rich_brand_material_lib t 
        <where> 
        
                                                                  <if test='query.id != null and query.id != "" '>
                                AND t.id = #{query.id} 
                            </if> 
                                                      <if test='query.libType != null and query.libType != "" '>
                                AND t.lib_type = #{query.libType} 
                            </if> 
                                                      <if test='query.fileName != null and query.fileName != ""'>
                                AND t.file_name LIKE CONCAT('%', #{query.fileName}, '%') 
                            </if> 
                                                      <if test='query.fileId != null and query.fileId != "" '>
                                AND t.file_id = #{query.fileId} 
                            </if> 
                                                      <if test='query.fileUrl != null and query.fileUrl != "" '>
                                AND t.file_url = #{query.fileUrl} 
                            </if> 
                                                      <if test='query.fileCoverId != null and query.fileCoverId != "" '>
                                AND t.file_cover_id = #{query.fileCoverId} 
                            </if> 
                                                      <if test='query.fileCoverUrl != null and query.fileCoverUrl != "" '>
                                AND t.file_cover_url = #{query.fileCoverUrl} 
                            </if> 
                                                      <if test='query.remarks != null and query.remarks != "" '>
                                AND t.remarks = #{query.remarks} 
                            </if> 
                                                      <if test='query.createdId != null and query.createdId != "" '>
                                AND t.created_id = #{query.createdId} 
                            </if> 
                                                      <if test='query.createdTime != null and query.createdTime != "" '>
                                AND t.created_time = #{query.createdTime} 
                            </if> 
                                                      <if test='query.updatedId != null and query.updatedId != "" '>
                                AND t.updated_id = #{query.updatedId} 
                            </if> 
                                                      <if test='query.updatedTime != null and query.updatedTime != "" '>
                                AND t.updated_time = #{query.updatedTime} 
                            </if> 
        </where> 
        ORDER BY t.created_time DESC 
        </script>
        """)
    Page<RichBrandMaterialLibVo> selectPageByQuery(Page<RichBrandMaterialLibVo> page, @Param("query") RichBrandMaterialLibQuery query,@Param("orderByClause") String orderByClause);
}

