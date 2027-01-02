// Records on a company whether it is on a job and what room it has left, which security rules can't find out by
// themselves; and on each of its jobs how many stops the truck makes before theirs.

// As Job.keepsBusy and Job.isAboard have them.
export const ON = ['ACCEPTED', 'EN_ROUTE', 'AT_PICKUP', 'LOADED', 'IN_TRANSIT', 'ARRIVED']
const AWAITING = ['ACCEPTED', 'EN_ROUTE', 'AT_PICKUP']

export const weight = (job) => [job, ...(job.moreVehicles ?? [])].reduce((sum, vehicle) => sum + (vehicle.weightKg ?? 0), 0)

// As ProviderDetails.canTake has it: a flatbed has what its jobs leave, whether loaded yet or not.
export function spare(company, jobs) {
  if (company.truckType !== 'FLATBED') return 0
  return Math.max(0, company.maxWeightKg - jobs.reduce((sum, job) => sum + weight(job), 0))
}

const pickupOf = (job) => ({ lat: job.pickupLat, lng: job.pickupLng })
const dropoffOf = (job) => ({ lat: job.dropoffLat, lng: job.dropoffLng })

// Near enough for telling which of a few places is closest.
const distance = (a, b) => Math.hypot(a.lat - b.lat, (a.lng - b.lng) * Math.cos((a.lat * Math.PI) / 180))

// The order the driver's phone worked out by road, as it applies to what is left of it; nothing if it doesn't
// cover every stop or would drop something off before picking it up.
function asPlanned(jobs, order) {
  const waiting = (job) => AWAITING.includes(job.status)
  const places = jobs.map((job) => ({
    pickup: waiting(job) ? order.indexOf(`${job.id}:pickup`) : undefined,
    dropoff: order.indexOf(`${job.id}:dropoff`),
  }))
  if (places.some(({ pickup, dropoff }) => dropoff < 0 || (pickup !== undefined && (pickup < 0 || pickup > dropoff)))) return
  const left = places.flatMap(({ pickup, dropoff }) => (pickup === undefined ? [dropoff] : [pickup, dropoff])).sort((a, b) => a - b)
  return places.map(({ pickup, dropoff }) => left.indexOf(pickup ?? dropoff))
}

/**
 * How many stops come before each of [jobs]' next one: in the order the driver's phone gave, or going always to
 * the nearest, as Stops.kt does, until it has given one.
 */
export function stopsBefore(jobs, truck, order = []) {
  const planned = asPlanned(jobs, order)
  if (planned) return planned
  const waiting = (job) => AWAITING.includes(job.status)
  let at = truck ?? pickupOf(jobs.find((job) => !waiting(job)) ?? jobs[0])
  const open = jobs.map((job, index) => ({ index, pickup: waiting(job), place: waiting(job) ? pickupOf(job) : dropoffOf(job) }))
  const before = []
  for (let made = 0; open.length > 0; made++) {
    let nearest = 0
    open.forEach((stop, i) => {
      if (distance(at, stop.place) < distance(at, open[nearest].place)) nearest = i
    })
    const [next] = open.splice(nearest, 1)
    before[next.index] ??= made
    if (next.pickup) open.push({ index: next.index, pickup: false, place: dropoffOf(jobs[next.index]) })
    at = next.place
  }
  return before
}

/** Brings up to date what is marked on [provider]'s company and on its jobs. */
export async function updateTruck(provider, db) {
  const company = db.doc(`companies/${provider}`)
  // Looked up rather than taken from this change: changes can arrive late or out of order.
  await db.runTransaction(async (transaction) => {
    const found = await transaction.get(db.collection('jobs').where('providerId', '==', provider).where('status', 'in', ON))
    const held = await transaction.get(company)
    if (!held.exists) return
    const jobs = found.docs.map((doc) => ({ ...doc.data(), id: doc.id }))
    const route = await transaction.get(db.doc(`routes/${provider}`))
    // Where the truck is, as the phone last told any of these jobs.
    let truck
    for (const doc of jobs.length > 1 ? found.docs : []) {
      truck ??= (await transaction.get(db.doc(`jobs/${doc.id}/tracking/truck`))).data()
    }
    transaction.update(company, { onJob: jobs.length > 0, spareKg: spare(held.data(), jobs) })
    if (jobs.length === 0) return
    // Before it has set off on any, the truck is taken to be where the company says it is.
    const { availableLat: lat, availableLng: lng } = held.data()
    truck ??= lat === undefined ? undefined : { lat, lng }
    stopsBefore(jobs, truck, route.data()?.order).forEach((ahead, i) => {
      if ((jobs[i].stopsBefore ?? 0) !== ahead) transaction.update(found.docs[i].ref, { stopsBefore: ahead })
    })
  })
}

// [before] is missing for a new job, and [after] for a deleted one.
export async function markBusyTruck(before = {}, after = {}, db) {
  if (before.status === after.status && before.providerId === after.providerId) return
  const providers = new Set([before.providerId, after.providerId].filter(Boolean))
  for (const provider of providers) await updateTruck(provider, db)
}
