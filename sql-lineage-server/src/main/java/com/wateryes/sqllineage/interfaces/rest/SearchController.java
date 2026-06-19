package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.search.GlobalSearchUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.interfaces.rest.dto.SearchResultVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 全局搜索控制器
 */
@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private final GlobalSearchUseCase globalSearchUseCase;

    public SearchController(GlobalSearchUseCase globalSearchUseCase) {
        this.globalSearchUseCase = globalSearchUseCase;
    }

    /**
     * 全局搜索表名与分析记录
     *
     * @param q    搜索关键词
     * @param type 搜索范围：all / table / analysis
     * @param page 页码（0-indexed）
     * @param size 每页条数
     * @return 分类搜索结果
     */
    @GetMapping
    public Result<SearchResultVO> search(
            @RequestParam("q") String q,
            @RequestParam(value = "type", defaultValue = "all") String type,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return Result.success(globalSearchUseCase.search(q, type, page, size));
    }
}
