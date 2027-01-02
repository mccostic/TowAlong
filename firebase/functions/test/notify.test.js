import assert from 'node:assert/strict'
import test from 'node:test'
import { messageFor, notifyBookedTruck, notifyCustomer, notifyOfQuote } from '../notify.js'

const job = { status: 'EN_ROUTE', customerId: 'c', providerId: 'p', make: 'Toyota', model: 'Camry', pickupName: 'Moncton', dropoffName: 'Salisbury' }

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
  for (const status of ['DECLINED', 'EN_ROUTE', 'AT_PICKUP', 'LOADED', 'IN_TRANSIT', 'ARRIVED', 'DELIVERED']) {
    for (const language of ['en', 'fr']) assert.ok(messageFor({ ...job, status }, 'Beer Towing', language).title, `${status} ${language}`)
  }
  for (const status of ['OPEN', 'ACCEPTED', 'CANCELLED', 'EXPIRED']) assert.equal(messageFor({ ...job, status }, '', 'en'), null)
})

test('each phone is written to in its own language and addressed its own way', async () => {
  const f = fakes([{ id: 'a', platform: 'ANDROID', language: 'fr' }, { id: 'i', platform: 'IOS' }, { id: 'old', platform: 'ANDROID' }])
  await notifyCustomer({ ...job, status: 'OPEN' }, job, 'j', f)
  assert.deepEqual(f.sent.map((m) => [m.fid, m.token, m.notification.title, m.data.jobId]), [
    ['a', undefined, 'Votre remorqueuse est en route', 'j'],
    [undefined, 'i', 'Your tow truck is on the way', 'j'],
    ['old', undefined, 'Your tow truck is on the way', 'j'],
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

test('the truck chosen is told, not the customer who chose', async () => {
  const f = fakes([{ id: 'a', platform: 'ANDROID', language: 'en' }])
  await notifyCustomer({ ...job, status: 'OPEN' }, { ...job, status: 'ACCEPTED' }, 'j', f)
  assert.equal(f.sent[0].notification.title, 'Your quote was accepted')
})

test('a customer hears of a new quote, and of one whose price changes', async () => {
  const f = fakes([{ id: 'a', platform: 'ANDROID', language: 'en' }])
  f.db.doc = () => ({ get: async () => ({ data: () => ({ status: 'OPEN', customerId: 'c' }) }) })
  const quote = { company: 'Bo Towing', priceCad: 150 }
  await notifyOfQuote(undefined, quote, 'j', f)
  await notifyOfQuote(quote, { ...quote, note: 'Soon' }, 'j', f)
  await notifyOfQuote(quote, undefined, 'j', f)
  assert.deepEqual(f.sent.map((m) => m.notification.body), ['Bo Towing: $150. Open to compare and choose.'])
})

test('a customer hears as stops before theirs come and go', async () => {
  const f = fakes([{ id: 'a', platform: 'ANDROID', language: 'en' }])
  await notifyCustomer(job, { ...job, stopsBefore: 2 }, 'j', f)
  await notifyCustomer({ ...job, stopsBefore: 2 }, { ...job, stopsBefore: 1 }, 'j', f)
  await notifyCustomer({ ...job, stopsBefore: 1 }, { ...job, stopsBefore: 0 }, 'j', f)
  assert.deepEqual(f.sent.map((m) => m.notification.title), ['Your driver is making a stop first', 'Your driver is getting closer', 'You are next'])
})
