package com.wateryes.sqllineage.infrastructure.websocket;

import com.wateryes.sqllineage.application.system.SystemHealthService;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import com.wateryes.sqllineage.interfaces.rest.dto.NotificationVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemHealthSummaryVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 实时推送服务——通过 WebSocket 广播健康、通知与导入进度
 */
@Service
public class RealtimePushService {

    @Autowired
    private EventWebSocketHandler eventWebSocketHandler;

    @Autowired
    private SystemHealthService systemHealthService;

    /**
     * 推送系统健康摘要
     *
     * @param summary 健康摘要
     */
    public void pushHealth(SystemHealthSummaryVO summary) {
        eventWebSocketHandler.broadcast("health", summary);
    }

    /**
     * 推送通知事件
     *
     * @param notification 通知 VO
     */
    public void pushNotification(NotificationVO notification) {
        eventWebSocketHandler.broadcast("notification", notification);
    }

    /**
     * 推送导入/批处理任务进度
     *
     * @param task 任务实体
     */
    public void pushImportProgress(AnalysisTaskEntity task) {
        if (task == null) {
            return;
        }
        int done = task.getSuccessCount() + task.getFailedCount() + task.getSkippedCount();
        int total = task.getTotalCount() != null ? task.getTotalCount() : 0;
        int percent = total > 0 ? Math.min(100, (int) (done * 100L / total)) : 0;

        Map<String, Object> payload = new HashMap<>();
        payload.put("taskId", task.getTaskId());
        payload.put("taskStatus", task.getTaskStatus());
        payload.put("totalCount", total);
        payload.put("successCount", task.getSuccessCount());
        payload.put("failedCount", task.getFailedCount());
        payload.put("skippedCount", task.getSkippedCount());
        payload.put("percent", percent);
        eventWebSocketHandler.broadcast("import-progress", payload);
    }

    /**
     * 推送 StateGraph 单节点状态变更（供流程跟踪详情实时刷新）
     *
     * @param node 流程节点实体
     */
    public void pushFlowNodeUpdate(AnalysisFlowNodeEntity node) {
        if (node == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("taskId", node.getTaskId());
        payload.put("node", node);
        eventWebSocketHandler.broadcast("flow-node-update", payload);
    }

    /**
     * 定时推送健康状态（供 StatusBar WebSocket 订阅）
     */
    @Scheduled(fixedDelayString = "${sqllineage.websocket.health-push-ms:30000}")
    public void scheduledHealthPush() {
        try {
            pushHealth(systemHealthService.buildHealthSummary());
        } catch (Exception ignored) {
            // 健康检查失败时静默，前端降级轮询
        }
    }
}
