import assert from 'node:assert/strict'
import { test } from 'node:test'
import { LISTING_MS, removeExpiredListings } from '../expire.js'

const NOW = 10_000_000

/** Just enough of Firestore: the listings, asked for by when they set off. */
function fake(listings, changed = []) {
  const deleted = []
  const db = {
    collection: (name) => ({
      where: (field, op, value) => ({
        limit: () => ({
          get: async () => {
            assert.deepEqual([name, field, op], ['trips', 'departure', '<='])
            const docs = Object.entries(listings)
              .filter(([, trip]) => trip.departure <= value)
              .map(([id]) => ({
                updateTime: 1,
                ref: {
                  delete: async () => {
                    if (changed.includes(id)) throw new Error('changed')
                    deleted.push(id)
                  },
                },
              }))
            return { docs }
          },
        }),
      }),
    }),
  }
  return { db, deleted }
}

test('only listings an hour old go', async () => {
  const { db, deleted } = fake({
    old: { departure: NOW - LISTING_MS },
    fresh: { departure: NOW - LISTING_MS + 1 },
  })
  assert.equal(await removeExpiredListings(db, NOW), 1)
  assert.deepEqual(deleted, ['old'])
})

test('one listed again in the meantime stays', async () => {
  const { db } = fake({ again: { departure: 0 } }, ['again'])
  assert.equal(await removeExpiredListings(db, NOW), 0)
})
