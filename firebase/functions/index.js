import { initializeApp } from 'firebase-admin/app'
import { getFirestore } from 'firebase-admin/firestore'
import { getMessaging } from 'firebase-admin/messaging'
import { setGlobalOptions } from 'firebase-functions/v2'
import { onDocumentCreated, onDocumentUpdated, onDocumentWritten } from 'firebase-functions/v2/firestore'
import { onSchedule } from 'firebase-functions/v2/scheduler'
import { markBusyTruck, updateTruck } from './busy.js'
import { removeExpiredListings } from './expire.js'
import { removeListingOfBusyTruck } from './listing.js'
import { notifyBookedTruck, notifyCustomer, notifyOfQuote } from './notify.js'
import { settleQuote } from './quotes.js'
import { countRating } from './rating.js'

initializeApp()
setGlobalOptions({ maxInstances: 10 })

export const tellCustomerOfProgress = onDocumentUpdated('jobs/{jobId}', (event) =>
  notifyCustomer(event.data.before.data(), event.data.after.data(), event.params.jobId, {
    db: getFirestore(),
    messaging: getMessaging(),
  }),
)

export const countCompanyRating = onDocumentUpdated('jobs/{jobId}', (event) =>
  countRating(event.data.before.data(), event.data.after.data(), getFirestore()),
)

export const tellTruckOfBooking = onDocumentCreated('jobs/{jobId}', (event) =>
  notifyBookedTruck(event.data.data(), event.params.jobId, { db: getFirestore(), messaging: getMessaging() }),
)

export const stopOldListings = onSchedule('every 5 minutes', async () => {
  await removeExpiredListings(getFirestore())
})

export const stopListingOfBusyTruck = onDocumentUpdated('jobs/{jobId}', (event) =>
  removeListingOfBusyTruck(event.data.before.data(), event.data.after.data(), getFirestore()),
)

// On any write, so that a job deleted in the console lifts the mark too.
export const keepTruckOnJobMark = onDocumentWritten('jobs/{jobId}', (event) =>
  markBusyTruck(event.data.before.data(), event.data.after.data(), getFirestore()),
)

// The driver's phone has put the stops in a new order, so each customer's count of them may have changed.
export const countStopsOnNewRoute = onDocumentWritten('routes/{providerId}', (event) =>
  updateTruck(event.params.providerId, getFirestore()),
)

export const settleAcceptedQuote = onDocumentUpdated('jobs/{jobId}', (event) =>
  settleQuote(event.data.before.data(), event.data.after.data(), event.params.jobId, getFirestore()),
)

export const tellCustomerOfQuote = onDocumentWritten('jobs/{jobId}/quotes/{providerId}', (event) =>
  notifyOfQuote(event.data.before.data(), event.data.after.data(), event.params.jobId, {
    db: getFirestore(),
    messaging: getMessaging(),
  }),
)
