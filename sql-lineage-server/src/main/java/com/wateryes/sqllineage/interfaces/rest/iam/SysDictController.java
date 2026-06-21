package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysDictUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDictDataEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDictTypeEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统字典控制器
 */
@RestController
@RequestMapping("/api/v1/system/dict")
public class SysDictController {

    private final SysDictUseCase sysDictUseCase;

    public SysDictController(SysDictUseCase sysDictUseCase) {
        this.sysDictUseCase = sysDictUseCase;
    }

    /**
     * 分页查询字典类型
     */
    @GetMapping("/type")
    public Result<IPage<SysDictTypeEntity>> pageTypes(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      @RequestParam(required = false) String keyword) {
        return Result.success(sysDictUseCase.pageTypes(pageNum, pageSize, keyword));
    }

    /**
     * 按字典类型查询字典数据
     */
    @GetMapping("/data/{dictType}")
    public Result<List<SysDictDataEntity>> listData(@PathVariable String dictType) {
        return Result.success(sysDictUseCase.listDataByType(dictType));
    }

    /**
     * 按 ID 查询字典类型
     */
    @GetMapping("/type/{id}")
    public Result<SysDictTypeEntity> getTypeById(@PathVariable Long id) {
        return Result.success(sysDictUseCase.getTypeById(id));
    }

    /**
     * 创建字典类型
     */
    @PostMapping("/type")
    public Result<SysDictTypeEntity> createType(@RequestBody SysDictTypeEntity entity) {
        return Result.success(sysDictUseCase.createType(entity));
    }

    /**
     * 更新字典类型
     */
    @PutMapping("/type/{id}")
    public Result<SysDictTypeEntity> updateType(@PathVariable Long id, @RequestBody SysDictTypeEntity entity) {
        return Result.success(sysDictUseCase.updateType(id, entity));
    }

    /**
     * 删除字典类型
     */
    @DeleteMapping("/type/{id}")
    public Result<Void> deleteType(@PathVariable Long id) {
        sysDictUseCase.deleteType(id);
        return Result.success();
    }

    /**
     * 创建字典数据
     */
    @PostMapping("/data")
    public Result<SysDictDataEntity> createData(@RequestBody SysDictDataEntity entity) {
        return Result.success(sysDictUseCase.createData(entity));
    }

    /**
     * 更新字典数据
     */
    @PutMapping("/data/{id}")
    public Result<SysDictDataEntity> updateData(@PathVariable Long id, @RequestBody SysDictDataEntity entity) {
        return Result.success(sysDictUseCase.updateData(id, entity));
    }

    /**
     * 删除字典数据
     */
    @DeleteMapping("/data/{id}")
    public Result<Void> deleteData(@PathVariable Long id) {
        sysDictUseCase.deleteData(id);
        return Result.success();
    }
}
