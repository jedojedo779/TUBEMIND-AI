import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from '../index.mjs'

async function withServer(run, options) {
  const server = createServer(options)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  const address = server.address()
  try {
    await run(`http://127.0.0.1:${address.port}`)
  } finally {
    await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()))
  }
}

test('health endpoint returns service status without secrets', async () => {
  await withServer(async base => {
    const response = await fetch(`${base}/api/health`)
    assert.equal(response.status, 200)
    assert.deepEqual(await response.json(), { status: 'ok', service: 'tubemind-api', version: '0.2.0' })
    assert.equal(response.headers.get('cache-control'), 'no-store')
  })
})

test('provider catalog exposes capability metadata but no credentials', async () => {
  await withServer(async base => {
    const response = await fetch(`${base}/api/v1/providers`)
    const body = await response.json()
    assert.equal(response.status, 200)
    assert.ok(body.providers.length >= 1)
    assert.ok(body.providers.every(provider => provider.availability === 'planned'))
    assert.equal(JSON.stringify(body).includes('API_KEY'), false)
    assert.equal(JSON.stringify(body).includes('secret'), false)
  })
})

test('rejects unknown browser origins', async () => {
  await withServer(async base => {
    const response = await fetch(`${base}/api/health`, { headers: { Origin: 'https://untrusted.example' } })
    assert.equal(response.status, 403)
    assert.equal((await response.json()).error.code, 'ORIGIN_NOT_ALLOWED')
  })
})

test('does not allow unsupported methods or unknown routes', async () => {
  await withServer(async base => {
    const post = await fetch(`${base}/api/health`, { method: 'POST' })
    assert.equal(post.status, 405)
    const missing = await fetch(`${base}/missing`)
    assert.equal(missing.status, 404)
  })
})

test('authentication routes stay closed until a strong server secret is configured', async () => {
  const previous = process.env.AUTH_SECRET
  delete process.env.AUTH_SECRET
  try {
    await withServer(async base => {
      const response = await fetch(`${base}/api/auth/sign-in/email`, { method: 'POST' })
      assert.equal(response.status, 503)
      assert.equal((await response.json()).error.code, 'AUTH_NOT_CONFIGURED')
    })
  } finally {
    if (previous === undefined) delete process.env.AUTH_SECRET
    else process.env.AUTH_SECRET = previous
  }
})

test('applies a per-client request limit', async () => {
  await withServer(async base => {
    let last
    for (let index = 0; index < 91; index += 1) last = await fetch(`${base}/api/health`)
    assert.equal(last.status, 429)
  }, { clock: () => 10_000 })
})
