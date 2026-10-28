package cn.cqxy.newec.brand.mapper;

    
    


import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.bo.RichBrandContentPublicQuery;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;


/**
 * Mapper接口
 */
@Mapper
public interface RichBrandContentPublicMapper extends RichBaseMapper<RichBrandContentPublic,RichBrandContentPublicVo> {

/**
     * 自定义SQL分页查询 - 基于注解方式
     *
     * @param page 分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    @Select("""
        <script>
        SELECT t.`id`, t.`title`, t.`content`, t.`send_time`, t.`submit_res`, t.`platform_type`, t.`send_path`, t.`remark`, t.`buss_type`, t.`buss_id`, t.`topic`, t.`created_time`, t.`created_id`, t.`updated_time`, t.`updated_id`,t.status,t.publish_source,t.geo_task_id,b.totalCount,b.successCount 
        FROM rich_brand_content_public t  left join (
                                         SELECT
                                             buss_id,
                                             COUNT(*) AS totalCount,
                                             SUM(CASE WHEN `status` = '2' THEN 1 ELSE 0 END) AS successCount
                                         FROM rich_brand_content_public_details where is_del='0' 
                                         GROUP BY buss_id) b on t.buss_id=b.buss_id
        <where> 
        
                                                                  <if test='query.id != null and query.id != "" '>
                                AND t.id = #{query.id} 
                            </if> 
                                                      <if test='query.title != null and query.title != "" '>
                                AND t.title = #{query.title} 
                            </if> 
                                                      <if test='query.content != null and query.content != "" '>
                                AND t.content = #{query.content} 
                            </if> 
                                                      <if test='query.sendTime != null and query.sendTime != "" '>
                                AND t.send_time = #{query.sendTime} 
                            </if> 
                                                      <if test='query.submitRes != null and query.submitRes != "" '>
                                AND t.submit_res = #{query.submitRes} 
                            </if> 
                                                      <if test='query.platformType != null and query.platformType != "" '>
                                AND t.platform_type = #{query.platformType} 
                            </if> 
                                                      <if test='query.sendPath != null and query.sendPath != "" '>
                                AND t.send_path = #{query.sendPath} 
                            </if> 
                                                      <if test='query.remark != null and query.remark != "" '>
                                AND t.remark = #{query.remark} 
                            </if> 
                                                      <if test='query.bussType != null and query.bussType != "" '>
                                AND t.buss_type = #{query.bussType} 
                            </if> 
                                                      <if test='query.bussId != null and query.bussId != "" '>
                                AND t.buss_id = #{query.bussId} 
                            </if> 
                                                      <if test='query.topic != null and query.topic != "" '>
                                AND t.topic = #{query.topic} 
                            </if> 
                                                      <if test='query.createdTime != null and query.createdTime != "" '>
                                AND t.created_time = #{query.createdTime} 
                            </if> 
                                                      <if test='query.createdId != null and query.createdId != "" '>
                                AND t.created_id = #{query.createdId} 
                            </if> 
                                                      <if test='query.updatedTime != null and query.updatedTime != "" '>
                                AND t.updated_time = #{query.updatedTime} 
                            </if> 
                                                      <if test='query.updatedId != null and query.updatedId != "" '>
                                AND t.updated_id = #{query.updatedId} 
                            </if> 
        </where> 
               <if test="orderByClause != null and orderByClause != ''">
                      ${orderByClause}
                  </if>
              <if test="orderByClause == null or orderByClause == ''">
                          ORDER BY t.created_time DESC
                </if>
        
                 
        </script>
        """)
    Page<RichBrandContentPublicVo> selectPageByQuery(Page<RichBrandContentPublicVo> page,
                                                     @Param("query") RichBrandContentPublicQuery query,@Param("orderByClause") String orderByClause);
}

