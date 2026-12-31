import assert from 'node:assert/strict'
import test from 'node:test'
import { messageFor, notifyBookedTruck, notifyCustomer } from '../notify.js'

const job = { status: 'ACCEPTED', customerId: 'c', providerId: 'p', make: 'Toyota', model: 'Camry', pickupName: 'Moncton', dropoffName: 'Salisbury' }

function fakes(devices) {
  const sent = []
  const deleted = []
  const db = {
    collection: () => ({
      get: async () => ({
        empty: devices.length === 0,
        docs: devices.map((d) => ({ id: d.id, data: () => d, ref: { delete: async () => deleted.push(d.id) } })),
      }),
    }),
    doc: () => ({ get: async () => ({ data: () => ({ businessName: 'Beer Towing' }) }) }),
  }
  const messaging = {
    sendEach: async (messages) => {
      sent.push(...messages)
      return { responses: messages.map((m) => (m.fid === 'old' ? { error: { code: 'messaging/registration-token-not-registered' } } : {})) }
    },
  }
  return { db, messaging, sent, deleted }
}

test('every step the customer is told of has words in both languages', () => {
  for (const status of ['DECLINED', 'ACCEPTED', 'EN_ROUTE', 'AT_PICKUP', 'LOADED', 'IN_TRANSIT', 'ARRIVED', 'DELIVERED']) {
    for (const language of ['en', 'fr']) assert.ok(messageFor({ ...job, status }, 'Beer Towing', language).title, `${status} ${language}`)
  }
  for (const status of ['OPEN', 'CANCELLED', 'EXPIRED']) assert.equal(messageFor({ ...job, status }, '', 'en'), null)
})

test('each phone is written to in its own language and addressed its own way', async () => {
  const f = fakes([{ id: 'a', platform: 'ANDROID', language: 'fr' }, { id: 'i', platform: 'IOS' }, { id: 'old', platform: 'ANDROID' }])
  await notifyCustomer({ ...job, status: 'OPEN' }, job, 'j', f)
  assert.deepEqual(f.sent.map((m) => [m.fid, m.token, m.notification.title, m.data.jobId]), [
    ['a', undefined, 'Demande acceptée', 'j'],
    [undefined, 'i', 'Request accepted', 'j'],
    ['old', undefined, 'Request accepted', 'j'],
  ])
  assert.deepEqual(f.deleted, ['old'])
})

test('a change that is not of status says nothing', async () => {
  const f = fakes([{ id: 'a', platform: 'ANDROID' }])
  await notifyCustomer(job, { ...job, rating: 5 }, 'j', f)
  assert.equal(f.sent.length, 0)
})

test('only a booked truck hears of a new request', async () => {
  const phones = fakes([{ id: 'a', platform: 'ANDROID', language: 'en' }])
  await notifyBookedTruck({ ...job, status: 'OPEN', offeredTo: '' }, 'j', phones)
  assert.equal(phones.sent.length, 0)

  await notifyBookedTruck({ ...job, status: 'OPEN', offeredTo: 'p' }, 'j', phones)
  assert.equal(phones.sent[0].notification.title, 'New booking request')
  assert.deepEqual(phones.sent[0].data, { jobId: 'j' })
})
