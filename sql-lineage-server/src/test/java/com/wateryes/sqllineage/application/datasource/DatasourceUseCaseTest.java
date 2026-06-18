package com.wateryes.sqllineage.application.datasource;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * DatasourceUseCase 单元测试
 * <p>
 * 覆盖：列表、单查（含不存在）、创建、更新、删除
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DatasourceUseCase 数据源用例测试")
class DatasourceUseCaseTest {

    @Mock
    private DatasourceMapper datasourceMapper;

    private DatasourceUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new DatasourceUseCase(datasourceMapper);
    }

    private DatasourceEntity createEntity(Long id, String name) {
        return DatasourceEntity.builder()
                .id(id)
                .name(name)
                .type("PostgreSQL")
                .host("127.0.0.1")
                .port(5432)
                .databaseName("test_db")
                .username("user")
                .password("pass")
                .build();
    }

    @Test
    @DisplayName("listAll 应返回所有数据源")
    void shouldListAll() {
        when(datasourceMapper.selectList(null))
                .thenReturn(List.of(
                        createEntity(1L, "ds1"),
                        createEntity(2L, "ds2")
                ));

        List<DatasourceEntity> result = useCase.listAll();

        assertEquals(2, result.size());
        assertEquals("ds1", result.get(0).getName());
        assertEquals("ds2", result.get(1).getName());
    }

    @Test
    @DisplayName("getById 存在时返回实体")
    void shouldGetByIdWhenExists() {
        when(datasourceMapper.selectById(1L))
                .thenReturn(createEntity(1L, "ds1"));

        DatasourceEntity result = useCase.getById(1L);

        assertNotNull(result);
        assertEquals("ds1", result.getName());
    }

    @Test
    @DisplayName("getById 不存在时应抛出 BusinessException")
    void shouldThrowWhenGetByIdNotFound() {
        when(datasourceMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> useCase.getById(999L));
        assertEquals(BizCode.NOT_FOUND, ex.getBizCode());
    }

    @Test
    @DisplayName("create 应重置 ID 并设置状态为 ONLINE")
    void shouldCreateWithOnlineStatus() {
        DatasourceEntity input = createEntity(99L, "new_ds");

        useCase.create(input);

        // ID 应重置为 null（让数据库自增）
        assertNull(input.getId());
        // 状态应设置为 ONLINE
        assertEquals("ONLINE", input.getStatus());
        // 应调用 insert
        verify(datasourceMapper).insert(input);
    }

    @Test
    @DisplayName("update 存在时执行更新")
    void shouldUpdateWhenExists() {
        DatasourceEntity existing = createEntity(1L, "old_name");
        when(datasourceMapper.selectById(1L)).thenReturn(existing);
        when(datasourceMapper.selectById(1L)).thenReturn(existing);

        DatasourceEntity update = DatasourceEntity.builder()
                .name("new_name")
                .build();

        DatasourceEntity result = useCase.update(1L, update);

        // 应设置 ID 后更新
        verify(datasourceMapper).updateById(any(DatasourceEntity.class));
    }

    @Test
    @DisplayName("update 不存在时应抛出 BusinessException")
    void shouldThrowWhenUpdateNotFound() {
        when(datasourceMapper.selectById(999L)).thenReturn(null);

        assertThrows(BusinessException.class,
                () -> useCase.update(999L, DatasourceEntity.builder().build()));
    }

    @Test
    @DisplayName("delete 存在时执行删除")
    void shouldDeleteWhenExists() {
        when(datasourceMapper.selectById(1L))
                .thenReturn(createEntity(1L, "ds1"));

        useCase.delete(1L);

        verify(datasourceMapper).deleteById(1L);
    }

    @Test
    @DisplayName("delete 不存在时应抛出 BusinessException")
    void shouldThrowWhenDeleteNotFound() {
        when(datasourceMapper.selectById(999L)).thenReturn(null);

        assertThrows(BusinessException.class,
                () -> useCase.delete(999L));
    }
}
