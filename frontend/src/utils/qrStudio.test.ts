import { describe, expect, it } from 'vitest'
import { generateBrandedQrSvg, svgToDataUri } from './qrStudio'

describe('qrStudio SVG generator', () => {
  it('embeds centered Tynko logo and custom colors when includeLogo is true', async () => {
    const svg = await generateBrandedQrSvg('https://tynko.link/demo', {
      fgColor: '#1d4ed8',
      bgColor: '#f8fafc',
      includeLogo: true,
    })

    expect(svg).toContain('<svg ')
    expect(svg).toContain('#1d4ed8')
    expect(svg).toContain('#f8fafc')
    expect(svg).toContain('qr-tynko-cyan')
    expect(svgToDataUri(svg)).toContain('data:image/svg+xml;charset=utf-8,')
  })

  it('omits logo overlay when includeLogo is false', async () => {
    const svg = await generateBrandedQrSvg('https://tynko.link/demo', {
      fgColor: '#047857',
      bgColor: '#ecfdf5',
      includeLogo: false,
    })

    expect(svg).toContain('#047857')
    expect(svg).not.toContain('qr-tynko-cyan')
  })
})
