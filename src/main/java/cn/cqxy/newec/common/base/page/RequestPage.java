package cn.cqxy.newec.common.base.page;



import lombok.Data;

import java.io.Serializable;
import java.util.TreeMap;


@Data
public class RequestPage<T> implements Serializable {

    private static final long serialVersionUID = -4658234532161538897L;

    // 分页对象
    private Pagination pagination;

    // 查询参数
    private T filter;

    // 排序字段
    private TreeMap<String, String> sorter;

    public Pagination getPagination() {
        if (pagination == null)
            pagination = new Pagination();
        if (pagination.getPage() == null) {
            pagination.setPage(1);
        }
        if (pagination.getSize() == null) {
            pagination.setSize(10);
        }
        return pagination;
    }
}
