// Records on a company whether it is on a job and what room it has left, which security rules can't find out by
// themselves; and on each vehicle it is carrying, whether it is going to pick up another first.

// As Job.keepsBusy and Job.isCarriedBy have them.
const ON = ['ACCEPTED', 'EN_ROUTE', 'AT_PICKUP', 'LOADED', 'IN_TRANSIT', 'ARRIVED']
const CARRIED = ['LOADED', 'IN_TRANSIT']
const COLLECTING = ['ACCEPTED', 'EN_ROUTE', 'AT_PICKUP']

const weight = (job) => [job, ...(job.moreVehicles ?? [])].reduce((sum, vehicle) => sum + (vehicle.weightKg ?? 0), 0)

// As ProviderDetails.availability has it: room only on a flatbed with everything loaded.
function spare(company, jobs) {
  if (company.truckType !== 'FLATBED' || !jobs.every((job) => CARRIED.includes(job.status))) return 0
  return Math.max(0, company.maxWeightKg - jobs.reduce((sum, job) => sum + weight(job), 0))
}

// [before] is missing for a new job, and [after] for a deleted one.
export async function markBusyTruck(before = {}, after = {}, db) {
  if (before.status === after.status && before.providerId === after.providerId) return
  const providers = new Set([before.providerId, after.providerId].filter(Boolean))
  for (const provider of providers) {
    const company = db.doc(`companies/${provider}`)
    // Looked up rather than taken from this change: changes can arrive late or out of order.
    await db.runTransaction(async (transaction) => {
      const found = await transaction.get(db.collection('jobs').where('providerId', '==', provider).where('status', 'in', ON))
      const held = await transaction.get(company)
      if (!held.exists) return
      const jobs = found.docs.map((doc) => doc.data())
      transaction.update(company, { onJob: jobs.length > 0, spareKg: spare(held.data(), jobs) })
      const stopping = jobs.some((job) => COLLECTING.includes(job.status))
      for (const doc of found.docs) {
        const job = doc.data()
        if (CARRIED.includes(job.status) && Boolean(job.driverStopping) !== stopping) transaction.update(doc.ref, { driverStopping: stopping })
      }
    })
  }
}
