// Security-rule tests for the cloud copy of study sessions (users/{uid}/sessions and
// users/{uid}/settings). They run ONLY against the local Firestore emulator (project id
// "zenith-rules-test"); nothing here touches a real Firebase project.
//
// Everything here is private to the owner: nobody else can read, write or delete it, and the
// document shape and sizes are fixed so the collection cannot be used to store arbitrary data.

import { test, before, after, beforeEach } from 'node:test'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, join } from 'node:path'
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from '@firebase/rules-unit-testing'
import { doc, getDoc, setDoc, deleteDoc, collection, getDocs } from 'firebase/firestore'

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

const alice = () => env.authenticatedContext('alice').firestore()
const bob = () => env.authenticatedContext('bob').firestore()
const anon = () => env.unauthenticatedContext().firestore()

const sessionRef = (db, uid, key) => doc(db, 'users', uid, 'sessions', key)
const settingsRef = (db, uid, id = 'main') => doc(db, 'users', uid, 'settings', id)

const KEY = 'c1f6a9e2-1111-4222-8333-444455556666_0'

function session(over = {}) {
  const data = {
    category: 'DSA',
    durationSeconds: 1800,
    startTime: 1760000000000,
    endTime: 1760001800000,
    note: 'chapter 4',
    date: '2026-10-09',
    zoneId: 'Asia/Kolkata',
    interrupted: false,
    clientSessionId: 'c1f6a9e2-1111-4222-8333-444455556666',
    segmentIndex: 0,
    updatedAt: 1760001800000,
    schemaVersion: 1,
    ...over,
  }
  for (const k of Object.keys(data)) if (data[k] === undefined) delete data[k]
  return data
}

function settings(over = {}) {
  const data = { categories: 'Maths\nArt', goalMinutes: 90, updatedAt: 1760001800000, schemaVersion: 1, ...over }
  for (const k of Object.keys(data)) if (data[k] === undefined) delete data[k]
  return data
}

async function seed(ref, data) {
  await env.withSecurityRulesDisabled(async (ctx) => { await setDoc(ref(ctx.firestore()), data) })
}

// ── Who may read and write ─────────────────────────────────────────────

test('the owner can write and read their own session', async () => {
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session()))
  await assertSucceeds(getDoc(sessionRef(alice(), 'alice', KEY)))
  await assertSucceeds(getDocs(collection(alice(), 'users', 'alice', 'sessions')))
})

test('another user can neither read nor write someone else sessions', async () => {
  await seed((db) => sessionRef(db, 'alice', KEY), session())
  await assertFails(getDoc(sessionRef(bob(), 'alice', KEY)))
  await assertFails(getDocs(collection(bob(), 'users', 'alice', 'sessions')))
  await assertFails(setDoc(sessionRef(bob(), 'alice', KEY), session()))
  await assertFails(deleteDoc(sessionRef(bob(), 'alice', KEY)))
})

test('signed-out users cannot access sessions', async () => {
  await seed((db) => sessionRef(db, 'alice', KEY), session())
  await assertFails(getDoc(sessionRef(anon(), 'alice', KEY)))
  await assertFails(setDoc(sessionRef(anon(), 'alice', KEY), session()))
})

test('the owner can replace a session (edit, delete marker, undo) and delete it', async () => {
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session()))
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ note: 'edited', updatedAt: 1760009999999 })))
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ deletedAt: 1760009999999 })))
  await assertSucceeds(deleteDoc(sessionRef(alice(), 'alice', KEY)))
})

// ── Shape of a session ─────────────────────────────────────────────────

test('extra fields are rejected', async () => {
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ email: 'a@example.com' })))
})

test('required fields cannot be left out', async () => {
  for (const field of ['category', 'durationSeconds', 'startTime', 'endTime', 'note', 'date', 'zoneId', 'interrupted', 'segmentIndex', 'updatedAt', 'schemaVersion']) {
    await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ [field]: undefined })))
  }
})

test('a note of 500 characters is accepted, 501 is not', async () => {
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ note: 'x'.repeat(500) })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ note: 'x'.repeat(501) })))
})

test('notes in other scripts and with emoji follow the same limit the app enforces', async () => {
  // The app counts UTF-16 units (Kotlin String.length), at most 500. The rules must accept everything the app can send.
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ note: 'न'.repeat(500) })))
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ note: '😀'.repeat(250) })))   // 250 emoji = 500 UTF-16 units
})

test('an empty note is fine, a blank category is not', async () => {
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ note: '' })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ category: '' })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ category: 'x'.repeat(21) })))
})

test('a segment cannot be longer than 12 hours or negative', async () => {
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', KEY), session({ durationSeconds: 43200 })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ durationSeconds: 43201 })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ durationSeconds: -1 })))
})

test('times must be ordered and the date must look like a date', async () => {
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ startTime: 1760001800000, endTime: 1760000000000 })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ date: 'yesterday' })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ date: '2026-1-9' })))
})

test('types are enforced', async () => {
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ interrupted: 'no' })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ durationSeconds: '600' })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ segmentIndex: 401 })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ schemaVersion: 2 })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', KEY), session({ deletedAt: 'now' })))
})

// ── Document keys ──────────────────────────────────────────────────────

test('the key must equal clientSessionId_segmentIndex', async () => {
  await assertFails(setDoc(sessionRef(alice(), 'alice', 'something-else_0'), session()))
  await assertFails(setDoc(sessionRef(alice(), 'alice', 'c1f6a9e2-1111-4222-8333-444455556666_1'), session()))
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', 'c1f6a9e2-1111-4222-8333-444455556666_2'), session({ segmentIndex: 2 })))
})

test('legacy rows without a clientSessionId use an L-prefixed start time key', async () => {
  await assertSucceeds(setDoc(sessionRef(alice(), 'alice', 'L1760000000000'), session({ clientSessionId: undefined })))
  await assertFails(setDoc(sessionRef(alice(), 'alice', 'random'), session({ clientSessionId: undefined })))
})

// ── Settings ───────────────────────────────────────────────────────────

test('the owner can write settings; others cannot', async () => {
  await assertSucceeds(setDoc(settingsRef(alice(), 'alice'), settings()))
  await assertSucceeds(getDoc(settingsRef(alice(), 'alice')))
  await assertFails(getDoc(settingsRef(bob(), 'alice')))
  await assertFails(setDoc(settingsRef(bob(), 'alice'), settings()))
  await assertFails(getDoc(settingsRef(anon(), 'alice')))
})

test('settings shape is enforced', async () => {
  await assertFails(setDoc(settingsRef(alice(), 'alice', 'other'), settings()))
  await assertFails(setDoc(settingsRef(alice(), 'alice'), settings({ extra: 1 })))
  await assertFails(setDoc(settingsRef(alice(), 'alice'), settings({ categories: ['Maths'] })))
  await assertFails(setDoc(settingsRef(alice(), 'alice'), settings({ categories: undefined })))
})

test('the subject list is capped at 1050 characters (50 names of 20 characters and the separators)', async () => {
  await assertSucceeds(setDoc(settingsRef(alice(), 'alice'), settings({ categories: '' })))
  await assertSucceeds(setDoc(settingsRef(alice(), 'alice'), settings({ categories: 'x'.repeat(1050) })))
  await assertFails(setDoc(settingsRef(alice(), 'alice'), settings({ categories: 'x'.repeat(1051) })))
})

test('the goal must be 5 to 720 minutes, or absent', async () => {
  await assertSucceeds(setDoc(settingsRef(alice(), 'alice'), settings({ goalMinutes: 5 })))
  await assertSucceeds(setDoc(settingsRef(alice(), 'alice'), settings({ goalMinutes: 720 })))
  await assertSucceeds(setDoc(settingsRef(alice(), 'alice'), settings({ goalMinutes: undefined })))
  await assertFails(setDoc(settingsRef(alice(), 'alice'), settings({ goalMinutes: 4 })))
  await assertFails(setDoc(settingsRef(alice(), 'alice'), settings({ goalMinutes: 721 })))
})

// ── The rest stays closed ──────────────────────────────────────────────

test('nothing else under users/{uid} can be written, and the user document itself stays locked', async () => {
  await assertFails(setDoc(doc(alice(), 'users', 'alice'), { email: 'a@example.com' }))
  await assertFails(setDoc(doc(alice(), 'users', 'alice', 'other', 'x'), { a: 1 }))
})

// ── Account deletion: exactly what the app removes ─────────────────────

test('the owner can delete every kind of document the account deletion removes, even ones that do not exist', async () => {
  await seed((db) => sessionRef(db, 'alice', KEY), session())
  await seed((db) => settingsRef(db, 'alice'), settings())
  await assertSucceeds(deleteDoc(sessionRef(alice(), 'alice', KEY)))
  await assertSucceeds(deleteDoc(settingsRef(alice(), 'alice')))
  await assertSucceeds(deleteDoc(doc(alice(), 'users', 'alice')))                                   // an old document, if any
  await assertSucceeds(deleteDoc(doc(alice(), 'leaderboard', '2026-10-09', 'entries', 'alice')))     // no entry there: still fine
  await assertSucceeds(deleteDoc(doc(alice(), 'leaderboard', 'allTime', 'entries', 'alice')))
})

test('nobody can delete another account data', async () => {
  await seed((db) => sessionRef(db, 'alice', KEY), session())
  await assertFails(deleteDoc(sessionRef(bob(), 'alice', KEY)))
  await assertFails(deleteDoc(settingsRef(bob(), 'alice')))
  await assertFails(deleteDoc(doc(bob(), 'users', 'alice')))
  await assertFails(deleteDoc(doc(bob(), 'leaderboard', 'allTime', 'entries', 'alice')))
  await assertFails(deleteDoc(doc(anon(), 'leaderboard', 'allTime', 'entries', 'alice')))
})

test('the owner can list their sessions page by page (the deletion reads before it deletes)', async () => {
  await seed((db) => sessionRef(db, 'alice', KEY), session())
  await assertSucceeds(getDocs(collection(alice(), 'users', 'alice', 'sessions')))
})
