/** A truck that has just taken a job stops being listed. */
export async function removeListingOfBusyTruck(before, after, db) {
  if (before.status === after.status || after.status !== 'ACCEPTED' || !after.providerId) return
  await db.doc(`trips/${after.providerId}`).delete()
}
