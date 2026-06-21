import api from './request'

/** 运维监控外链 */
export interface OpsMonitoringLink {
  id: string
  title: string
  description: string
  url: string
  embedUrl?: string
  external: boolean
}

/**
 * 获取 Prometheus / Grafana 跳转链接
 */
export async function fetchMonitoringLinks(): Promise<OpsMonitoringLink[]> {
  return api.get<OpsMonitoringLink[]>('/ops/monitoring-links')
}
