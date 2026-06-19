import { describe, it, expect, vi } from 'vitest'

describe('useExcelExport', () => {
  it('exporting 初始为 false', async () => {
    const { useExcelExport } = await import('../useExcelExport')
    const { exporting } = useExcelExport()
    expect(exporting.value).toBe(false)
  })

  it('exportSvg 当 graphEl 为 null 时返回 undefined', async () => {
    const { useExcelExport } = await import('../useExcelExport')
    const { exportSvg } = useExcelExport()
    const result = await exportSvg({ value: null })
    expect(result).toBeUndefined()
  })
})
