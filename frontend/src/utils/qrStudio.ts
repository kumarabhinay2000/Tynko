import QRCode from 'qrcode'

export interface QrColorPreset {
  id: string
  label: string
  fgColor: string
  bgColor: string
}

export const QR_COLOR_PRESETS: QrColorPreset[] = [
  { id: 'midnight', label: 'Midnight', fgColor: '#0f172a', bgColor: '#ffffff' },
  { id: 'tynko-blue', label: 'Tynko Blue', fgColor: '#1d4ed8', bgColor: '#f8fafc' },
  { id: 'emerald', label: 'Emerald', fgColor: '#047857', bgColor: '#ecfdf5' },
  { id: 'violet', label: 'Violet', fgColor: '#5b21b6', bgColor: '#f5f3ff' },
  { id: 'dark-neon', label: 'Dark Neon', fgColor: '#38bdf8', bgColor: '#0b1224' },
]

interface BrandedSvgOptions {
  fgColor: string
  bgColor: string
  includeLogo: boolean
}

function buildCenteredTynkoLogoOverlay(viewBoxSize: number, fgColor: string, bgColor: string): string {
  const badgeSize = Number((viewBoxSize * 0.24).toFixed(2))
  const offset = Number(((viewBoxSize - badgeSize) / 2).toFixed(2))
  const radius = Number((badgeSize * 0.24).toFixed(2))
  const strokeWidth = Number((viewBoxSize * 0.012).toFixed(3))
  const logoPadding = badgeSize * 0.14
  const logoScale = Number(((badgeSize - logoPadding * 2) / 100).toFixed(4))
  const logoX = Number((offset + logoPadding).toFixed(2))
  const logoY = Number((offset + logoPadding).toFixed(2))

  return [
    `<g shape-rendering="geometricPrecision">`,
    `  <defs>`,
    `    <linearGradient id="qr-tynko-cyan" x1="0%" y1="0%" x2="100%" y2="100%">`,
    `      <stop offset="0%" stop-color="#22d3ee" />`,
    `      <stop offset="60%" stop-color="#0ea5e9" />`,
    `      <stop offset="100%" stop-color="#2563eb" />`,
    `    </linearGradient>`,
    `    <linearGradient id="qr-tynko-blue" x1="0%" y1="0%" x2="100%" y2="100%">`,
    `      <stop offset="0%" stop-color="#38bdf8" />`,
    `      <stop offset="50%" stop-color="#2563eb" />`,
    `      <stop offset="100%" stop-color="#1d4ed8" />`,
    `    </linearGradient>`,
    `    <linearGradient id="qr-tynko-tail" x1="0%" y1="0%" x2="0%" y2="100%">`,
    `      <stop offset="0%" stop-color="#0284c7" />`,
    `      <stop offset="100%" stop-color="#1e40af" />`,
    `    </linearGradient>`,
    `  </defs>`,
    `  <rect x="${offset}" y="${offset}" width="${badgeSize}" height="${badgeSize}" rx="${radius}" fill="${bgColor}" stroke="${fgColor}" stroke-opacity="0.2" stroke-width="${strokeWidth}" />`,
    `  <g transform="translate(${logoX}, ${logoY}) scale(${logoScale})">`,
    `    <path d="M 22 26 C 22 22, 26 20, 36 20 L 60 20 C 66 20, 70 24, 68 30 C 66 36, 60 38, 52 38 L 44 38 C 36 38, 28 36, 22 32 Z" fill="url(#qr-tynko-cyan)" />`,
    `    <path d="M 44 34 L 44 64 C 44 74, 38 82, 34 82 C 32 82, 32 78, 34 72 C 36 66, 38 56, 38 46 L 38 34 Z" fill="url(#qr-tynko-tail)" />`,
    `    <path d="M 38 68 C 42 64, 50 56, 64 42 L 64 52 C 64 54, 67 55, 69 53 L 78 44 C 79 43, 80 41, 80 39 L 80 22 C 80 21, 79 20, 78 20 L 61 20 C 59 20, 57 21, 56 22 L 48 30 C 46 32, 47 35, 49 35 L 59 35 L 36 58 C 34 60, 34 64, 38 68 Z" fill="url(#qr-tynko-blue)" />`,
    `  </g>`,
    `</g>`,
  ].join('')
}

/**
 * Generates an Error-Correction-H SVG QR string and optionally embeds the Tynko logo in the center.
 */
export async function generateBrandedQrSvg(
  targetUrl: string,
  options: BrandedSvgOptions,
): Promise<string> {
  const baseSvg = await QRCode.toString(targetUrl, {
    type: 'svg',
    margin: 2,
    errorCorrectionLevel: 'H',
    color: {
      dark: options.fgColor,
      light: options.bgColor,
    },
  })

  if (!options.includeLogo) {
    return baseSvg
  }

  const viewBoxMatch = baseSvg.match(/viewBox="0 0 (\d+(?:\.\d+)?) (\d+(?:\.\d+)?)"/)
  const viewBoxSize = viewBoxMatch ? Number(viewBoxMatch[1]) : 33
  const overlay = buildCenteredTynkoLogoOverlay(viewBoxSize, options.fgColor, options.bgColor)

  return baseSvg.replace('</svg>', `${overlay}</svg>`)
}

export function svgToDataUri(svgMarkup: string): string {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svgMarkup)}`
}

export function triggerFileDownload(href: string, filename: string): void {
  const link = document.createElement('a')
  link.href = href
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
}

/**
 * Renders branded SVG markup onto an offscreen canvas to produce a crisp 1024px PNG data URL.
 */
export async function renderSvgToPngDataUrl(
  svgMarkup: string,
  targetUrl: string,
  options: BrandedSvgOptions,
  size = 1024,
): Promise<string> {
  const sizedSvg = svgMarkup.replace(
    '<svg ',
    `<svg width="${size}" height="${size}" `,
  )
  const svgUrl = svgToDataUri(sizedSvg)

  return new Promise((resolve, reject) => {
    const img = new Image()
    img.onload = () => {
      try {
        const canvas = document.createElement('canvas')
        canvas.width = size
        canvas.height = size
        const ctx = canvas.getContext('2d')
        if (!ctx) {
          throw new Error('2D canvas unavailable')
        }
        ctx.fillStyle = options.bgColor
        ctx.fillRect(0, 0, size, size)
        ctx.drawImage(img, 0, 0, size, size)
        resolve(canvas.toDataURL('image/png'))
      } catch {
        void QRCode.toDataURL(targetUrl, {
          width: size,
          margin: 2,
          errorCorrectionLevel: 'H',
          color: { dark: options.fgColor, light: options.bgColor },
        })
          .then(resolve)
          .catch(reject)
      }
    }
    img.onerror = () => {
      void QRCode.toDataURL(targetUrl, {
        width: size,
        margin: 2,
        errorCorrectionLevel: 'H',
        color: { dark: options.fgColor, light: options.bgColor },
      })
        .then(resolve)
        .catch(reject)
    }
    img.src = svgUrl
  })
}
