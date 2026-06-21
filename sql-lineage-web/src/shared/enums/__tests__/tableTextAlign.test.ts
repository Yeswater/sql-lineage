import { describe, expect, it } from 'vitest'
import {
  TableTextAlign,
  TABLE_BODY_ALIGN_DEFAULT,
  TABLE_HEADER_ALIGN_DEFAULT,
  parseTableTextAlign,
  tableTextAlignToCss
} from '../tableTextAlign'

describe('tableTextAlign', () => {
  it('parseTableTextAlign 应识别合法枚举', () => {
    expect(parseTableTextAlign('CENTER', TABLE_HEADER_ALIGN_DEFAULT)).toBe(TableTextAlign.CENTER)
    expect(parseTableTextAlign('LEFT', TABLE_BODY_ALIGN_DEFAULT)).toBe(TableTextAlign.LEFT)
  })

  it('parseTableTextAlign 非法值应回退默认', () => {
    expect(parseTableTextAlign('invalid', TABLE_HEADER_ALIGN_DEFAULT)).toBe(TABLE_HEADER_ALIGN_DEFAULT)
  })

  it('tableTextAlignToCss 应输出 css 关键字', () => {
    expect(tableTextAlignToCss(TableTextAlign.RIGHT)).toBe('right')
  })
})
