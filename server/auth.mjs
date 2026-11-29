import { betterAuth } from 'better-auth'
import { openDatabase } from './db/database.mjs'

let authInstance

export function getAuth() {
  if (authInstance) return authInstance
  const secret = process.env.AUTH_SECRET
  if (!secret || secret.length < 32) {
    throw new Error('AUTH_SECRET must be configured with at least 32 characters before authentication can start.')
  }

  const port = Number.parseInt(process.env.PORT ?? '3001', 10)
  const baseURL = process.env.BETTER_AUTH_URL ?? `http://localhost:${port}`
  const trustedOrigins = (process.env.CORS_ALLOWED_ORIGINS ?? 'http://localhost:5173')
    .split(',').map(value => value.trim()).filter(Boolean)

  authInstance = betterAuth({
    appName: 'TUBEMIND AI',
    baseURL,
    secret,
    database: openDatabase(),
    trustedOrigins,
    emailAndPassword: {
      enabled: true,
      minPasswordLength: 12,
      maxPasswordLength: 128,
      revokeSessionsOnPasswordReset: true,
    },
    session: {
      expiresIn: 60 * 60 * 24 * 7,
      updateAge: 60 * 60 * 24,
      cookieCache: { enabled: false },
    },
    rateLimit: {
      enabled: true,
      window: 60,
      max: 10,
    },
    advanced: {
      useSecureCookies: process.env.NODE_ENV === 'production',
      defaultCookieAttributes: {
        httpOnly: true,
        sameSite: 'lax',
        secure: process.env.NODE_ENV === 'production',
        path: '/',
      },
    },
  })
  return authInstance
}
