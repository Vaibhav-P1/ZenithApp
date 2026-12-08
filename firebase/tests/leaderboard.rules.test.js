// Security-rule tests for Zenith. They run ONLY against the local Firestore emulator
// (project id "zenith-rules-test"); nothing here touches a real Firebase project.
//
// The rules are guard rails, not tamper-proofing: the totals are written by the app, so a modified
// client can still claim anything the rules allow. These tests pin down exactly what is allowed.

import { test, before, after, beforeEach } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, join } from 'node:path'
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from '@firebase/rules-unit-testing'
import {
  doc, getDoc, setDoc, deleteDoc, collection, getDocs, query, orderBy, limit,
  serverTimestamp, Timestamp, writeBatch,
} from 'firebase/firestore'

const here = dirname(fileURLToPath(import.meta.url))
let env

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'zenith-rules-test',
    firestore: { rules: readFileSync(join(here, '..', 'firestore.rules'), 'utf8') },
  })
})
after(async () => { await env.cleanup() })
beforeEach(async () => { await env.clearFirestore() })

const now = new Date()
const year = now.getUTCFullYear()
const dailyKey = now.toISOString().slice(0, 10)
const monthlyKey = now.toISOString().slice(0, 7)
const weeklyKey = `${year}-W20`
const HOUR = 3600 * 1000

const KEYS = { DAILY: dailyKey, WEEKLY: weeklyKey, MONTHLY: monthlyKey, ALL_TIME: 'allTime' }

const entryRef = (db, key, uid) => doc(db, 'leaderboard', key, 'entries', uid)

function entry(uid, over = {}, period = 'DAILY') {
  const data = {
    userId: uid,
    displayName: 'Alice',
    photoInitial: 'A',
    totalSeconds: 600,
    periodType: period,
    periodKey: KEYS[period],
    schemaVersion: 2,
    allowDecrease: false,
    updatedAt: serverTimestamp(),
    ...(period === 'ALL_TIME' ? {} : { expireAt: Timestamp.fromMillis(Date.now() + 8 * 24 * HOUR) }),
    ...over,
  }
  for (const k of Object.keys(data)) if (data[k] === undefined) delete data[k]
  return data
}

const alice = () => env.authenticatedContext('alice').firestore()
const bob = () => env.authenticatedContext('bob').firestore()
const anon = () => env.unauthenticatedContext().firestore()

// Put a document in place without going through the rules (state before the write under test).
async function seed(key, uid, data) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(entryRef(ctx.firestore(), key, uid), data)
  })
}

// ── Who may read and write ─────────────────────────────────────────────

test('signed-out users can neither read nor write the leaderboard', async () => {
  await seed(dailyKey, 'alice', { userId: 'alice', totalSeconds: 5 })
  await assertFails(getDoc(entryRef(anon(), dailyKey, 'alice')))
  await assertFails(setDoc(entryRef(anon(), dailyKey, 'alice'), entry('alice')))
})

test('any signed-in user can read entries, including the top-50 style query', async () => {
  await seed(dailyKey, 'alice', { userId: 'alice', totalSeconds: 5 })
  await assertSucceeds(getDoc(entryRef(bob(), dailyKey, 'alice')))
  const q = query(collection(bob(), 'leaderboard', dailyKey, 'entries'), orderBy('totalSeconds', 'desc'), limit(50))
  await assertSucceeds(getDocs(q))
})

test('a user can create their own entry for every period type', async () => {
  for (const period of Object.keys(KEYS)) {
    await assertSucceeds(setDoc(entryRef(alice(), KEYS[period], 'alice'), entry('alice', {}, period)))
  }
})

test('a user cannot write another user entry, nor claim another userId', async () => {
  await assertFails(setDoc(entryRef(bob(), dailyKey, 'alice'), entry('alice')))
  await assertFails(setDoc(entryRef(bob(), dailyKey, 'bob'), entry('alice')))
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('bob')))
})

test('a write that account A queued while account B is signed in is rejected', async () => {
  // Firestore sends queued writes with whoever is signed in at send time.
  await assertFails(setDoc(entryRef(bob(), dailyKey, 'alice'), entry('alice', { totalSeconds: 999 })))
})

test('nothing outside the leaderboard entry path can be written', async () => {
  await assertFails(setDoc(doc(alice(), 'leaderboard', dailyKey), { x: 1 }))
  await assertFails(setDoc(doc(alice(), 'misc', 'alice'), { x: 1 }))
  await assertFails(setDoc(doc(alice(), 'leaderboard', dailyKey, 'other', 'alice'), entry('alice')))
})

// ── Shape of the document ──────────────────────────────────────────────

test('extra fields are rejected, so no e-mail or other personal data can be stored', async () => {
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { email: 'a@example.com' })))
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { notes: 'x' })))
})

test('required fields cannot be left out', async () => {
  for (const field of ['userId', 'displayName', 'photoInitial', 'totalSeconds', 'periodType', 'periodKey', 'schemaVersion', 'allowDecrease', 'updatedAt']) {
    await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { [field]: undefined })))
  }
})

test('field types and lengths are enforced', async () => {
  const ref = () => entryRef(alice(), dailyKey, 'alice')
  await assertFails(setDoc(ref(), entry('alice', { totalSeconds: '600' })))
  await assertFails(setDoc(ref(), entry('alice', { totalSeconds: 1.5 })))
  await assertFails(setDoc(ref(), entry('alice', { totalSeconds: -1 })))
  await assertFails(setDoc(ref(), entry('alice', { displayName: '' })))
  await assertFails(setDoc(ref(), entry('alice', { displayName: 'x'.repeat(41) })))
  await assertSucceeds(setDoc(ref(), entry('alice', { displayName: 'x'.repeat(40) })))
  await assertFails(setDoc(ref(), entry('alice', { photoInitial: 'abc' })))
  await assertFails(setDoc(ref(), entry('alice', { allowDecrease: 'yes' })))
  await assertFails(setDoc(ref(), entry('alice', { schemaVersion: 1 })))
  await assertFails(setDoc(ref(), entry('alice', { periodType: 'YEARLY' })))
})

test('updatedAt must be the server time, not a client-chosen time', async () => {
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { updatedAt: Timestamp.fromMillis(Date.now()) })))
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { updatedAt: Date.now() })))
})

// ── Ceilings per period ───────────────────────────────────────────────

test('a day cannot hold more than 24 hours, a week more than 7 days, a month more than 31 days', async () => {
  await assertSucceeds(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { totalSeconds: 86400 })))
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { totalSeconds: 86401 })))
  await assertSucceeds(setDoc(entryRef(alice(), weeklyKey, 'alice'), entry('alice', { totalSeconds: 604800 }, 'WEEKLY')))
  await assertFails(setDoc(entryRef(alice(), weeklyKey, 'alice'), entry('alice', { totalSeconds: 604801 }, 'WEEKLY')))
  await assertSucceeds(setDoc(entryRef(alice(), monthlyKey, 'alice'), entry('alice', { totalSeconds: 2678400 }, 'MONTHLY')))
  await assertFails(setDoc(entryRef(alice(), monthlyKey, 'alice'), entry('alice', { totalSeconds: 2678401 }, 'MONTHLY')))
})

test('all-time cannot exceed the seconds elapsed since the app existed', async () => {
  const sinceJan2026 = Math.floor((Date.now() - Date.UTC(2026, 0, 1)) / 1000)
  await assertSucceeds(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: 1000 }, 'ALL_TIME')))
  await assertFails(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: sinceJan2026 + 100000 }, 'ALL_TIME')))
  await assertFails(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: 10_000_000_000 }, 'ALL_TIME')))
})

// ── Period keys ───────────────────────────────────────────────────────

test('the stored periodKey must equal the document path and fit the period type', async () => {
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { periodKey: '2026-10-10' })))
  await assertFails(setDoc(entryRef(alice(), 'banana', 'alice'), entry('alice', { periodKey: 'banana' })))
  await assertFails(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { periodKey: 'allTime' }, 'DAILY')))
  await assertFails(setDoc(entryRef(alice(), dailyKey, 'alice'), entry('alice', { periodType: 'ALL_TIME' })))
})

test('keys for years far from today are rejected', async () => {
  const far = `${year + 5}-01-01`
  await assertFails(setDoc(entryRef(alice(), far, 'alice'), entry('alice', { periodKey: far })))
})

// ── Expiry metadata ───────────────────────────────────────────────────

test('expireAt is optional metadata with sane bounds', async () => {
  const ref = () => entryRef(alice(), dailyKey, 'alice')
  await assertSucceeds(setDoc(ref(), entry('alice', { expireAt: undefined })))
  await assertFails(setDoc(ref(), entry('alice', { expireAt: Timestamp.fromMillis(Date.now() - HOUR) })))
  await assertFails(setDoc(ref(), entry('alice', { expireAt: Timestamp.fromMillis(Date.now() + 500 * 24 * HOUR) })))
  await assertFails(setDoc(ref(), entry('alice', { expireAt: 'soon' })))
  await assertFails(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { expireAt: Timestamp.fromMillis(Date.now() + 24 * HOUR) }, 'ALL_TIME')))
})

// Regression (2026-12-08): app versions up to v3 set the monthly expireAt to the start of the month
// 14 months ahead (up to ~428 days away), and one refused entry fails the whole four-period batch,
// so no total reached the board outside the last days of each month. Those installs must work.
test('the four-period batch of app v3 (monthly expiry up to 428 days away) is accepted', async () => {
  const days = (n) => Timestamp.fromMillis(Date.now() + n * 24 * HOUR)
  const db = alice()
  const batch = writeBatch(db)
  batch.set(entryRef(db, dailyKey, 'alice'), entry('alice', { expireAt: days(9) }, 'DAILY'))
  batch.set(entryRef(db, weeklyKey, 'alice'), entry('alice', { expireAt: days(49) }, 'WEEKLY'))
  batch.set(entryRef(db, monthlyKey, 'alice'), entry('alice', { expireAt: days(428) }, 'MONTHLY'))
  batch.set(entryRef(db, 'allTime', 'alice'), entry('alice', {}, 'ALL_TIME'))
  await assertSucceeds(batch.commit())
  await assertFails(setDoc(entryRef(alice(), monthlyKey, 'alice'), entry('alice', { expireAt: days(451) }, 'MONTHLY')))
})

// ── Updates: growth, decreases, old documents ─────────────────────────

const oldStamp = () => Timestamp.fromMillis(Date.now() - 10 * 1000)

test('a total can only grow about as fast as real time plus one long session', async () => {
  await seed(weeklyKey, 'alice', { ...entry('alice', { totalSeconds: 100, updatedAt: oldStamp() }, 'WEEKLY') })
  await assertSucceeds(setDoc(entryRef(alice(), weeklyKey, 'alice'), entry('alice', { totalSeconds: 100 + 40000 }, 'WEEKLY')))
  await seed(weeklyKey, 'alice', { ...entry('alice', { totalSeconds: 100, updatedAt: oldStamp() }, 'WEEKLY') })
  await assertFails(setDoc(entryRef(alice(), weeklyKey, 'alice'), entry('alice', { totalSeconds: 100 + 100000 }, 'WEEKLY')))
})

test('a decrease needs allowDecrease, which protects against accidental loss', async () => {
  await seed('allTime', 'alice', { ...entry('alice', { totalSeconds: 5000, updatedAt: oldStamp() }, 'ALL_TIME') })
  await assertFails(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: 600 }, 'ALL_TIME')))
  await assertSucceeds(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: 600, allowDecrease: true }, 'ALL_TIME')))
})

test('a document from before schema 2 can still be updated, and its decreases are still guarded', async () => {
  await seed('allTime', 'alice', { displayName: 'Alice', photoInitial: 'A', totalSeconds: 9000, userId: 'alice', updatedAt: 1700000000000 })
  await assertFails(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: 600 }, 'ALL_TIME')))
  await assertSucceeds(setDoc(entryRef(alice(), 'allTime', 'alice'), entry('alice', { totalSeconds: 9500 }, 'ALL_TIME')))
})

// ── Batches, as the app sends them ────────────────────────────────────

test('the app four-period batch is accepted as one unit', async () => {
  const db = alice()
  const batch = writeBatch(db)
  for (const period of Object.keys(KEYS)) batch.set(entryRef(db, KEYS[period], 'alice'), entry('alice', {}, period))
  await assertSucceeds(batch.commit())
})

test('one invalid document makes the whole batch fail, so nothing is half written', async () => {
  const db = alice()
  const batch = writeBatch(db)
  batch.set(entryRef(db, dailyKey, 'alice'), entry('alice'))
  batch.set(entryRef(db, weeklyKey, 'alice'), entry('alice', { totalSeconds: 604801 }, 'WEEKLY'))
  await assertFails(batch.commit())
  await env.withSecurityRulesDisabled(async (ctx) => {
    assert.equal((await getDoc(entryRef(ctx.firestore(), dailyKey, 'alice'))).exists(), false)
  })
})

// ── Deleting ─────────────────────────────────────────────────────────

test('a user can delete only their own entry; there is no bulk or anonymous delete', async () => {
  await seed(dailyKey, 'alice', { userId: 'alice', totalSeconds: 5 })
  await seed(dailyKey, 'bob', { userId: 'bob', totalSeconds: 5 })
  await assertFails(deleteDoc(entryRef(anon(), dailyKey, 'alice')))
  await assertFails(deleteDoc(entryRef(bob(), dailyKey, 'alice')))
  await assertSucceeds(deleteDoc(entryRef(alice(), dailyKey, 'alice')))
})

// ── users/{uid}: nothing is written any more ──────────────────────────

test('users/{uid} can be read and deleted by its owner but never written, so no e-mail can be stored', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users', 'alice'), { displayName: 'Alice', email: 'old@example.com' })
  })
  await assertSucceeds(getDoc(doc(alice(), 'users', 'alice')))
  await assertFails(getDoc(doc(bob(), 'users', 'alice')))
  await assertFails(getDoc(doc(anon(), 'users', 'alice')))
  await assertFails(setDoc(doc(alice(), 'users', 'alice'), { displayName: 'Alice', email: 'a@example.com' }))
  await assertFails(setDoc(doc(alice(), 'users', 'carol'), { displayName: 'x' }))
  await assertFails(deleteDoc(doc(bob(), 'users', 'alice')))
  await assertSucceeds(deleteDoc(doc(alice(), 'users', 'alice')))
})
