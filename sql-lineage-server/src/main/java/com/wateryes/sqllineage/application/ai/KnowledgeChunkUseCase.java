package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.ai.model.KnowledgeScopeEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiKnowledgeChunkEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiKnowledgeChunkMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.KnowledgeChunkDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.KnowledgeChunkVO;
import com.wateryes.sqllineage.interfaces.rest.dto.KnowledgeRetrieveTestVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 知识片段治理用例
 */
@Service
public class KnowledgeChunkUseCase {

    private final AiKnowledgeChunkMapper chunkMapper;

    public KnowledgeChunkUseCase(AiKnowledgeChunkMapper chunkMapper) {
        this.chunkMapper = chunkMapper;
    }

    /**
     * 列出全部知识片段
     */
    public List<KnowledgeChunkVO> listAll() {
        return chunkMapper.selectList(new LambdaQueryWrapper<AiKnowledgeChunkEntity>()
                        .orderByDesc(AiKnowledgeChunkEntity::getUpdatedAt))
                .stream()
                .map(this::toVo)
                .toList();
    }

    /**
     * 创建知识片段
     */
    @Transactional
    public KnowledgeChunkVO create(KnowledgeChunkDTO dto) {
        AiKnowledgeChunkEntity entity = AiKnowledgeChunkEntity.builder()
                .title(dto.getTitle().trim())
                .content(dto.getContent().trim())
                .tags(dto.getTags())
                .scope(resolveScope(dto.getScope()).name())
                .build();
        chunkMapper.insert(entity);
        return toVo(entity);
    }

    /**
     * 更新知识片段
     */
    @Transactional
    public KnowledgeChunkVO update(Long id, KnowledgeChunkDTO dto) {
        AiKnowledgeChunkEntity entity = requireEntity(id);
        entity.setTitle(dto.getTitle().trim());
        entity.setContent(dto.getContent().trim());
        entity.setTags(dto.getTags());
        entity.setScope(resolveScope(dto.getScope()).name());
        entity.setUpdatedAt(LocalDateTime.now());
        chunkMapper.updateById(entity);
        return toVo(entity);
    }

    /**
     * 删除知识片段
     */
    @Transactional
    public void delete(Long id) {
        requireEntity(id);
        chunkMapper.deleteById(id);
    }

    /**
     * 召回测试
     */
    public KnowledgeRetrieveTestVO retrieveTest(String query, int topK) {
        if (!StringUtils.hasText(query)) {
            throw new BusinessException(BizCode.BAD_REQUEST, "query 不能为空");
        }
        int k = topK > 0 ? Math.min(topK, 10) : 3;
        String q = query.toLowerCase(Locale.ROOT);
        List<AiKnowledgeChunkEntity> all = chunkMapper.selectList(null);
        List<ScoredChunk> scored = new ArrayList<>();
        for (AiKnowledgeChunkEntity chunk : all) {
            double score = scoreChunk(q, chunk);
            if (score > 0) {
                scored.add(new ScoredChunk(chunk, score));
            }
        }
        scored.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        List<KnowledgeChunkVO> hits = scored.stream()
                .limit(k)
                .map(sc -> toVo(sc.chunk()))
                .toList();
        return KnowledgeRetrieveTestVO.builder()
                .query(query)
                .hits(hits)
                .build();
    }

    private double scoreChunk(String query, AiKnowledgeChunkEntity chunk) {
        double score = 0;
        String title = chunk.getTitle() != null ? chunk.getTitle().toLowerCase(Locale.ROOT) : "";
        String content = chunk.getContent() != null ? chunk.getContent().toLowerCase(Locale.ROOT) : "";
        String tags = chunk.getTags() != null ? chunk.getTags().toLowerCase(Locale.ROOT) : "";
        if (title.contains(query)) {
            score += 2;
        }
        if (content.contains(query)) {
            score += 1;
        }
        if (tags.contains(query)) {
            score += 1.5;
        }
        for (String token : query.split("\\s+")) {
            if (token.length() > 1 && content.contains(token)) {
                score += 0.5;
            }
        }
        return score;
    }

    private AiKnowledgeChunkEntity requireEntity(Long id) {
        AiKnowledgeChunkEntity entity = chunkMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "知识片段不存在");
        }
        return entity;
    }

    private KnowledgeScopeEnum resolveScope(String scope) {
        return KnowledgeScopeEnum.fromCode(scope);
    }

    private KnowledgeChunkVO toVo(AiKnowledgeChunkEntity entity) {
        KnowledgeChunkVO vo = new KnowledgeChunkVO();
        vo.setId(entity.getId());
        vo.setTitle(entity.getTitle());
        vo.setContent(entity.getContent());
        vo.setTags(entity.getTags());
        vo.setScope(KnowledgeScopeEnum.fromCode(entity.getScope()));
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    private record ScoredChunk(AiKnowledgeChunkEntity chunk, double score) {
    }
}
