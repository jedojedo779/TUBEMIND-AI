import { mkdirSync, readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import Database from 'better-sqlite3'

const here = dirname(fileURLToPath(import.meta.url))
const schemaPath = resolve(here, 'schema.sql')

export function openDatabase(filename = process.env.DATABASE_PATH ?? './data/tubemind.sqlite') {
  const databasePath = resolve(filename)
  mkdirSync(dirname(databasePath), { recursive: true })
  const db = new Database(databasePath)
  db.pragma('journal_mode = WAL')
  db.pragma('foreign_keys = ON')
  db.pragma('busy_timeout = 5000')
  db.exec(readFileSync(schemaPath, 'utf8'))
  return db
}
