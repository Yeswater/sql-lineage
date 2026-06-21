package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiChatMessageEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiChatSessionEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiChatMessageMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiChatSessionMapper;
import com.wateryes.sqllineage.infrastructure.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * AI 对话会话用例
 */
@Service
public class AiChatSessionUseCase {

    private final AiChatSessionMapper sessionMapper;
    private final AiChatMessageMapper messageMapper;

    public AiChatSessionUseCase(AiChatSessionMapper sessionMapper, AiChatMessageMapper messageMapper) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
    }

    /**
     * 当前用户的会话列表
     */
    public List<AiChatSessionEntity> listMySessions() {
        Long userId = requireUserId();
        return sessionMapper.selectList(new LambdaQueryWrapper<AiChatSessionEntity>()
                .eq(AiChatSessionEntity::getUserId, userId)
                .orderByDesc(AiChatSessionEntity::getUpdatedAt));
    }

    /**
     * 创建会话
     */
    @Transactional
    public AiChatSessionEntity createSession(String title, Long analysisId, Long modelId) {
        AiChatSessionEntity session = AiChatSessionEntity.builder()
                .userId(requireUserId())
                .title(title != null && !title.isBlank() ? title : "新对话")
                .analysisId(analysisId)
                .modelId(modelId)
                .build();
        sessionMapper.insert(session);
        return session;
    }

    /**
     * 获取会话消息
     */
    public List<AiChatMessageEntity> listMessages(Long sessionId) {
        verifySessionOwner(sessionId);
        return messageMapper.selectList(new LambdaQueryWrapper<AiChatMessageEntity>()
                .eq(AiChatMessageEntity::getSessionId, sessionId)
                .orderByAsc(AiChatMessageEntity::getId));
    }

    /**
     * 追加消息
     */
    @Transactional
    public AiChatMessageEntity appendMessage(Long sessionId, String role, String content) {
        verifySessionOwner(sessionId);
        AiChatMessageEntity msg = AiChatMessageEntity.builder()
                .sessionId(sessionId)
                .role(role)
                .content(content)
                .build();
        messageMapper.insert(msg);
        AiChatSessionEntity touch = new AiChatSessionEntity();
        touch.setId(sessionId);
        sessionMapper.updateById(touch);
        return msg;
    }

    /**
     * 删除会话
     */
    @Transactional
    public void deleteSession(Long sessionId) {
        verifySessionOwner(sessionId);
        sessionMapper.deleteById(sessionId);
    }

  private void verifySessionOwner(Long sessionId) {
        AiChatSessionEntity session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "会话不存在");
        }
        if (!session.getUserId().equals(requireUserId())) {
            throw new BusinessException(BizCode.FORBIDDEN, "无权访问该会话");
        }
    }

    private Long requireUserId() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            throw new BusinessException(BizCode.UNAUTHORIZED, "未登录");
        }
        return userId;
    }
}
