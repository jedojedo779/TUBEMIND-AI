import { createServer as createHttpServer } from 'node:http'
import { pathToFileURL } from 'node:url'
import { listProviders } from './providers/registry.mjs'

const MAX_REQUESTS_PER_WINDOW = 90
const WINDOW_MS = 60_000

function json(res, status, payload, origin) {
  res.writeHead(status, {
    'content-type': 'application/json; charset=utf-8',
    'cache-control': 'no-store',
    'x-content-type-options': 'nosniff',
    'referrer-policy': 'no-referrer',
    'x-frame-options': 'DENY',
    ...(origin ? {
      'access-control-allow-origin': origin,
      'vary': 'Origin',
      'access-control-allow-methods': 'GET, OPTIONS',
      'access-control-allow-headers': 'Content-Type',
    } : {}),
  })
  res.end(status === 204 ? undefined : JSON.stringify(payload))
}

export function createServer({ allowedOrigins = ['http://localhost:5173'], clock = () => Date.now() } = {}) {
  const limits = new Map()
  const allowed = new Set(allowedOrigins)
  return createHttpServer((req, res) => {
    const origin = req.headers.origin
    if (origin && !allowed.has(origin)) {
      return json(res, 403, { error: { code: 'ORIGIN_NOT_ALLOWED', message: 'This origin is not allowed.' } })
    }
    const corsOrigin = origin && allowed.has(origin) ? origin : undefined
    if (req.method === 'OPTIONS') {
      if (!corsOrigin) return json(res, 204, {})
      res.writeHead(204, {
        'access-control-allow-origin': corsOrigin,
        'access-control-allow-methods': 'GET, OPTIONS',
        'access-control-allow-headers': 'Content-Type',
        'access-control-max-age': '600',
        vary: 'Origin',
      })
      return res.end()
    }

    const now = clock()
    const key = req.socket.remoteAddress ?? 'unknown'
    if (limits.size > 10_000) {
      for (const [client, entry] of limits) {
        if (now - entry.startedAt >= WINDOW_MS) limits.delete(client)
      }
    }
    const current = limits.get(key)
    if (!current || now - current.startedAt >= WINDOW_MS) {
      limits.set(key, { startedAt: now, count: 1 })
    } else {
      current.count += 1
      if (current.count > MAX_REQUESTS_PER_WINDOW) {
        return json(res, 429, { error: { code: 'RATE_LIMITED', message: 'Too many requests. Try again shortly.' } }, corsOrigin)
      }
    }

    const pathname = new URL(req.url ?? '/', 'http://localhost').pathname
    if (req.method === 'GET' && pathname === '/api/health') {
      return json(res, 200, { status: 'ok', service: 'tubemind-api', version: '0.1.0' }, corsOrigin)
    }
    if (req.method === 'GET' && pathname === '/api/v1/providers') {
      return json(res, 200, { providers: listProviders(), note: 'Catalog only: no AI provider is connected or enabled.' }, corsOrigin)
    }
    if (req.method !== 'GET') {
      return json(res, 405, { error: { code: 'METHOD_NOT_ALLOWED', message: 'Only GET and OPTIONS are supported.' } }, corsOrigin)
    }
    return json(res, 404, { error: { code: 'NOT_FOUND', message: 'Route not found.' } }, corsOrigin)
  })
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number.parseInt(process.env.PORT ?? '3001', 10)
  const host = process.env.HOST ?? '0.0.0.0'
  const allowedOrigins = (process.env.CORS_ALLOWED_ORIGINS ?? 'http://localhost:5173')
    .split(',').map(value => value.trim()).filter(Boolean)
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    throw new Error('PORT must be a valid TCP port between 1 and 65535.')
  }
  const server = createServer({ allowedOrigins })
  server.listen(port, host, () => {
    process.stdout.write(`TUBEMIND API listening on ${host}:${port}\n`)
  })
  for (const signal of ['SIGINT', 'SIGTERM']) {
    process.on(signal, () => server.close(() => process.exit(0)))
  }
}
