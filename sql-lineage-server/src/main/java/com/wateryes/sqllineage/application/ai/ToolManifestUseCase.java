package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.interfaces.rest.dto.ToolManifestVO;
import org.springframework.stereotype.Service;

/**
 * Agent 工具 Manifest 用例
 */
@Service
public class ToolManifestUseCase {

    /**
     * 返回 Chat Agent 工具清单
     */
    public ToolManifestVO getManifest() {
        return ToolManifestVO.builder()
                .tools(ChatToolCatalog.listTools())
                .build();
    }
}
